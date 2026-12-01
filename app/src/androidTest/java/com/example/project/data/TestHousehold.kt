package com.example.project.data

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.project.chores.data.currentEpochDay

object TestHousehold : RoomDatabase.Callback() {
    private val users = listOf(1L to "Асхат", 2L to "Данияр", 3L to "Нурмек")

    private data class TestChore(
        val id: String,
        val title: String,
        val icon: String,
        val memberIds: List<Long>,
        val repeatDays: Int,
        val dueInDays: Int,
    )

    private val chores = listOf(
        TestChore("trash", "Вынести мусор", "trash", listOf(1L, 2L, 3L), repeatDays = 3, dueInDays = 1),
        TestChore("dishes", "Помыть посуду", "dishes", listOf(2L, 3L, 1L), repeatDays = 1, dueInDays = 0),
        TestChore("plants", "Полить растения", "plant", listOf(3L, 1L, 2L), repeatDays = 7, dueInDays = 3),
    )

    override fun onCreate(db: SupportSQLiteDatabase) = seed(db)

    fun seed(db: SupportSQLiteDatabase, today: Long = currentEpochDay()) {
        users.forEach { (id, name) ->
            db.execSQL("INSERT INTO users (id, name) VALUES (?, ?)", arrayOf<Any>(id, name))
        }
        chores.forEach { chore ->
            db.execSQL(
                "INSERT INTO chores (id, title, icon, currentPersonId, repeatDays, dueDay) VALUES (?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(chore.id, chore.title, chore.icon, chore.memberIds.first(), chore.repeatDays, today + chore.dueInDays),
            )
            chore.memberIds.forEachIndexed { position, userId ->
                db.execSQL(
                    "INSERT INTO chore_members (choreId, personId, position) VALUES (?, ?, ?)",
                    arrayOf<Any>(chore.id, userId, position),
                )
            }
        }
    }

    fun seed(database: AppDatabase) = seed(database.openHelper.writableDatabase)
}
