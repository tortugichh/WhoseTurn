package com.example.project.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ChoreEntity::class, PersonEntity::class, ChoreMemberEntity::class],
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun choreDao(): ChoreDao
    abstract fun personDao(): PersonDao

    companion object {
        private const val DATABASE_NAME = "whose-turn.db"

        fun create(context: Context, databaseName: String = DATABASE_NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, databaseName)
                .addMigrations(migrateChoreSchedule, migrateToUsers)
                .build()
    }
}
