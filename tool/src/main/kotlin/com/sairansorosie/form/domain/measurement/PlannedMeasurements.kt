package com.sairansorosie.form.domain.measurement

import com.sairansorosie.form.domain.model.WorkoutRevision
import com.sairansorosie.form.domain.model.Section
import com.sairansorosie.form.domain.model.StepDistanceUnit
import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.MeasurementSystem
import java.math.BigDecimal
import java.math.RoundingMode

data class PlannedMeasurements(val durationSeconds: Long?, val distanceMillimeters: Long?)

object PlannedMeasurementResolver {
    fun resolve(revision: WorkoutRevision): PlannedMeasurements =
        resolve(revision.plannedDurationSeconds, revision.plannedDistanceMillimeters, revision.sections)

    fun resolve(duration: Long?, distance: Long?, sections: List<Section>): PlannedMeasurements =
        PlannedMeasurements(effective(duration, sections.map { it.durationSeconds }),
            effective(distance, sections.map { it.distanceMillimeters }))

    private fun effective(manual: Long?, sections: List<Long?>): Long? {
        require(manual == null || manual > 0) { "Manual measurement must be positive" }
        var sum = 0L
        for (value in sections.filterNotNull()) {
            require(value >= 0) { "Section measurement cannot be negative" }
            sum = Math.addExact(sum, value)
        }
        return manual ?: sum.takeIf { it > 0 }
    }
}

/** Proposed display precision for M1 review; stored values never rounded here. */
object MeasurementFormatter {
    fun duration(seconds: Long?): String? {
        if (seconds == null || seconds <= 0) return null
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val remainder = seconds % 60
        return listOfNotNull(
            hours.takeIf { it > 0 }?.let { "$it " + if (it == 1L) "hr" else "hrs" },
            minutes.takeIf { it > 0 }?.let { "$it " + if (it == 1L) "min" else "mins" },
            remainder.takeIf { it > 0 }?.let { "$it " + if (it == 1L) "sec" else "secs" },
        ).joinToString(" ")
    }

    fun distance(mm: Long?, activity: ActivityType, system: MeasurementSystem): String? {
        if (mm == null || mm <= 0) return null
        val swimming = activity == ActivityType.SWIMMING
        val (divisor, unit) = when {
            system == MeasurementSystem.IMPERIAL && swimming -> "914.4" to "yd"
            system == MeasurementSystem.IMPERIAL -> "1609344" to "mi"
            swimming -> "1000" to "m"
            else -> "1000000" to "km"
        }
        return distanceValue(mm, divisor, unit)
    }

    fun distance(mm: Long?, unit: StepDistanceUnit): String? =
        mm?.takeIf { it > 0 }?.let { distanceValue(it, unit.mmPerUnit, unit.label) }

    private fun distanceValue(mm: Long, divisor: String, unit: String): String {
        val rounded = BigDecimal.valueOf(mm).divide(BigDecimal(divisor), 2, RoundingMode.HALF_UP)
        val suffix = if (unit == "yd" && rounded.compareTo(BigDecimal.ONE) != 0) "yds" else unit
        return if (rounded.signum() == 0) "<0.01 $suffix"
        else "${rounded.stripTrailingZeros().toPlainString()} $suffix"
    }

    fun stepLabel(section: Section, activity: ActivityType, system: MeasurementSystem): String {
        val unit = section.distanceUnit
        val mm = section.distanceMillimeters
        val distance = if (unit != null && mm != null && mm > 0) distanceValue(mm, unit.mmPerUnit, unit.label)
            else distance(mm, activity, system)
        val meditation = activity == ActivityType.MEDITATION
        return listOfNotNull(duration(section.durationSeconds), distance,
            listOfNotNull(
                section.sets?.takeIf { it > 0 }?.let {
                    "$it " + if (meditation) { if (it == 1) "round" else "rounds" }
                    else { if (it == 1) "set" else "sets" }
                },
                section.reps?.takeIf { it > 0 }?.let {
                    "$it " + if (meditation) { if (it == 1) "breath" else "breaths" }
                    else { if (it == 1) "rep" else "reps" }
                },
            ).joinToString(" × ").takeIf { it.isNotEmpty() },
            section.calories?.let { "$it " + if (it == 1) "cal" else "cals" },
            section.heartRateBpm?.let { bpm -> section.heartRateCondition?.let { "${it.label} $bpm BPM" } }
        ).joinToString(" · ")
    }

    fun label(measurements: PlannedMeasurements, activity: ActivityType, system: MeasurementSystem): String =
        listOfNotNull(duration(measurements.durationSeconds), distance(measurements.distanceMillimeters, activity, system))
            .joinToString(" · ")
}
