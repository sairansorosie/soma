package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.MeasurementSystem
import com.sairansorosie.form.domain.model.StepDistanceUnit
import com.sairansorosie.form.domain.session.*
import kotlin.test.*

class WorkoutResultFormatterTest {
    private val imperial = MeasurementSystem.IMPERIAL
    private val metric = MeasurementSystem.METRIC

    @Test fun sparseResultsKeepExplicitZeroAndHideBlankNotes() {
        val empty = WorkoutResults(notes = " ")
        assertTrue(WorkoutResultFormatter.metrics(empty, ActivityType.RUNNING, imperial).isEmpty())
        assertNull(WorkoutResultFormatter.value(ResultField.NOTES, empty, ActivityType.RUNNING, imperial))
        val partial = WorkoutResults(elevationGainMillimeters = 0, caloriesKcal = 0)
        assertEquals(listOf(ResultMetric("Elevation gain", "0 ft"), ResultMetric("Calories", "0 kcal")),
            WorkoutResultFormatter.metrics(partial, ActivityType.RUNNING, imperial))
        assertTrue(WorkoutResultFormatter.metrics(partial.copy(elevationGainMillimeters = null, caloriesKcal = null),
            ActivityType.RUNNING, imperial).isEmpty())
    }

    @Test fun landPaceUsesActualDistanceAndDuration() {
        val run = WorkoutResults(durationSeconds = 1800, distanceMillimeters = 3 * 1609344L)
        for (activity in listOf(ActivityType.RUNNING, ActivityType.WALKING, ActivityType.HIKING)) {
            assertEquals(ResultMetric("Avg. pace", "10:00 /mi"), WorkoutResultFormatter.average(run, activity, imperial))
            assertEquals(ResultMetric("Avg. pace", "6:13 /km"), WorkoutResultFormatter.average(run, activity, metric))
        }
        assertEquals("5:00 /mi", WorkoutResultFormatter.average(run.copy(durationSeconds = 900), ActivityType.RUNNING, imperial)?.value)
    }

    @Test fun cyclingAndSkatingUseSpeed() {
        val ride = WorkoutResults(durationSeconds = 3600, distanceMillimeters = 10 * 1609344L)
        for (activity in listOf(ActivityType.CYCLING, ActivityType.SKATING)) {
            assertEquals(ResultMetric("Avg. speed", "10.0 mph"), WorkoutResultFormatter.average(ride, activity, imperial))
            assertEquals(ResultMetric("Avg. speed", "16.1 km/h"), WorkoutResultFormatter.average(ride, activity, metric))
        }
    }

    @Test fun speedRoundsHalfUpAtAnExactDecimalBoundary() {
        // 16.90 km in 40 minutes is exactly 25.35 km/h.
        val ride = WorkoutResults(durationSeconds = 2400,
            distanceMillimeters = StepDistanceUnit.KILOMETERS.millimeters(16, 90),
            distanceUnit = StepDistanceUnit.KILOMETERS)
        for (activity in listOf(ActivityType.CYCLING, ActivityType.SKATING)) {
            assertEquals("25.4 km/h", WorkoutResultFormatter.average(ride, activity, imperial)?.value)
            val shorter = ride.copy(distanceMillimeters = StepDistanceUnit.KILOMETERS.millimeters(16, 89))
            assertEquals("25.3 km/h", WorkoutResultFormatter.average(shorter, activity, imperial)?.value)
        }
    }

    @Test fun swimmingUsesHundredUnitPace() {
        val swim = WorkoutResults(durationSeconds = 600, distanceMillimeters = 457200)
        assertEquals("2:00 /100 yd", WorkoutResultFormatter.average(swim, ActivityType.SWIMMING, imperial)?.value)
        assertEquals("2:11 /100 m", WorkoutResultFormatter.average(swim, ActivityType.SWIMMING, metric)?.value)
    }

    @Test fun unsupportedOrMissingInputsNeverProduceAverages() {
        val valid = WorkoutResults(durationSeconds = 600, distanceMillimeters = 1000000)
        for (activity in listOf(ActivityType.STRENGTH, ActivityType.PILATES, ActivityType.YOGA,
            ActivityType.MEDITATION, ActivityType.HIIT, ActivityType.OTHER)) {
            assertNull(WorkoutResultFormatter.average(valid, activity, imperial))
        }
        for (invalid in listOf(valid.copy(durationSeconds = null), valid.copy(durationSeconds = 0),
            valid.copy(distanceMillimeters = null), valid.copy(distanceMillimeters = 0))) {
            assertNull(WorkoutResultFormatter.average(invalid, ActivityType.RUNNING, imperial))
        }
    }

    @Test fun roundingCarriesSecondsAndFiltersUnsupportedFields() {
        val run = WorkoutResults(durationSeconds = 3599, distanceMillimeters = 10 * 1609344L)
        assertEquals("6:00 /mi", WorkoutResultFormatter.average(run, ActivityType.RUNNING, imperial)?.value)
        val sparse = WorkoutResults(effort = 1, satisfaction = 5, caloriesKcal = 200)
        assertEquals(listOf(ResultMetric("Effort", "Very easy"), ResultMetric("Satisfaction", "Very satisfied")),
            WorkoutResultFormatter.metrics(sparse, ActivityType.MEDITATION, imperial))
    }
    @Test fun chosenUnitsOverrideLegacyDisplayDefaults() {
        val run = WorkoutResults(durationSeconds = 600, distanceMillimeters = 2000000,
            elevationGainMillimeters = 120000, distanceUnit = StepDistanceUnit.KILOMETERS,
            elevationUnit = ElevationUnit.METERS)
        assertEquals("2 km", WorkoutResultFormatter.value(ResultField.DISTANCE, run, ActivityType.RUNNING, imperial))
        assertEquals("120 m", WorkoutResultFormatter.value(ResultField.ELEVATION, run, ActivityType.RUNNING, imperial))
        assertEquals("5:00 /km", WorkoutResultFormatter.average(run, ActivityType.RUNNING, imperial)?.value)
        assertEquals("12.0 km/h", WorkoutResultFormatter.average(run, ActivityType.CYCLING, imperial)?.value)
        val swim = run.copy(durationSeconds = 600, distanceMillimeters = 457200, distanceUnit = StepDistanceUnit.YARDS)
        assertEquals("500 yds", WorkoutResultFormatter.value(ResultField.DISTANCE, swim, ActivityType.SWIMMING, metric))
        assertEquals("2:00 /100 yd", WorkoutResultFormatter.average(swim, ActivityType.SWIMMING, metric)?.value)
        assertEquals("0 m", WorkoutResultFormatter.value(ResultField.ELEVATION, run.copy(elevationGainMillimeters = 0), ActivityType.RUNNING, imperial))
    }
}
