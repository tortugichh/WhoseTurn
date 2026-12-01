package com.example.project.chores

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.chores.data.ChoresRepository
import com.example.project.chores.data.currentEpochDay
import com.example.project.data.AppDatabase
import com.example.project.data.ChoreEntity
import com.example.project.data.DueChoreReminder
import com.example.project.data.PersonEntity
import com.example.project.data.TestHousehold
import com.example.project.people.data.PeopleRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChoresRepositoryTest {
    private val today = currentEpochDay()
    private lateinit var database: AppDatabase
    private lateinit var chores: ChoresRepository
    private lateinit var people: PeopleRepository

    @Before
    fun openDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(TestHousehold)
            .build()
        chores = ChoresRepository(database, today = { today })
        people = PeopleRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private suspend fun chore(title: String) = chores.chores.first().single { it.title == title }

    private suspend fun personId(name: String) = people.people.first().single { it.name == name }.id

    @Test
    fun dueRemindersReturnAssignedChoresInDueDateOrder() = runBlocking {
        database.clearAllTables()
        val reminderDay = 20_000L
        val repository = ChoresRepository(database, today = { reminderDay })
        val daniyar = database.personDao().insert(PersonEntity(name = "Данияр"))
        val askhat = database.personDao().insert(PersonEntity(name = "Асхат"))
        val dao = database.choreDao()

        dao.insert(ChoreEntity(id = "b", title = "Полить цветы", currentPersonId = daniyar, dueDay = reminderDay))
        dao.insert(ChoreEntity(id = "a", title = "Полить цветы", currentPersonId = askhat, dueDay = reminderDay))
        dao.insert(ChoreEntity(id = "dishes", title = "Вымыть посуду", currentPersonId = daniyar, dueDay = reminderDay))
        dao.insert(ChoreEntity(id = "floor", title = "Протереть пол", currentPersonId = askhat, dueDay = reminderDay - 1))
        dao.insert(ChoreEntity(id = "future", title = "Стирка", currentPersonId = daniyar, dueDay = reminderDay + 1))
        dao.insert(ChoreEntity(id = "unassigned", title = "Уборка", currentPersonId = null, dueDay = reminderDay - 1))

        assertEquals(
            listOf(
                DueChoreReminder("floor", "Протереть пол", "Асхат", reminderDay - 1),
                DueChoreReminder("dishes", "Вымыть посуду", "Данияр", reminderDay),
                DueChoreReminder("a", "Полить цветы", "Асхат", reminderDay),
                DueChoreReminder("b", "Полить цветы", "Данияр", reminderDay),
            ),
            repository.dueReminders(),
        )
    }

    @Test
    fun dueRemindersFollowSkipCompletionAndDeletion() = runBlocking {
        var reminderDay = 20_000L
        val repository = ChoresRepository(database, today = { reminderDay })
        val title = "Сменить фильтр"
        repository.add(
            title,
            memberIds = listOf(personId("Данияр"), personId("Нурмек")),
            repeatDays = 3,
        )
        val id = chore(title).id
        assertEquals(
            DueChoreReminder(id, title, "Данияр", 20_000L),
            repository.dueReminders().single { it.id == id },
        )

        repository.skip(id)
        assertEquals(
            DueChoreReminder(id, title, "Нурмек", 20_000L),
            repository.dueReminders().single { it.id == id },
        )

        repository.complete(id)
        assertTrue(repository.dueReminders().none { it.id == id })
        reminderDay = 20_003L
        assertEquals(
            DueChoreReminder(id, title, "Данияр", 20_003L),
            repository.dueReminders().single { it.id == id },
        )

        repository.delete(id)
        assertTrue(repository.dueReminders().none { it.id == id })
    }

    @Test
    fun newChoreUsesChosenPeopleInChosenOrder() = runBlocking {
        val order = listOf(personId("Нурмек"), personId("Асхат"))

        chores.add("Пылесос", ChoreIcon.Broom, order, repeatDays = 3)

        val added = chore("Пылесос")
        assertEquals(listOf("Нурмек", "Асхат"), added.participants)
        assertEquals("Нурмек", added.currentParticipant)
        assertEquals(0, added.dueInDays)
        assertEquals(3, added.repeatDays)
    }

    @Test
    fun creatingAChoreSkipsPeopleRemovedAfterSelection() = runBlocking {
        val nurmek = personId("Нурмек")
        val askhat = personId("Асхат")
        val daniyar = personId("Данияр")
        people.delete(askhat)

        chores.add("Пылесос", memberIds = listOf(nurmek, askhat, daniyar))

        val created = chore("Пылесос")
        assertEquals(listOf(nurmek, daniyar), created.participantIds)
        assertEquals("Нурмек", created.currentParticipant)
    }

    @Test
    fun editingAChoreSkipsPeopleRemovedAfterSelection() = runBlocking {
        val dishes = chore("Помыть посуду")
        val nurmek = personId("Нурмек")
        val askhat = personId("Асхат")
        people.delete(nurmek)

        chores.update(dishes.id, "Посуда", ChoreIcon.Dishes, listOf(nurmek, askhat), repeatDays = 1)

        val edited = chore("Посуда")
        assertEquals(listOf(askhat), edited.participantIds)
        assertEquals("Асхат", edited.currentParticipant)
    }

    @Test
    fun creatingAChoreWithoutAnyRemainingSelectedPersonKeepsItUnassigned() = runBlocking {
        val askhat = personId("Асхат")
        people.delete(askhat)

        chores.add("Пылесос", memberIds = listOf(askhat))

        val created = chore("Пылесос")
        assertTrue(created.participantIds.isEmpty())
        assertNull(created.currentParticipant)
    }

    @Test
    fun doneMovesTurnAndDueDate() = runBlocking {
        val id = chore("Помыть посуду").id

        assertEquals("Нурмек", chores.complete(id))

        val done = chore("Помыть посуду")
        assertEquals("Нурмек", done.currentParticipant)
        assertEquals("Данияр", done.lastCompletedBy)
        assertEquals(1, done.dueInDays)
    }

    @Test
    fun skipMovesTurnButKeepsDueDate() = runBlocking {
        val id = chore("Полить растения").id

        assertEquals("Асхат", chores.skip(id))

        val skipped = chore("Полить растения")
        assertEquals("Асхат", skipped.currentParticipant)
        assertEquals(null, skipped.lastCompletedBy)
        assertEquals(3, skipped.dueInDays)
    }

    @Test
    fun turnOnlyRotatesThroughTheChoresOwnPeople() = runBlocking {
        val pair = listOf(personId("Асхат"), personId("Данияр"))
        chores.add("Пылесос", ChoreIcon.Broom, pair)
        val id = chore("Пылесос").id

        assertEquals("Данияр", chores.complete(id))
        assertEquals("Асхат", chores.complete(id))
    }

    @Test
    fun editingKeepsCurrentPersonWhenStillIncluded() = runBlocking {
        val dishes = chore("Помыть посуду")
        val withoutAskhat = dishes.participantIds - personId("Асхат")

        chores.update(dishes.id, "Посуда", ChoreIcon.Dishes, withoutAskhat, repeatDays = 7)

        val edited = chore("Посуда")
        assertEquals(listOf("Данияр", "Нурмек"), edited.participants)
        assertEquals("Данияр", edited.currentParticipant)
        assertEquals(7, edited.repeatDays)
    }

    @Test
    fun deletingCurrentPersonPassesTurnToNextMember() = runBlocking {
        people.delete(personId("Данияр"))

        val dishes = chore("Помыть посуду")
        assertEquals(listOf("Нурмек", "Асхат"), dishes.participants)
        assertEquals("Нурмек", dishes.currentParticipant)
    }

    @Test
    fun removingTheLastParticipantKeepsTheChoreWithoutAnActiveTurn() = runBlocking {
        val title = "Полить кактус"
        val askhat = personId("Асхат")
        chores.add(title, memberIds = listOf(askhat))
        val id = chore(title).id

        people.delete(askhat)

        assertNull(chores.complete(id))
        assertNull(chores.skip(id))
        val retained = chore(title)
        assertEquals(id, retained.id)
        assertTrue(retained.participantIds.isEmpty())
        assertNull(retained.currentParticipant)
        assertNull(retained.lastCompletedBy)
        assertEquals(0, retained.dueInDays)
    }

    @Test
    fun renamingTheAssigneeUpdatesRemindersWithoutChangingTurnOrder() = runBlocking {
        val title = "Протереть стол"
        val daniyar = personId("Данияр")
        val nurmek = personId("Нурмек")
        val askhat = personId("Асхат")
        val order = listOf(daniyar, nurmek, askhat)
        chores.add(title, memberIds = order)
        val id = chore(title).id

        people.rename(daniyar, "Даник")

        val renamed = chore(title)
        assertEquals("Даник", renamed.currentParticipant)
        assertEquals(order, renamed.participantIds)
        assertEquals(
            DueChoreReminder(id, title, "Даник", today),
            chores.dueReminders().single { it.id == id },
        )

        assertEquals("Нурмек", chores.complete(id))
        val completed = chore(title)
        assertEquals("Нурмек", completed.currentParticipant)
        assertEquals("Даник", completed.lastCompletedBy)
        assertEquals(order, completed.participantIds)
    }

    @Test
    fun newPersonJoinsTheEndOfEveryChore() = runBlocking {
        people.add("Али")

        chores.chores.first().forEach { chore ->
            assertEquals("Али", chore.participants.last())
        }
    }

    @Test
    fun completingWithAPhotoKeepsOnlyTheLatestPhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val first = java.io.File.createTempFile("trash-first", ".jpg", context.cacheDir)
        val second = java.io.File.createTempFile("trash-second", ".jpg", context.cacheDir)

        chores.complete("trash", first.path)
        assertEquals(first.path, chore("Вынести мусор").lastPhotoPath)

        chores.complete("trash", second.path)
        assertEquals(second.path, chore("Вынести мусор").lastPhotoPath)
        assertTrue(!first.exists())

        chores.complete("trash")
        assertNull(chore("Вынести мусор").lastPhotoPath)
        assertTrue(!second.exists())
    }

    @Test
    fun confirmingPhotoRestoresDraftWhenTheChoreCannotBeCompleted() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, UUID.randomUUID().toString())
        assertTrue(directory.mkdir())
        try {
            val draft = File(directory, "draft.jpg").apply { writeText("draft photo") }

            assertNull(chores.completeWithPhoto("missing", draft))

            assertEquals("draft photo", draft.readText())
            assertEquals(listOf(draft), directory.listFiles()?.toList())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun deletingAChoreDeletesItsPhoto() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val photo = java.io.File.createTempFile("dishes", ".jpg", context.cacheDir)
        chores.complete("dishes", photo.path)

        chores.delete("dishes")

        assertNull(database.choreDao().find("dishes"))
        assertTrue(!photo.exists())
    }
}
