package com.sairansorosie.form.domain.session

import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.StepDistanceUnit

enum class ResultField(val label: String) {
    DURATION("Duration"), DISTANCE("Distance"), ELEVATION("Elevation gain"),
    HEART_RATE("Avg. heart rate"), CALORIES("Calories"), EFFORT("Effort"),
    SATISFACTION("Satisfaction"), NOTES("Notes");

    companion object {
        fun available(activity: ActivityType): List<ResultField> = entries.filter { field ->
            when (field) {
                DURATION, EFFORT, SATISFACTION, NOTES -> true
                DISTANCE -> activity !in setOf(ActivityType.PILATES, ActivityType.YOGA, ActivityType.MEDITATION)
                ELEVATION -> activity in setOf(ActivityType.RUNNING, ActivityType.WALKING, ActivityType.HIKING, ActivityType.CYCLING)
                HEART_RATE -> activity !in setOf(ActivityType.STRENGTH, ActivityType.PILATES, ActivityType.YOGA)
                CALORIES -> activity != ActivityType.MEDITATION
            }
        }
    }
}

internal val effortLabels = listOf("Very easy", "Easy", "Moderate", "Hard", "Very hard")
internal val satisfactionLabels = listOf("Very dissatisfied", "Dissatisfied", "Neutral", "Satisfied", "Very satisfied")

data class WorkoutResults(
    val durationSeconds: Long? = null,
    val distanceMillimeters: Long? = null,
    val elevationGainMillimeters: Long? = null,
    val averageHeartRateBpm: Int? = null,
    val caloriesKcal: Int? = null,
    val effort: Int? = null,
    val satisfaction: Int? = null,
    val notes: String? = null,
    val distanceUnit: StepDistanceUnit? = null,
    val elevationUnit: ElevationUnit? = null,
) {
    fun value(field: ResultField): Any? = when (field) {
        ResultField.DURATION -> durationSeconds
        ResultField.DISTANCE -> distanceMillimeters
        ResultField.ELEVATION -> elevationGainMillimeters
        ResultField.HEART_RATE -> averageHeartRateBpm
        ResultField.CALORIES -> caloriesKcal
        ResultField.EFFORT -> effort
        ResultField.SATISFACTION -> satisfaction
        ResultField.NOTES -> notes?.takeIf { it.isNotBlank() }
    }

    fun isEmpty(): Boolean = ResultField.entries.all { value(it) == null }

    fun validate(activity: ActivityType) {
        require(ResultField.entries.all { it in ResultField.available(activity) || value(it) == null })
        require(distanceUnit == null || distanceMillimeters != null)
        require(elevationUnit == null || elevationGainMillimeters != null)
        require(durationSeconds == null || durationSeconds in 1L..359999L)
        require(distanceMillimeters == null || distanceMillimeters > 0)
        require(elevationGainMillimeters == null || elevationGainMillimeters >= 0)
        require(averageHeartRateBpm == null || averageHeartRateBpm in 1..999)
        require(caloriesKcal == null || caloriesKcal in 0..9999)
        require(effort == null || effort in 1..5)
        require(satisfaction == null || satisfaction in 1..5)
    }
}
