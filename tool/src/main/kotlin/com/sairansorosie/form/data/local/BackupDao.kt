package com.sairansorosie.form.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/** Include archived and unreferenced history. Stable ordering makes snapshots comparable. */
@Dao
internal interface BackupDao {
    // Reject oversized databases inside the snapshot transaction before materializing rows.
    @Query("""
        SELECT (SELECT count(*) FROM workouts) +
            (SELECT count(*) FROM workout_revisions) +
            (SELECT count(*) FROM sections) +
            (SELECT count(*) FROM sessions) +
            (SELECT count(*) FROM workout_logs) +
            (SELECT count(*) FROM form_preferences)
    """)
    suspend fun rowCount(): Long

    // UTF-8 field bytes are a lower bound. The encoder also limits escaped JSON and metadata.
    @Query("""
        SELECT coalesce((SELECT sum(
            length(CAST(`id` AS BLOB)) +
            length(CAST(`currentRevisionId` AS BLOB))) FROM workouts), 0) +
        coalesce((SELECT sum(
            length(CAST(`id` AS BLOB)) +
            length(CAST(`workoutId` AS BLOB)) +
            length(CAST(`title` AS BLOB)) +
            length(CAST(`activityCode` AS BLOB))) FROM workout_revisions), 0) +
        coalesce((SELECT sum(
            length(CAST(`id` AS BLOB)) +
            length(CAST(`revisionId` AS BLOB)) +
            length(CAST(`title` AS BLOB)) +
            length(CAST(`instructions` AS BLOB)) +
            coalesce(length(CAST(`targetType` AS BLOB)), 0) +
            coalesce(length(CAST(`distanceUnit` AS BLOB)), 0) +
            coalesce(length(CAST(`heartRateCondition` AS BLOB)), 0)) FROM sections), 0) +
        coalesce((SELECT sum(
            length(CAST(`id` AS BLOB)) +
            length(CAST(`workoutId` AS BLOB)) +
            length(CAST(`revisionId` AS BLOB)) +
            length(CAST(`revisionBinding` AS BLOB)) +
            length(CAST(`scheduledLocalDate` AS BLOB))) FROM sessions), 0) +
        coalesce((SELECT sum(
            length(CAST(`sessionId` AS BLOB)) +
            coalesce(length(CAST(`notes` AS BLOB)), 0) +
            coalesce(length(CAST(`distanceUnit` AS BLOB)), 0) +
            coalesce(length(CAST(`elevationUnit` AS BLOB)), 0)) FROM workout_logs), 0) +
        coalesce((SELECT sum(
            length(CAST(`key` AS BLOB)) +
            length(CAST(`value` AS BLOB))) FROM form_preferences), 0)
    """)
    suspend fun textBytes(): Long

    @Query("SELECT * FROM workouts ORDER BY id")
    suspend fun workouts(): List<WorkoutEntity>

    @Query("SELECT * FROM workout_revisions ORDER BY id")
    suspend fun revisions(): List<WorkoutRevisionEntity>

    @Query("SELECT * FROM sections ORDER BY revisionId, position")
    suspend fun sections(): List<SectionEntity>

    @Query("SELECT * FROM sessions ORDER BY id")
    suspend fun sessions(): List<SessionEntity>

    @Query("SELECT * FROM workout_logs ORDER BY sessionId")
    suspend fun logs(): List<WorkoutLogEntity>

    @Query("SELECT * FROM form_preferences ORDER BY `key`")
    suspend fun preferences(): List<FormPreference>

    @Insert suspend fun insertWorkouts(rows: List<WorkoutEntity>)
    @Insert suspend fun insertRevisions(rows: List<WorkoutRevisionEntity>)
    @Insert suspend fun insertSections(rows: List<SectionEntity>)
    @Insert suspend fun insertSessions(rows: List<SessionEntity>)
    @Insert suspend fun insertLogs(rows: List<WorkoutLogEntity>)
    @Insert suspend fun insertPreferences(rows: List<FormPreference>)
}
