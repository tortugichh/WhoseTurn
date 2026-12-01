package com.example.project.chores.data

import androidx.room.withTransaction
import com.example.project.chores.Chore
import com.example.project.chores.ChoreIcon
import com.example.project.data.AppDatabase
import com.example.project.data.ChoreEntity
import com.example.project.data.ChoreMemberEntity
import com.example.project.data.DueChoreReminder
import com.example.project.data.PersonEntity
import com.example.project.people.Person
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class ChoresRepository(
    private val database: AppDatabase,
    private val today: () -> Long = { currentEpochDay() },
) {
    private val choreDao = database.choreDao()
    private val personDao = database.personDao()
    private val dateRefreshes = MutableStateFlow(0)

    val people: Flow<List<Person>> = personDao.observeAll().map { rows ->
        rows.map { Person(id = it.id, name = it.name) }
    }

    val chores: Flow<List<Chore>> = combine(
        choreDao.observeAll(),
        choreDao.observeMembers(),
        personDao.observeAll(),
        dateRefreshes,
    ) { chores, members, people, _ ->
        val membersByChore = members.groupBy({ it.choreId }, { it.personId })
        val day = today()
        chores.map { it.toChore(membersByChore[it.id].orEmpty(), people, day) }
    }

    fun refreshToday() {
        dateRefreshes.update { it + 1 }
    }

    suspend fun dueReminders(): List<DueChoreReminder> = choreDao.findDueReminders(today())

    suspend fun add(
        title: String,
        icon: ChoreIcon = ChoreIcon.Home,
        memberIds: List<Long>? = null,
        repeatDays: Int = 7,
    ) {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty())

        database.withTransaction {
            val members = availableMembers(memberIds)
            val id = UUID.randomUUID().toString()
            choreDao.insert(
                ChoreEntity(
                    id = id,
                    title = trimmedTitle,
                    icon = icon.key,
                    currentPersonId = members.firstOrNull(),
                    repeatDays = repeatDays,
                    dueDay = today(),
                ),
            )
            saveMembers(id, members)
        }
    }

    suspend fun update(
        id: String,
        title: String,
        icon: ChoreIcon,
        memberIds: List<Long>,
        repeatDays: Int,
    ) {
        val trimmedTitle = title.trim()
        require(trimmedTitle.isNotEmpty())

        database.withTransaction {
            val chore = choreDao.find(id) ?: return@withTransaction
            val members = availableMembers(memberIds)
            val current = chore.currentPersonId?.takeIf { it in members } ?: members.firstOrNull()
            choreDao.update(
                chore.copy(
                    title = trimmedTitle,
                    icon = icon.key,
                    currentPersonId = current,
                    repeatDays = repeatDays,
                ),
            )
            choreDao.deleteMembers(id)
            saveMembers(id, members)
        }
    }

    suspend fun delete(id: String) {
        val photoPath = database.withTransaction {
            val path = choreDao.find(id)?.lastPhotoPath
            choreDao.delete(id)
            path
        }
        deletePhoto(photoPath)
    }

    internal suspend fun completeWithPhoto(id: String, draft: File): String? = withContext(Dispatchers.IO) {
        val directory = checkNotNull(draft.parentFile)
        var timestamp = System.currentTimeMillis()
        var savedPhoto = File(directory, "$id-$timestamp.jpg")
        while (!savedPhoto.createNewFile()) {
            timestamp++
            savedPhoto = File(directory, "$id-$timestamp.jpg")
        }

        if (!draft.renameTo(savedPhoto)) {
            savedPhoto.delete()
            throw IOException("Could not move the chore photo")
        }

        var saved = false
        try {
            val nextPerson = complete(id, savedPhoto.path)
            saved = nextPerson != null
            nextPerson
        } finally {
            if (!saved && !savedPhoto.renameTo(draft)) savedPhoto.delete()
        }
    }

    suspend fun complete(id: String, photoPath: String? = null): String? {
        var oldPhotoPath: String? = null
        val nextName = passTurn(id) { chore, currentName ->
            oldPhotoPath = chore.lastPhotoPath
            chore.copy(
                lastCompletedBy = currentName,
                dueDay = today() + chore.repeatDays,
                lastPhotoPath = photoPath,
            )
        }
        if (nextName != null && oldPhotoPath != photoPath) deletePhoto(oldPhotoPath)
        return nextName
    }

    private fun deletePhoto(path: String?) {
        path?.let { File(it).delete() }
    }

    suspend fun skip(id: String): String? = passTurn(id) { chore, _ -> chore }

    private suspend fun passTurn(
        id: String,
        change: (ChoreEntity, String) -> ChoreEntity,
    ): String? = database.withTransaction {
        val chore = choreDao.find(id) ?: return@withTransaction null
        val people = personDao.getAll().associateBy { it.id }
        val current = chore.currentPersonId?.let(people::get) ?: return@withTransaction null
        val next = choreDao.memberIds(id).nextAfter(current.id)?.let(people::get)
            ?: return@withTransaction null

        choreDao.update(change(chore, current.name).copy(currentPersonId = next.id))
        next.name
    }

    private suspend fun availableMembers(requestedIds: List<Long>?): List<Long> {
        val peopleIds = personDao.getAll().map { it.id }
        return requestedIds?.filter(peopleIds.toHashSet()::contains) ?: peopleIds
    }

    private suspend fun saveMembers(choreId: String, memberIds: List<Long>) {
        choreDao.insertMembers(
            memberIds.distinct().mapIndexed { position, personId ->
                ChoreMemberEntity(choreId = choreId, personId = personId, position = position)
            },
        )
    }
}

private fun ChoreEntity.toChore(memberIds: List<Long>, people: List<PersonEntity>, today: Long): Chore {
    val names = people.associate { it.id to it.name }
    val members = memberIds.filter(names::containsKey)

    return Chore(
        id = id,
        title = title,
        participants = members.map(names::getValue),
        currentIndex = members.indexOf(currentPersonId).coerceAtLeast(0),
        lastCompletedBy = lastCompletedBy,
        icon = ChoreIcon.fromKey(icon),
        participantIds = members,
        repeatDays = repeatDays,
        dueInDays = (dueDay - today).toInt(),
        lastPhotoPath = lastPhotoPath,
    )
}
