package com.studycompanion.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Version 1 -> 2: adds the reminders table. Existing subjects and topics are untouched. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `triggerAt` INTEGER NOT NULL,
                `repeatRule` INTEGER NOT NULL,
                `status` INTEGER NOT NULL,
                `snoozedUntil` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 2 -> 3: adds the study_sessions table. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `study_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `subjectId` INTEGER,
                `startAt` INTEGER NOT NULL,
                `durationMinutes` INTEGER NOT NULL,
                `status` INTEGER NOT NULL,
                `reminderId` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 3 -> 4: adds the focus_sessions table. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `focus_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subjectId` INTEGER,
                `plannedMinutes` INTEGER NOT NULL,
                `startedAt` INTEGER NOT NULL,
                `endAt` INTEGER NOT NULL,
                `remainingMs` INTEGER,
                `status` INTEGER NOT NULL,
                `actualMinutes` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 4 -> 5: CATs, exams and assignments, and a link from reminders to them. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `assessmentId` INTEGER")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `assessments` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `type` INTEGER NOT NULL,
                `subjectId` INTEGER,
                `dueAt` INTEGER NOT NULL,
                `status` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 5 -> 6: books and reading logs. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `books` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `author` TEXT NOT NULL,
                `totalPages` INTEGER NOT NULL,
                `currentPage` INTEGER NOT NULL,
                `status` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reading_logs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `bookId` INTEGER NOT NULL,
                `pagesRead` INTEGER NOT NULL,
                `minutes` INTEGER NOT NULL,
                `loggedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 6 -> 7: notes. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `body` TEXT NOT NULL,
                `subjectId` INTEGER,
                `isPinned` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
/** Version 7 -> 8: rich text formatting for notes. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `spans` TEXT NOT NULL DEFAULT ''")
    }
}
/** Version 8 -> 9: tags. */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tags` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_name` ON `tags` (`name`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `note_tags` (
                `noteId` INTEGER NOT NULL,
                `tagId` INTEGER NOT NULL,
                PRIMARY KEY(`noteId`, `tagId`)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_note_tags_tagId` ON `note_tags` (`tagId`)")
    }
}

/** Version 9 -> 10: course code and credit hours on subjects. */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `subjects` ADD COLUMN `code` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `subjects` ADD COLUMN `creditHours` INTEGER NOT NULL DEFAULT 0")
    }
}


/** Version 10 -> 11: flashcards with their spaced-repetition state. */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `flashcards` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subjectId` INTEGER,
                `front` TEXT NOT NULL,
                `back` TEXT NOT NULL,
                `repetitions` INTEGER NOT NULL,
                `intervalDays` INTEGER NOT NULL,
                `easeFactor` REAL NOT NULL,
                `dueAt` INTEGER NOT NULL,
                `lastReviewedAt` INTEGER NOT NULL,
                `firstReviewedAt` INTEGER NOT NULL,
                `lapses` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}


/** Version 11 -> 12: standalone countdowns, and an optional live countdown on assessments. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `countdowns` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `dueAt` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("ALTER TABLE `assessments` ADD COLUMN `showCountdown` INTEGER NOT NULL DEFAULT 0")
    }
}


/** Version 12 -> 13: quizzes, their questions and the attempts made on them. */
val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `quizzes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `subjectId` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `quiz_questions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `quizId` INTEGER NOT NULL,
                `question` TEXT NOT NULL,
                `optionA` TEXT NOT NULL,
                `optionB` TEXT NOT NULL,
                `optionC` TEXT NOT NULL,
                `optionD` TEXT NOT NULL,
                `correctIndex` INTEGER NOT NULL,
                `explanation` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `quiz_attempts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `quizId` INTEGER NOT NULL,
                `score` INTEGER NOT NULL,
                `total` INTEGER NOT NULL,
                `takenAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}


/** Version 13 -> 14: the in-app notification inbox. */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `app_notifications` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `body` TEXT NOT NULL,
                `kind` TEXT NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `isRead` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}


/** Version 14 -> 15: remember each inbox item's status-bar notification id. */
val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `app_notifications` ADD COLUMN `systemId` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Version 15 -> 16: documents the user adds. */
val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `documents` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subjectId` INTEGER,
                `title` TEXT NOT NULL,
                `fileName` TEXT NOT NULL,
                `mimeType` TEXT NOT NULL,
                `sizeBytes` INTEGER NOT NULL,
                `storedName` TEXT NOT NULL,
                `textStatus` INTEGER NOT NULL,
                `charCount` INTEGER NOT NULL,
                `pageCount` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `isDeleted` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}
