package com.sairansorosie.form.data.local

import kotlinx.serialization.Serializable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Independent date-only occurrence; recurrence and logs are later additions. */
@Serializable
@Entity(
    tableName = "sessions",
    foreignKeys = [ForeignKey(
        entity = WorkoutRevisionEntity::class,
        parentColumns = ["workoutId", "id"],
        childColumns = ["workoutId", "revisionId"],
    )],
    indices = [
        Index(value = ["workoutId", "revisionId"]),
        Index(value = ["scheduledLocalDate", "stableOrder", "id"]),
    ],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val workoutId: String,
    val revisionId: String,
    val revisionBinding: String,
    val scheduledLocalDate: String,
    val stableOrder: Long,
    val completedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
)
