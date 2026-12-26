package com.sairansorosie.form.data.local

import kotlinx.serialization.Serializable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import com.sairansorosie.form.domain.session.WorkoutResults
import com.sairansorosie.form.domain.session.ElevationUnit
import com.sairansorosie.form.domain.model.StepDistanceUnit

@Serializable
@Entity(tableName = "workout_logs", foreignKeys = [ForeignKey(
    entity = SessionEntity::class, parentColumns = ["id"], childColumns = ["sessionId"],
    onDelete = ForeignKey.CASCADE,
)])
data class WorkoutLogEntity(
    @PrimaryKey val sessionId: String,
    val durationSeconds: Long?,
    val distanceMillimeters: Long?,
    val elevationGainMillimeters: Long?,
    val averageHeartRateBpm: Int?,
    val caloriesKcal: Int?,
    val effort: Int?,
    val satisfaction: Int?,
    val notes: String?,
    val updatedAt: Long,
    val distanceUnit: String? = null,
    val elevationUnit: String? = null,
) {
    fun results() = WorkoutResults(durationSeconds, distanceMillimeters, elevationGainMillimeters,
        averageHeartRateBpm, caloriesKcal, effort, satisfaction, notes,
        StepDistanceUnit.entries.firstOrNull { it.name == distanceUnit },
        ElevationUnit.entries.firstOrNull { it.name == elevationUnit })
}
