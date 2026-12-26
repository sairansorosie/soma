package com.sairansorosie.form.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class LibraryRow(
    val workoutId: String,
    val workoutCreatedAt: Long,
    val workoutUpdatedAt: Long,
    val archivedAt: Long?,
    val revisionId: String,
    val revisionNumber: Int,
    val title: String,
    val activityCode: String,
    val plannedDurationSeconds: Long?,
    val plannedDistanceMillimeters: Long?,
    val effectiveAt: Long,
    val revisionCreatedAt: Long,
    val sectionId: String?,
    val sectionPosition: Int?,
    val sectionTitle: String?,
    val sectionDurationSeconds: Long?,
    val sectionDistanceMillimeters: Long?,
    val sectionInstructions: String?,
    val sectionTargetType: String?,
    val sectionDistanceUnit: String?,
    val sectionReps: Int?,
    val sectionCalories: Int?,
    val sectionHeartRateBpm: Int?,
    val sectionHeartRateCondition: String?,
    val sectionSets: Int? = null,
)

@Dao
interface WorkoutDao {
    @Query("""
        SELECT w.id AS workoutId, w.createdAt AS workoutCreatedAt,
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
        FROM workouts w
        JOIN workout_revisions r ON r.id = w.currentRevisionId AND r.workoutId = w.id
        LEFT JOIN sections s ON s.revisionId = r.id
        WHERE w.archivedAt IS NULL
        ORDER BY w.id, s.position
    """)
    fun observeLibrary(): Flow<List<LibraryRow>>

    @Query("""
        SELECT w.id AS workoutId, w.createdAt AS workoutCreatedAt,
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
        FROM workouts w
        JOIN workout_revisions r ON r.id = w.currentRevisionId AND r.workoutId = w.id
        LEFT JOIN sections s ON s.revisionId = r.id
        WHERE w.archivedAt IS NULL AND w.id = :id
        ORDER BY w.id, s.position
    """)
    suspend fun findWorkout(id: String): List<LibraryRow>

    @Query("""
        UPDATE workouts SET currentRevisionId = :next, updatedAt = :now
        WHERE id = :id AND currentRevisionId = :expected AND archivedAt IS NULL
    """)
    suspend fun advanceRevision(id: String, expected: String, next: String, now: Long): Int

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun findEntity(id: String): WorkoutEntity?

    @Query("""
        UPDATE workouts SET archivedAt = :now, updatedAt = :now
        WHERE id = :id AND archivedAt IS NULL AND currentRevisionId = :expectedRevisionId
    """)
    suspend fun archive(id: String, expectedRevisionId: String, now: Long): Int

    @Query("DELETE FROM sections")
    suspend fun removeAllSections()

    @Query("DELETE FROM workout_revisions")
    suspend fun removeAllRevisions()

    @Query("DELETE FROM workouts")
    suspend fun removeAllWorkouts()

    @Query("SELECT COUNT(*) FROM workouts")
    suspend fun count(): Int

    @Insert
    suspend fun insertWorkout(workout: WorkoutEntity)

    @Query("SELECT MAX(number) FROM workout_revisions WHERE workoutId = :workoutId")
    suspend fun lastRevisionNumber(workoutId: String): Int?

    @Insert
    suspend fun insertRevision(revision: WorkoutRevisionEntity)

    @Insert
    suspend fun insertSections(sections: List<SectionEntity>)
}
