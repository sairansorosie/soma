package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.session.*
import kotlin.test.*

class WorkoutResultsTest {
    @Test fun allActivityFieldCombinations() {
        val expected = mapOf(
            ActivityType.RUNNING to "DURATION DISTANCE ELEVATION HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.WALKING to "DURATION DISTANCE ELEVATION HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.HIKING to "DURATION DISTANCE ELEVATION HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.CYCLING to "DURATION DISTANCE ELEVATION HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.SWIMMING to "DURATION DISTANCE HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.STRENGTH to "DURATION DISTANCE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.PILATES to "DURATION CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.YOGA to "DURATION CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.MEDITATION to "DURATION HEART_RATE EFFORT SATISFACTION NOTES",
            ActivityType.SKATING to "DURATION DISTANCE HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.HIIT to "DURATION DISTANCE HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
            ActivityType.OTHER to "DURATION DISTANCE HEART_RATE CALORIES EFFORT SATISFACTION NOTES",
        )
        for (activity in ActivityType.entries) {
            val fields = expected.getValue(activity).split(" ").toSet()
            for (field in ResultField.entries) assertEquals(field.name in fields, field in ResultField.available(activity))
            WorkoutResults().validate(activity)
        }
    }

    @Test fun absentAndExplicitZeroAreDifferent() {
        assertTrue(WorkoutResults(notes = "  ").isEmpty())
        assertFalse(WorkoutResults(elevationGainMillimeters = 0).isEmpty())
        assertFalse(WorkoutResults(caloriesKcal = 0).isEmpty())
        WorkoutResults(elevationGainMillimeters = 0, caloriesKcal = 0).validate(ActivityType.RUNNING)
        assertFailsWith<IllegalArgumentException> { WorkoutResults(durationSeconds = 0).validate(ActivityType.RUNNING) }
        assertFailsWith<IllegalArgumentException> { WorkoutResults(distanceMillimeters = 0).validate(ActivityType.RUNNING) }
    }

    @Test fun validatesEligibilityAndRatingsIndependently() {
        WorkoutResults(effort = 1, satisfaction = 5, averageHeartRateBpm = 60).validate(ActivityType.MEDITATION)
        assertFailsWith<IllegalArgumentException> { WorkoutResults(caloriesKcal = 5).validate(ActivityType.MEDITATION) }
        assertFailsWith<IllegalArgumentException> { WorkoutResults(averageHeartRateBpm = 100).validate(ActivityType.STRENGTH) }
        assertFailsWith<IllegalArgumentException> { WorkoutResults(effort = 6).validate(ActivityType.RUNNING) }
        assertFailsWith<IllegalArgumentException> { WorkoutResults(satisfaction = 0).validate(ActivityType.RUNNING) }
    }
}
