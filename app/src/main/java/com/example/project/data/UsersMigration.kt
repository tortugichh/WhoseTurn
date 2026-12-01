package com.example.project.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val migrateToUsers = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE `users` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL)",
        )
        db.execSQL("INSERT INTO users (id, name) SELECT id, name FROM people")
        db.execSQL(
            """
            UPDATE sqlite_sequence
            SET seq = (SELECT seq FROM sqlite_sequence WHERE name = 'people')
            WHERE name = 'users' AND EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'people')
            """,
        )

        db.execSQL(
            """
            CREATE TABLE `chores_new` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `icon` TEXT NOT NULL,
                `currentPersonId` INTEGER,
                `repeatDays` INTEGER NOT NULL,
                `dueDay` INTEGER NOT NULL,
                `lastCompletedBy` TEXT,
                `lastPhotoPath` TEXT,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`currentPersonId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
            """,
        )
        db.execSQL(
            """
            INSERT INTO chores_new (id, title, icon, currentPersonId, repeatDays, dueDay, lastCompletedBy)
            SELECT id, title, icon, currentPersonId, repeatDays, dueDay, lastCompletedBy FROM chores
            """,
        )

        db.execSQL(
            """
            CREATE TABLE `chore_members_new` (
                `choreId` TEXT NOT NULL,
                `personId` INTEGER NOT NULL,
                `position` INTEGER NOT NULL,
                PRIMARY KEY(`choreId`, `personId`),
                FOREIGN KEY(`choreId`) REFERENCES `chores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`personId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """,
        )
        db.execSQL(
            """
            INSERT INTO chore_members_new (choreId, personId, position)
            SELECT choreId, personId, position FROM chore_members
            """,
        )

        db.execSQL("DROP TABLE chore_members")
        db.execSQL("DROP TABLE chores")
        db.execSQL("DROP TABLE people")
        db.execSQL("ALTER TABLE chores_new RENAME TO chores")
        db.execSQL("ALTER TABLE chore_members_new RENAME TO chore_members")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_chores_currentPersonId` ON `chores` (`currentPersonId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_chore_members_personId` ON `chore_members` (`personId`)")
    }
}
