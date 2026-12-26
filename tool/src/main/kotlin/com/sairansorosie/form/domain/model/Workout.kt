package com.sairansorosie.form.domain.model

enum class ActivityType(val code: String, val label: String) {
    RUNNING("running", "Running"), WALKING("walking", "Walking"),
    HIKING("hiking", "Hiking"), CYCLING("cycling", "Cycling"),
    SWIMMING("swimming", "Swimming"), STRENGTH("strength", "Strength"),
    PILATES("pilates", "Pilates"), YOGA("yoga", "Yoga"),
    MEDITATION("meditation", "Meditation"), SKATING("skating", "Skating"),
    HIIT("hiit", "HIIT"), OTHER("other", "Other");

    companion object {
        fun fromCode(code: String): ActivityType = entries.first { it.code == code }
    }
}

data class Section(
    val id: String,
    val position: Int,
    val title: String,
    val durationSeconds: Long?,
    val distanceMillimeters: Long?,
    val instructions: String,
    // Null targetType denotes a pre-v3 section; keep both legacy measurements readable.
    val targetType: StepTargetType? = null,
    val distanceUnit: StepDistanceUnit? = null,
    val reps: Int? = null,
    val calories: Int? = null,
    val heartRateBpm: Int? = null,
    val heartRateCondition: HeartRateCondition? = null,
    val sets: Int? = null,
)

data class WorkoutRevision(
    val id: String,
    val workoutId: String,
    val number: Int,
    val title: String,
    val activity: ActivityType,
    val plannedDurationSeconds: Long?,
    val plannedDistanceMillimeters: Long?,
    val effectiveAt: Long,
    val createdAt: Long,
    val sections: List<Section>,
)

data class Workout(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
    val revision: WorkoutRevision,
)

enum class MeasurementSystem { IMPERIAL, METRIC }
