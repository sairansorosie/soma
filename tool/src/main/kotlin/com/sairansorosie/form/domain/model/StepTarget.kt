package com.sairansorosie.form.domain.model

import java.math.BigDecimal
import java.math.RoundingMode

enum class StepTargetType(val label: String) {
    NONE("None"), TIME("Time"), DISTANCE("Distance"), REPS("Sets & reps"),
    CALORIES("Calories"), HEART_RATE("Heart rate");

    fun labelFor(activity: ActivityType): String =
        if (this == REPS && activity == ActivityType.MEDITATION) "Rounds & breaths" else label
    companion object {
        fun available(activity: ActivityType): List<StepTargetType> = when (activity) {
            ActivityType.RUNNING, ActivityType.WALKING, ActivityType.HIKING,
            ActivityType.CYCLING, ActivityType.SKATING -> listOf(NONE, TIME, DISTANCE, CALORIES, HEART_RATE)
            ActivityType.SWIMMING, ActivityType.STRENGTH, ActivityType.HIIT, ActivityType.OTHER -> entries.toList()
            ActivityType.PILATES, ActivityType.YOGA -> listOf(NONE, TIME, REPS, CALORIES, HEART_RATE)
            ActivityType.MEDITATION -> listOf(NONE, TIME, REPS)
        }
    }
}

enum class StepDistanceUnit(val label: String, val mmPerUnit: String) {
    METERS("m", "1000"), KILOMETERS("km", "1000000"), MILES("mi", "1609344"), YARDS("yd", "914.4");
    companion object {
        fun available(activity: ActivityType, retained: StepDistanceUnit? = null) =
            entries.filter { it != YARDS || activity == ActivityType.SWIMMING || it == retained }
    }
    fun millimeters(whole: Int, fraction: Int): Long {
        require(whole in 0..9999 && fraction in 0..99)
        return BigDecimal.valueOf(whole * 100L + fraction, 2)
            .multiply(BigDecimal(mmPerUnit)).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }
}

enum class HeartRateCondition(val label: String) { ABOVE("Above"), BELOW("Below") }

