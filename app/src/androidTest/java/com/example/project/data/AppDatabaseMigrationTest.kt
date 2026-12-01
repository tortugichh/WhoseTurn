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

    @Test
    fun peopleTableIsRenamedToUsersWithoutLosingChores() = runBlocking {
        createVersion2Database {
            execSQL("INSERT INTO people VALUES (1, 'Данияр'), (5, 'Асхат'), (9, 'Нурмек')")
            execSQL("DELETE FROM people WHERE id = 9")
            execSQL(
                """
                INSERT INTO chores (id, title, icon, currentPersonId, repeatDays, dueDay, lastCompletedBy)
                VALUES ('dishes', 'Вымыть посуду', 'dishes', 5, 3, 20000, 'Данияр')
                """,
            )
            execSQL("INSERT INTO chore_members VALUES ('dishes', 5, 0), ('dishes', 1, 1)")
        }

        database = AppDatabase.create(context, databaseName)

        val chore = database.choreDao().getAll().single()
        assertEquals(ChoreEntity("dishes", "Вымыть посуду", "dishes", 5L, 3, 20000L, "Данияр", null), chore)
        assertEquals(listOf(5L, 1L), database.choreDao().memberIds("dishes"))
        assertEquals(listOf("Данияр", "Асхат"), database.personDao().getAll().map { it.name })
        assertEquals(10L, database.personDao().insert(PersonEntity(name = "Айгерим")))

        val sqlite = database.openHelper.readableDatabase
        assertEquals(listOf("users"), sqlite.foreignKeyTables("chores"))
        assertEquals(listOf("chores", "users"), sqlite.foreignKeyTables("chore_members").sorted())
        sqlite.query("SELECT name FROM sqlite_master WHERE name = 'people'").use { assertEquals(0, it.count) }

        database.personDao().delete(1L)
        assertEquals(listOf(5L), database.choreDao().memberIds("dishes"))
    }

    private fun androidx.sqlite.db.SupportSQLiteDatabase.foreignKeyTables(table: String): List<String> =
        query("PRAGMA foreign_key_list(`$table`)").use { rows ->
            buildList {
                while (rows.moveToNext()) add(rows.getString(rows.getColumnIndexOrThrow("table")))
            }
        }

    private fun createVersion2Database(populate: SQLiteDatabase.() -> Unit) {
        context.openOrCreateDatabase(databaseName, Context.MODE_PRIVATE, null).use { database ->
            database.setForeignKeyConstraintsEnabled(true)
            database.execSQL("CREATE TABLE `people` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)")
            database.execSQL(
                """
                CREATE TABLE `chores` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `icon` TEXT NOT NULL,
                `currentPersonId` INTEGER, `repeatDays` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL,
                `lastCompletedBy` TEXT, PRIMARY KEY(`id`),
                FOREIGN KEY(`currentPersonId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION)
                """,
            )
            database.execSQL("CREATE INDEX `index_chores_currentPersonId` ON `chores` (`currentPersonId`)")
            database.execSQL(
                """
                CREATE TABLE `chore_members` (`choreId` TEXT NOT NULL, `personId` INTEGER NOT NULL,
                `position` INTEGER NOT NULL, PRIMARY KEY(`choreId`, `personId`),
                FOREIGN KEY(`choreId`) REFERENCES `chores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`personId`) REFERENCES `people`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)
                """,
            )
            database.execSQL("CREATE INDEX `index_chore_members_personId` ON `chore_members` (`personId`)")
            database.populate()
            database.version = 2
        }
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
