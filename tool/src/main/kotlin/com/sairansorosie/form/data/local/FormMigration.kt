package com.sairansorosie.form.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.thelightphone.sdk.SealedLightContext
import com.thelightphone.sdk.buildDatabase

val FORM_MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `sessions` (
                `id` TEXT NOT NULL PRIMARY KEY,
                `workoutId` TEXT NOT NULL,
                `revisionId` TEXT NOT NULL,
                `revisionBinding` TEXT NOT NULL,
                `scheduledLocalDate` TEXT NOT NULL,
                `stableOrder` INTEGER NOT NULL,
                `completedAt` INTEGER,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`workoutId`, `revisionId`)
                    REFERENCES `workout_revisions`(`workoutId`, `id`) ON UPDATE NO ACTION ON DELETE NO ACTION
            )
        """.trimIndent())
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_workoutId_revisionId` ON `sessions` (`workoutId`, `revisionId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_scheduledLocalDate_stableOrder_id` ON `sessions` (`scheduledLocalDate`, `stableOrder`, `id`)")
    }
}

// Additive migration: preserve every existing revision, section and session unchanged.
val FORM_MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sections ADD COLUMN targetType TEXT")
        db.execSQL("ALTER TABLE sections ADD COLUMN distanceUnit TEXT")
        db.execSQL("ALTER TABLE sections ADD COLUMN reps INTEGER")
        db.execSQL("ALTER TABLE sections ADD COLUMN calories INTEGER")
        db.execSQL("ALTER TABLE sections ADD COLUMN heartRateBpm INTEGER")
        db.execSQL("ALTER TABLE sections ADD COLUMN heartRateCondition TEXT")
    }
}

val FORM_MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS `workout_logs` (
                `sessionId` TEXT NOT NULL PRIMARY KEY,
                `durationSeconds` INTEGER,
                `distanceMillimeters` INTEGER,
                `elevationGainMillimeters` INTEGER,
                `averageHeartRateBpm` INTEGER,
                `caloriesKcal` INTEGER,
                `effort` INTEGER,
                `satisfaction` INTEGER,
                `notes` TEXT,
                `updatedAt` INTEGER NOT NULL,
                FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
        """.trimIndent())
    }
}

val FORM_MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS form_preferences (`key` TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)")
    }
}

val FORM_MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE workout_logs ADD COLUMN distanceUnit TEXT")
        db.execSQL("ALTER TABLE workout_logs ADD COLUMN elevationUnit TEXT")
    }
}

val FORM_MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sections ADD COLUMN sets INTEGER")
    }
}

internal fun SealedLightContext.openFormDatabase(name: String): FormDatabase =
    buildDatabase(FormDatabase::class.java, name) { addMigrations(FORM_MIGRATION_1_2, FORM_MIGRATION_2_3, FORM_MIGRATION_3_4, FORM_MIGRATION_4_5, FORM_MIGRATION_5_6, FORM_MIGRATION_6_7) }
