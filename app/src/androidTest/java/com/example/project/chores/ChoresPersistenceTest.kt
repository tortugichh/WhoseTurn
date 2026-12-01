package com.example.project.chores

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.chores.data.ChoresRepository
import com.example.project.data.AppDatabase
import com.example.project.data.TestHousehold
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ChoresPersistenceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = "chores-persistence-${UUID.randomUUID()}.db"
    private val today = 20_000L

    @Before
    fun createHousehold() = runBlocking {
        withDatabase { database, _ -> TestHousehold.seed(database) }
    }

    @After
    fun deleteDatabase() {
        context.deleteDatabase(databaseName)
    }

    @Test
    fun choreEditsAndDeletionPersistAfterDatabaseReopens() = runBlocking {
        val choreId = withDatabase { database, repository ->
            val people = database.personDao().getAll().associateBy { it.name }
            val askhat = people.getValue("Асхат").id
            val nurmek = people.getValue("Нурмек").id

            repository.add("Подмести", ChoreIcon.Broom, listOf(askhat, nurmek), repeatDays = 7)
            val added = repository.chores.first().single { it.title == "Подмести" }
            repository.update(added.id, "Подмести кухню", ChoreIcon.Broom, listOf(nurmek, askhat), repeatDays = 14)
            added.id
        }

        withDatabase { _, repository ->
            val restored = repository.chores.first().single { it.id == choreId }
            assertEquals("Подмести кухню", restored.title)
            assertEquals(ChoreIcon.Broom, restored.icon)
            assertEquals(listOf("Нурмек", "Асхат"), restored.participants)
            assertEquals("Асхат", restored.currentParticipant)
            assertEquals(14, restored.repeatDays)
            assertEquals(0, restored.dueInDays)
            repository.delete(choreId)
        }

        withDatabase { database, _ ->
            assertNull(database.choreDao().find(choreId))
            assertTrue(database.choreDao().memberIds(choreId).isEmpty())
        }
    }

    private suspend fun <T> withDatabase(block: suspend (AppDatabase, ChoresRepository) -> T): T {
        val database = AppDatabase.create(context, databaseName)
        return try {
            block(database, ChoresRepository(database, today = { today }))
        } finally {
            database.close()
        }
    }
}
