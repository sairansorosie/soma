package com.sairansorosie.form.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class SessionRow(
    val sessionId: String,
    val scheduledLocalDate: String,
    val stableOrder: Long,
    val revisionBinding: String,
    val completedAt: Long?,
    @Embedded val workout: LibraryRow,
)

@Dao
interface SessionDao {
    // Read the session's referenced revision, not the definition's current pointer.
    // Archived workouts remain visible when a session references them.
    @Query("""
        SELECT o.id AS sessionId, o.scheduledLocalDate, o.stableOrder,
            o.revisionBinding, o.completedAt,
            w.id AS workoutId, w.createdAt AS workoutCreatedAt,
            w.updatedAt AS workoutUpdatedAt, w.archivedAt,
            r.id AS revisionId, r.number AS revisionNumber, r.title, r.activityCode,
            r.plannedDurationSeconds, r.plannedDistanceMillimeters,
            r.effectiveAt, r.createdAt AS revisionCreatedAt,
            s.id AS sectionId, s.position AS sectionPosition, s.title AS sectionTitle,
            s.durationSeconds AS sectionDurationSeconds,
            s.distanceMillimeters AS sectionDistanceMillimeters, s.instructions AS sectionInstructions,
            s.targetType AS sectionTargetType, s.distanceUnit AS sectionDistanceUnit,
            s.reps AS sectionReps, s.calories AS sectionCalories,
            s.heartRateBpm AS sectionHeartRateBpm, s.heartRateCondition AS sectionHeartRateCondition, s.sets AS sectionSets
        FROM sessions o
        JOIN workout_revisions r ON r.id = o.revisionId AND r.workoutId = o.workoutId
        JOIN workouts w ON w.id = o.workoutId
        LEFT JOIN sections s ON s.revisionId = r.id
        WHERE o.scheduledLocalDate BETWEEN :first AND :last
        ORDER BY o.scheduledLocalDate, o.stableOrder, o.id, s.position
    """)
    fun observeRange(first: String, last: String): Flow<List<SessionRow>>

    @Query("""
        SELECT o.id AS sessionId, o.scheduledLocalDate, o.stableOrder,
            o.revisionBinding, o.completedAt,
            w.id AS workoutId, w.createdAt AS workoutCreatedAt,
            w.updatedAt AS workoutUpdatedAt, w.archivedAt,
            r.id AS revisionId, r.number AS revisionNumber, r.title, r.activityCode,
            r.plannedDurationSeconds, r.plannedDistanceMillimeters,
            r.effectiveAt, r.createdAt AS revisionCreatedAt,
            s.id AS sectionId, s.position AS sectionPosition, s.title AS sectionTitle,
            s.durationSeconds AS sectionDurationSeconds,
            s.distanceMillimeters AS sectionDistanceMillimeters, s.instructions AS sectionInstructions,
            s.targetType AS sectionTargetType, s.distanceUnit AS sectionDistanceUnit,
            s.reps AS sectionReps, s.calories AS sectionCalories,
            s.heartRateBpm AS sectionHeartRateBpm, s.heartRateCondition AS sectionHeartRateCondition, s.sets AS sectionSets
        FROM sessions o
        JOIN workout_revisions r ON r.id = o.revisionId AND r.workoutId = o.workoutId
        JOIN workouts w ON w.id = o.workoutId
        LEFT JOIN sections s ON s.revisionId = r.id
        WHERE o.id = :id
        ORDER BY o.scheduledLocalDate, o.stableOrder, o.id, s.position
    """)
    suspend fun findSession(id: String): List<SessionRow>

    @Query("""
        UPDATE sessions SET completedAt = :now, revisionBinding = 'PINNED',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE id = :id AND completedAt IS NULL AND scheduledLocalDate <= :today
    """)
    suspend fun completeEligible(id: String, today: String, now: Long): Int

    @Query("""
        UPDATE sessions SET completedAt = NULL, revisionBinding = 'PINNED',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE id = :id AND completedAt IS NOT NULL
    """)
    suspend fun undoCompletion(id: String, now: Long): Int

    @Query("""
        UPDATE sessions SET revisionId = :next, revisionBinding = 'PINNED',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE id = :id AND revisionId = :expected AND completedAt IS NULL
    """)
    suspend fun customize(id: String, expected: String, next: String, now: Long): Int

    @Query("DELETE FROM sessions WHERE id = :id AND completedAt IS NULL")
    suspend fun removeIncomplete(id: String): Int

    // Once a session is completed or first observed as past, never automatically unpin it.
    @Query("""
        UPDATE sessions SET revisionBinding = 'PINNED',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE revisionBinding = 'FOLLOW_LATEST'
            AND (scheduledLocalDate < :today OR completedAt IS NOT NULL)
    """)
    suspend fun pinElapsed(today: String, now: Long): Int

    @Query("""
        UPDATE sessions SET revisionId = :revisionId, revisionBinding = 'FOLLOW_LATEST',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE workoutId = :workoutId AND scheduledLocalDate >= :today AND completedAt IS NULL
    """)
    suspend fun followRevision(workoutId: String, revisionId: String, today: String, now: Long): Int

    @Query("SELECT COUNT(*) FROM sessions WHERE workoutId = :workoutId AND scheduledLocalDate >= :today AND completedAt IS NULL")
    suspend fun countUpcoming(workoutId: String, today: String): Int

    @Query("""
        UPDATE sessions SET revisionBinding = 'PINNED',
            updatedAt = CASE WHEN updatedAt > :now THEN updatedAt ELSE :now END
        WHERE workoutId = :workoutId AND revisionBinding = 'FOLLOW_LATEST'
    """)
    suspend fun pinForArchive(workoutId: String, now: Long): Int

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun findEntity(id: String): SessionEntity?

    @Query("SELECT MAX(stableOrder) FROM sessions WHERE scheduledLocalDate = :date")
    suspend fun lastOrder(date: String): Long?

    @Insert
    suspend fun insertSession(session: SessionEntity)

    @Query("DELETE FROM sessions")
    suspend fun removeAll()

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    @Insert
    suspend fun insertFixtures(sessions: List<SessionEntity>)
}
