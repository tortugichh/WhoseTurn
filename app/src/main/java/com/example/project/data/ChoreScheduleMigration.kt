package com.example.project.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.project.chores.data.currentEpochDay

internal val migrateChoreSchedule = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE chores RENAME TO chores_v1")
        db.execSQL(
            """
            CREATE TABLE chores (
                id TEXT NOT NULL PRIMARY KEY,
                title TEXT NOT NULL,
                icon TEXT NOT NULL,
                currentPersonId INTEGER REFERENCES people(id),
                repeatDays INTEGER NOT NULL,
                dueDay INTEGER NOT NULL,
                lastCompletedBy TEXT
            )
            """,
        )
        db.execSQL(
            """
            INSERT INTO chores (id, title, icon, currentPersonId, repeatDays, dueDay, lastCompletedBy)
            SELECT id, title, icon, currentPersonId, 7, ?, lastCompletedBy
            FROM chores_v1
            """,
            arrayOf<Any>(currentEpochDay()),
        )
        db.execSQL(
            """
            CREATE TABLE chore_members (
                choreId TEXT NOT NULL REFERENCES chores(id) ON DELETE CASCADE,
                personId INTEGER NOT NULL REFERENCES people(id) ON DELETE CASCADE,
                position INTEGER NOT NULL,
                PRIMARY KEY (choreId, personId)
            )
            """,
        )
        copyChoreMembers(db)
        db.execSQL("DROP TABLE chores_v1")
        db.execSQL("CREATE INDEX index_chores_currentPersonId ON chores(currentPersonId)")
        db.execSQL("CREATE INDEX index_chore_members_personId ON chore_members(personId)")
    }

    private fun copyChoreMembers(db: SupportSQLiteDatabase) {
        val people = db.query("SELECT id FROM people ORDER BY id").use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    add(rows.getLong(0))
                }
            }
        }
        db.query("SELECT id, startPersonId FROM chores_v1").use { rows ->
            while (rows.moveToNext()) {
                val choreId = rows.getString(0)
                val startPersonId = if (rows.isNull(1)) null else rows.getLong(1)
                val startIndex = people.indexOf(startPersonId).coerceAtLeast(0)
                val rotation = people.drop(startIndex) + people.take(startIndex)
                rotation.forEachIndexed { position, personId ->
                    db.execSQL(
                        "INSERT INTO chore_members (choreId, personId, position) VALUES (?, ?, ?)",
                        arrayOf<Any>(choreId, personId, position),
                    )
                }
            }
        }
    }
}