/** Draft-only target picker values. Only the selected target is persisted. */
data class StepTarget(
    val type: StepTargetType = StepTargetType.NONE,
    val hours: Int = 0,
    val minutes: Int = 0,
    val seconds: Int = 0,
    val whole: Int = 0,
    val fraction: Int = 0,
    val unit: StepDistanceUnit = StepDistanceUnit.MILES,
    val reps: Int = 12,
    val calories: Int = 1,
    val bpm: Int = 150,
    val condition: HeartRateCondition = HeartRateCondition.ABOVE,
    val sets: Int = 3,
) {
    fun error(activity: ActivityType): String? = when {
        type !in StepTargetType.available(activity) -> "Choose a duration type for this activity"
        type == StepTargetType.TIME && (hours !in 0..99 || minutes !in 0..59 || seconds !in 0..59 ||
            hours + minutes + seconds == 0) -> "Set a positive time"
        type == StepTargetType.DISTANCE && (unit !in StepDistanceUnit.available(activity, unit) ||
            whole !in 0..9999 || fraction !in 0..99 || whole + fraction == 0) -> "Set a positive distance"
        type == StepTargetType.REPS && (sets !in 0..99 || reps !in 0..999) ->
            if (activity == ActivityType.MEDITATION) "Set 0 to 99 rounds and 0 to 999 breaths"
            else "Set 0 to 99 sets and 0 to 999 reps"
        type == StepTargetType.REPS && sets == 0 && reps == 0 ->
            if (activity == ActivityType.MEDITATION) "Set at least one round or breath"
            else "Set at least one set or rep"
        type == StepTargetType.CALORIES && calories !in 1..9999 -> "Set calories from 1 to 9999"
        type == StepTargetType.HEART_RATE && bpm !in 1..999 -> "Set a positive BPM"
        else -> null
    }

    fun applyTo(section: Section, activity: ActivityType): Section {
        require(error(activity) == null)
        return section.copy(
            targetType = type,
            durationSeconds = if (type == StepTargetType.TIME) hours * 3600L + minutes * 60L + seconds else null,
            distanceMillimeters = if (type == StepTargetType.DISTANCE) unit.millimeters(whole, fraction) else null,
            distanceUnit = unit.takeIf { type == StepTargetType.DISTANCE },
            reps = reps.takeIf { type == StepTargetType.REPS && it > 0 },
            sets = sets.takeIf { type == StepTargetType.REPS && it > 0 },
            calories = calories.takeIf { type == StepTargetType.CALORIES },
            heartRateBpm = bpm.takeIf { type == StepTargetType.HEART_RATE },
            heartRateCondition = condition.takeIf { type == StepTargetType.HEART_RATE },
        )
    }

    companion object {
        fun from(section: Section, activity: ActivityType): StepTarget {
            val type = section.targetType ?: when {
                (section.durationSeconds ?: 0) > 0 -> StepTargetType.TIME
                (section.distanceMillimeters ?: 0) > 0 -> StepTargetType.DISTANCE
                else -> StepTargetType.NONE
            }
            val unit = section.distanceUnit ?: if (activity == ActivityType.SWIMMING) StepDistanceUnit.METERS else StepDistanceUnit.MILES
            val hundredths = BigDecimal.valueOf(section.distanceMillimeters ?: 0)
                .multiply(BigDecimal(100)).divide(BigDecimal(unit.mmPerUnit), 0, RoundingMode.HALF_UP)
                .coerceIn(BigDecimal.ZERO, BigDecimal(999999)).toInt()
            val time = section.durationSeconds ?: 0L
            return StepTarget(type, (time / 3600).coerceIn(0,99).toInt(), (time % 3600 / 60).toInt(),
                (time % 60).toInt(), hundredths / 100, hundredths % 100, unit,
                section.reps ?: if (type == StepTargetType.REPS) 0 else 12,
                section.calories ?: 1, section.heartRateBpm ?: 150,
                section.heartRateCondition ?: HeartRateCondition.ABOVE,
                sets = section.sets ?: if (type == StepTargetType.REPS) 0 else 3)
        }
    }
}

/** Validate stored target structure independently of picker eligibility, preserving existing targets.
 * Legacy sections may have both time and distance; explicit targets must be exclusive.
 */
fun Section.validTarget(activity: ActivityType): Boolean {
    val type = targetType ?: return distanceUnit == null && reps == null && sets == null && calories == null &&
        heartRateBpm == null && heartRateCondition == null
    if (type != StepTargetType.REPS && sets != null) return false
    val fields = listOf(durationSeconds != null, distanceMillimeters != null,
        reps != null || sets != null, calories != null, heartRateBpm != null).count { it }
    if (fields != if (type == StepTargetType.NONE) 0 else 1) return false
    if ((distanceUnit != null) != (type == StepTargetType.DISTANCE) ||
        (heartRateCondition != null) != (type == StepTargetType.HEART_RATE)) return false
    return when (type) {
        StepTargetType.NONE -> true
        StepTargetType.TIME -> durationSeconds?.let { it in 1L..359999L } == true
        StepTargetType.DISTANCE -> activity.supportsDistance && distanceMillimeters != null && distanceMillimeters > 0 &&
            distanceUnit != null && distanceUnit in StepDistanceUnit.available(activity, distanceUnit) &&
            StepTarget.from(this, activity).let { it.unit.millimeters(it.whole,it.fraction) == distanceMillimeters }
        StepTargetType.REPS -> (reps != null || sets != null) &&
            (reps == null || reps in 1..999) && (sets == null || sets in 1..99)
        StepTargetType.CALORIES -> calories?.let { it in 1..9999 } == true
        StepTargetType.HEART_RATE -> heartRateBpm?.let { it in 1..999 } == true
    }
}
