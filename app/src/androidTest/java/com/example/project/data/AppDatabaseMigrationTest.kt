package com.example.project.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.chores.data.currentEpochDay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val databaseName = "migration-${UUID.randomUUID()}.db"
    private lateinit var database: AppDatabase

    @After
    fun deleteDatabase() {
        if (::database.isInitialized) {
            database.close()
        }
        context.deleteDatabase(databaseName)
    }

    @Test
    fun migrationPreservesChoresAndRotatesMembersFromTheirSavedStart() = runBlocking {
        createLegacyDatabase {
            execSQL("INSERT INTO people VALUES (1, 'Данияр'), (5, 'Асхат'), (9, 'Нурмек')")
            execSQL(
                """
                INSERT INTO chores (id, title, icon, currentPersonId, startPersonId, lastCompletedBy)
                VALUES ('plants', 'Полить кактус', 'plant', 9, 5, 'Асхат')
                """,
            )
        }
        val dayBeforeUpgrade = currentEpochDay()

        database = AppDatabase.create(context, databaseName)
        val chore = database.choreDao().getAll().single()
        assertEquals("plants", chore.id)
        assertEquals("Полить кактус", chore.title)
        assertEquals("plant", chore.icon)
        assertEquals(9L, chore.currentPersonId)
        assertEquals("Асхат", chore.lastCompletedBy)
        assertEquals(7, chore.repeatDays)
        assertTrue(chore.dueDay in dayBeforeUpgrade..currentEpochDay())
        assertEquals(listOf(5L, 9L, 1L), database.choreDao().memberIds(chore.id))
        assertEquals(listOf(1L, 5L, 9L), database.personDao().getAll().map { it.id })
    }

    @Test
    fun migrationKeepsAnUnassignedChoreWithoutCreatingDemoData() = runBlocking {
        createLegacyDatabase {
            execSQL("INSERT INTO chores (id, title, icon) VALUES ('floor', 'Помыть пол', 'home')")
        }

        database = AppDatabase.create(context, databaseName)
        val chore = database.choreDao().find("floor")
        assertNotNull(chore)
        assertNull(chore?.currentPersonId)
        assertTrue(database.choreDao().memberIds("floor").isEmpty())
        assertTrue(database.personDao().getAll().isEmpty())
        assertEquals(listOf("floor"), database.choreDao().getAll().map { it.id })
    }

    private fun createLegacyDatabase(populate: SQLiteDatabase.() -> Unit) {
        context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null).use { database ->
            database.setForeignKeyConstraintsEnabled(true)
            database.execSQL("CREATE TABLE people (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL)")
            database.execSQL(
                """
                CREATE TABLE chores (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    icon TEXT NOT NULL,
                    currentPersonId INTEGER REFERENCES people(id),
                    startPersonId INTEGER REFERENCES people(id),
                    lastCompletedBy TEXT
                )
                """,
            )
            database.execSQL("CREATE INDEX index_chores_currentPersonId ON chores(currentPersonId)")
            database.execSQL("CREATE INDEX index_chores_startPersonId ON chores(startPersonId)")
            database.populate()
            database.version = 1
        }
    }
}
