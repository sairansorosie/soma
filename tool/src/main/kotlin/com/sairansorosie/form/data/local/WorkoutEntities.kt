package com.sairansorosie.form.data.local

import kotlinx.serialization.Serializable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Serializable
@Entity(
    tableName = "workouts",
    foreignKeys = [ForeignKey(
        entity = WorkoutRevisionEntity::class,
        parentColumns = ["workoutId", "id"],
        childColumns = ["id", "currentRevisionId"],
        deferred = true,
    )],
    indices = [Index(value = ["id", "currentRevisionId"])],
)
data class WorkoutEntity(
    @PrimaryKey val id: String,
    val currentRevisionId: String,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
)

@Serializable
@Entity(
    tableName = "workout_revisions",
    foreignKeys = [ForeignKey(entity = WorkoutEntity::class, parentColumns = ["id"], childColumns = ["workoutId"])],
    indices = [Index(value = ["workoutId", "number"], unique = true), Index(value = ["workoutId", "id"], unique = true)],
)
data class WorkoutRevisionEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val number: Int,
    val title: String,
    val activityCode: String,
    val plannedDurationSeconds: Long?,
    val plannedDistanceMillimeters: Long?,
    val effectiveAt: Long,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "sections",
    foreignKeys = [ForeignKey(entity = WorkoutRevisionEntity::class, parentColumns = ["id"], childColumns = ["revisionId"])],
    indices = [Index(value = ["revisionId", "position"], unique = true)],
)
data class SectionEntity(
    @PrimaryKey val id: String,
    val revisionId: String,
    val position: Int,
    val title: String,
    val durationSeconds: Long?,
    val distanceMillimeters: Long?,
    val instructions: String,
    val targetType: String? = null,
    val distanceUnit: String? = null,
    val reps: Int? = null,
    val calories: Int? = null,
    val heartRateBpm: Int? = null,
    val heartRateCondition: String? = null,
    val sets: Int? = null,
)
