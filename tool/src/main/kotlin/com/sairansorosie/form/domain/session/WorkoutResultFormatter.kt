package com.sairansorosie.form.domain.session

import com.sairansorosie.form.domain.measurement.MeasurementFormatter
import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.MeasurementSystem
import com.sairansorosie.form.domain.model.StepDistanceUnit
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.roundToLong

internal data class ResultMetric(val label: String, val value: String)

/** Shared display formatting; actual quantities remain unchanged in storage. */
internal object WorkoutResultFormatter {
    fun value(field: ResultField, results: WorkoutResults, activity: ActivityType,
              system: MeasurementSystem): String? = when (field) {
        ResultField.DURATION -> MeasurementFormatter.duration(results.durationSeconds)
        ResultField.DISTANCE -> results.distanceUnit?.let { MeasurementFormatter.distance(results.distanceMillimeters, it) }
            ?: MeasurementFormatter.distance(results.distanceMillimeters, activity, system)
        ResultField.ELEVATION -> results.elevationGainMillimeters?.let {
            val unit = results.elevationUnit ?: if (system == MeasurementSystem.IMPERIAL) ElevationUnit.FEET else ElevationUnit.METERS
            "${(it / unit.mmPerUnit).roundToLong()} ${unit.label}"
        }
        ResultField.HEART_RATE -> results.averageHeartRateBpm?.let { "$it BPM" }
        ResultField.CALORIES -> results.caloriesKcal?.let { "$it kcal" }
        ResultField.EFFORT -> results.effort?.let { effortLabels.getOrNull(it - 1) }
        ResultField.SATISFACTION -> results.satisfaction?.let { satisfactionLabels.getOrNull(it - 1) }
        ResultField.NOTES -> results.notes?.takeIf { it.isNotBlank() }
    }

    fun metrics(results: WorkoutResults, activity: ActivityType, system: MeasurementSystem): List<ResultMetric> =
        buildList {
            ResultField.available(activity).filter { it != ResultField.NOTES }.forEach { field ->
                value(field, results, activity, system)?.let { add(ResultMetric(field.label, it)) }
                if (field == ResultField.DISTANCE) average(results, activity, system)?.let { add(it) }
            }
        }

    /** Session average, never moving pace or speed. Both actual inputs must be positive. */
    fun average(results: WorkoutResults, activity: ActivityType, system: MeasurementSystem): ResultMetric? {
        val seconds = results.durationSeconds?.takeIf { it > 0 } ?: return null
        val mm = results.distanceMillimeters?.takeIf { it > 0 } ?: return null
        val imperial = results.distanceUnit?.let { it == StepDistanceUnit.MILES || it == StepDistanceUnit.YARDS }
            ?: (system == MeasurementSystem.IMPERIAL)
        val landUnit = if (imperial) 1609344.0 else 1000000.0
        return when (activity) {
            ActivityType.RUNNING, ActivityType.WALKING, ActivityType.HIKING ->
                ResultMetric("Avg. pace", pace(seconds * landUnit / mm, if (imperial) "mi" else "km"))
            ActivityType.SWIMMING ->
                ResultMetric("Avg. pace", pace(seconds * (if (imperial) 91440.0 else 100000.0) / mm,
                    if (imperial) "100 yd" else "100 m"))
            ActivityType.CYCLING, ActivityType.SKATING -> {
                // Round once, so an exact half tenth cannot drift below the boundary.
                val speed = BigDecimal.valueOf(mm).multiply(BigDecimal.valueOf(3600L))
                    .divide(BigDecimal.valueOf(landUnit).multiply(BigDecimal.valueOf(seconds)),
                        1, RoundingMode.HALF_UP)
                val unit = if (imperial) "mph" else "km/h"
                ResultMetric("Avg. speed", if (speed.signum() == 0) "<0.1 $unit" else "${speed.toPlainString()} $unit")
            }
            else -> null
        }
    }

    private fun pace(seconds: Double, unit: String): String {
        val rounded = seconds.roundToLong()
        if (rounded == 0L) return "<0:01 /$unit"
        return "${rounded / 60}:${(rounded % 60).toString().padStart(2, '0')} /$unit"
    }
}
