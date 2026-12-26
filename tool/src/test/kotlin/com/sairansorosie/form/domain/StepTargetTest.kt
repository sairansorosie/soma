package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.measurement.*
import kotlin.test.*

class StepTargetTest {
    private val activity = ActivityType.RUNNING
    private val empty = Section("a", 0, "Warm-up", null, null, "Notes")
    private fun StepTarget.step() = applyTo(empty, activity)

    @Test fun allTargetTypesAndDefaultBpm() {
        val allTypesActivity = ActivityType.HIIT
        val targets = listOf(
            StepTarget(),
            StepTarget(StepTargetType.TIME, minutes = 15),
            StepTarget(StepTargetType.DISTANCE, whole = 1, fraction = 50, unit = StepDistanceUnit.KILOMETERS),
            StepTarget(StepTargetType.REPS, reps = 12, sets = 0),
            StepTarget(StepTargetType.CALORIES, calories = 100),
            StepTarget(StepTargetType.HEART_RATE),
        )
        assertEquals(listOf("", "15 mins", "1.5 km", "12 reps", "100 cals", "Above 150 BPM"),
            targets.map { MeasurementFormatter.stepLabel(it.applyTo(empty, allTypesActivity), allTypesActivity, MeasurementSystem.IMPERIAL) })
        targets.forEach { t ->
            val saved = t.applyTo(empty, allTypesActivity)
            assertTrue(saved.validTarget(allTypesActivity))
            assertEquals(saved, StepTarget.from(saved, allTypesActivity).applyTo(saved, allTypesActivity))
        }
        assertEquals(150, StepTarget().bpm)
    }

    @Test fun exclusiveTargetsAndValidation() {
        val time = StepTarget(StepTargetType.TIME, minutes = 1).step()
        val rate = StepTarget(StepTargetType.HEART_RATE, bpm = 120, condition = HeartRateCondition.BELOW).applyTo(time, activity)
        assertNull(rate.durationSeconds)
        assertNull(rate.distanceMillimeters)
        assertEquals("Below 120 BPM", MeasurementFormatter.stepLabel(rate, activity, MeasurementSystem.IMPERIAL))
        assertFalse(rate.copy(reps = 12).validTarget(activity))
        assertFalse(rate.copy(heartRateCondition = null).validTarget(activity))
        assertNotNull(StepTarget(StepTargetType.TIME).error(activity))
        assertNotNull(StepTarget(StepTargetType.TIME, minutes = 60).error(activity))
        assertNotNull(StepTarget(StepTargetType.DISTANCE).error(activity))
        assertNotNull(StepTarget(StepTargetType.DISTANCE, whole = 1).error(ActivityType.YOGA))
        assertNotNull(StepTarget(StepTargetType.REPS, reps = 0).error(activity))
        assertNotNull(StepTarget(StepTargetType.CALORIES, calories = 10000).error(activity))
        assertNotNull(StepTarget(StepTargetType.HEART_RATE, bpm = 0).error(activity))
        assertFalse(StepTargetType.DISTANCE in StepTargetType.available(ActivityType.MEDITATION))
    }

    @Test fun hiitAndOtherActivityTargets() {
        assertEquals(ActivityType.HIIT, ActivityType.fromCode("hiit"))
        assertEquals(ActivityType.OTHER, ActivityType.fromCode("other"))
        assertTrue(ActivityType.HIIT.supportsDistance)
        assertTrue(ActivityType.OTHER.supportsDistance)
        assertEquals(StepTargetType.entries.toList(), StepTargetType.available(ActivityType.HIIT))
        assertEquals(StepTargetType.entries.toList(), StepTargetType.available(ActivityType.OTHER))
        val distance = StepTarget(StepTargetType.DISTANCE, whole = 1)
        assertNull(distance.error(ActivityType.HIIT))
        val interval = StepTarget(StepTargetType.DISTANCE, whole = 400, unit = StepDistanceUnit.METERS)
        val hiitStep = interval.applyTo(empty, ActivityType.HIIT)
        assertTrue(hiitStep.validTarget(ActivityType.HIIT))
        assertEquals(400_000L, hiitStep.distanceMillimeters)
        assertEquals(hiitStep, StepTarget.from(hiitStep, ActivityType.HIIT).applyTo(hiitStep, ActivityType.HIIT))
        assertTrue(WorkoutDraft("Intervals", ActivityType.HIIT).putSection(hiitStep).errors().valid)
        assertEquals("400 m", MeasurementFormatter.stepLabel(hiitStep, ActivityType.HIIT, MeasurementSystem.IMPERIAL))
        val saved = distance.applyTo(empty, ActivityType.OTHER)
        assertTrue(saved.validTarget(ActivityType.OTHER))
        assertTrue(WorkoutDraft("Other workout", ActivityType.OTHER).putSection(saved).errors().valid)
        assertTrue(WorkoutDraft("Intervals", ActivityType.HIIT).errors().valid)
    }

    @Test fun distancesRoundTripAndRetainUnit() {
        for (unit in StepDistanceUnit.entries) {
            val type = if (unit == StepDistanceUnit.YARDS) ActivityType.SWIMMING else activity
            for (whole in listOf(0, 1, 1500, 9999)) for (fraction in listOf(1, 50, 99)) {
                val target = StepTarget(StepTargetType.DISTANCE, whole = whole, fraction = fraction, unit = unit)
                val saved = target.applyTo(empty, type)
                assertTrue(saved.validTarget(type))
                assertEquals(saved, StepTarget.from(saved, type).applyTo(saved, type))
            }
        }
        val swim = StepTarget(StepTargetType.DISTANCE, whole = 100, unit = StepDistanceUnit.YARDS)
            .applyTo(empty, ActivityType.SWIMMING)
        val changed = WorkoutDraft("Workout", ActivityType.SWIMMING).putSection(swim).changeActivity(activity)
        assertTrue(changed.errors().valid)
        assertEquals(swim.distanceMillimeters, changed.sections.single().distanceMillimeters)
        assertEquals(StepDistanceUnit.YARDS, changed.sections.single().distanceUnit)
    }

    @Test fun duplicateReorderAndAggregateOnlyTimeDistance() {
        val time = StepTarget(StepTargetType.TIME, minutes = 15).step()
        val distance = StepTarget(StepTargetType.DISTANCE, whole = 2).applyTo(empty.copy(id = "b"), activity)
        val rate = StepTarget(StepTargetType.HEART_RATE).applyTo(empty.copy(id = "c"), activity)
        val draft = WorkoutDraft("Run", activity).putSection(time).putSection(distance).putSection(rate)
        val duplicated = draft.duplicateSection("a", "d")
        assertEquals(listOf("a", "d", "b", "c"), duplicated.sections.map { it.id })
        assertEquals(1800L, duplicated.effective().durationSeconds)
        assertEquals(distance.distanceMillimeters, duplicated.effective().distanceMillimeters)
        assertEquals(time.instructions, duplicated.sections[1].instructions)
        val moved = duplicated.moveSection("d", 3).removeSection("a")
        assertEquals(listOf("b","c","d"), moved.sections.map { it.id })
        assertEquals(listOf(0,1,2), moved.sections.map { it.position })
        assertEquals(900L, moved.automatic().durationSeconds)
        val yoga = draft.changeActivity(ActivityType.YOGA, true)
        assertEquals(StepTargetType.NONE, yoga.sections[1].targetType)
        assertTrue(yoga.errors().valid)
        assertEquals(rate.heartRateBpm, yoga.sections[2].heartRateBpm)
    }

    @Test fun legacyMixedMeasurementsRemainReadable() {
        val legacy = empty.copy(durationSeconds = 60, distanceMillimeters = 1609344)
        assertTrue(legacy.validTarget(activity))
        assertEquals("1 min · 1 mi", MeasurementFormatter.stepLabel(legacy, activity, MeasurementSystem.IMPERIAL))
        assertEquals(PlannedMeasurements(60,1609344), WorkoutDraft("Legacy",activity).putSection(legacy).effective())
    }
    @Test fun approvedActivityMatrix() {
        val endurance = listOf(StepTargetType.NONE, StepTargetType.TIME, StepTargetType.DISTANCE,
            StepTargetType.CALORIES, StepTargetType.HEART_RATE)
        val all = StepTargetType.entries.toList()
        val studio = listOf(StepTargetType.NONE, StepTargetType.TIME, StepTargetType.REPS,
            StepTargetType.CALORIES, StepTargetType.HEART_RATE)
        val expected = mapOf(
            ActivityType.RUNNING to endurance, ActivityType.WALKING to endurance,
            ActivityType.HIKING to endurance, ActivityType.CYCLING to endurance,
            ActivityType.SWIMMING to all, ActivityType.STRENGTH to all,
            ActivityType.PILATES to studio, ActivityType.YOGA to studio,
            ActivityType.MEDITATION to listOf(StepTargetType.NONE, StepTargetType.TIME, StepTargetType.REPS),
            ActivityType.SKATING to endurance, ActivityType.HIIT to all, ActivityType.OTHER to all,
        )
        val examples = listOf(StepTarget(), StepTarget(StepTargetType.TIME, minutes = 1),
            StepTarget(StepTargetType.DISTANCE, whole = 1), StepTarget(StepTargetType.REPS),
            StepTarget(StepTargetType.CALORIES), StepTarget(StepTargetType.HEART_RATE))
        assertEquals(ActivityType.entries.toSet(), expected.keys)
        for ((activity, types) in expected) {
            assertEquals(types, StepTargetType.available(activity))
            assertEquals(StepTargetType.DISTANCE in types, activity.supportsDistance)
            for (target in examples) assertEquals(target.type in types, target.error(activity) == null)
        }
    }

    @Test fun meditationSupportsBreathRoundsAndCounts() {
        val meditation = ActivityType.MEDITATION
        for (target in listOf(
            StepTarget(StepTargetType.REPS, sets = 3, reps = 12),
            StepTarget(StepTargetType.REPS, sets = 4, reps = 0),
            StepTarget(StepTargetType.REPS, sets = 0, reps = 10),
        )) {
            val saved = target.applyTo(empty, meditation)
            assertTrue(WorkoutDraft("Breathwork", meditation).putSection(saved).errors().valid)
            assertEquals(target.sets, StepTarget.from(saved, meditation).sets)
            assertEquals(target.reps, StepTarget.from(saved, meditation).reps)
            assertEquals(saved, StepTarget.from(saved, meditation).applyTo(saved, meditation))
        }
        val saved = StepTarget(StepTargetType.REPS).applyTo(empty, meditation)
        assertEquals("3 rounds × 12 breaths", MeasurementFormatter.stepLabel(saved, meditation, MeasurementSystem.IMPERIAL))
        assertEquals("Rounds & breaths", StepTargetType.REPS.labelFor(meditation))
        for (activity in ActivityType.entries.filterNot { it == meditation }) {
            assertEquals("Sets & reps", StepTargetType.REPS.labelFor(activity))
            assertEquals("3 sets × 12 reps", MeasurementFormatter.stepLabel(saved, activity, MeasurementSystem.IMPERIAL))
        }
        for ((rounds, breaths, label) in listOf(
            Triple(1, 1, "1 round × 1 breath"),
            Triple(0, 12, "12 breaths"),
            Triple(3, 0, "3 rounds"),
            Triple(1, 0, "1 round"),
            Triple(0, 1, "1 breath"),
        )) {
            val step = StepTarget(StepTargetType.REPS, sets = rounds, reps = breaths).applyTo(empty, meditation)
            assertEquals(label, MeasurementFormatter.stepLabel(step, meditation, MeasurementSystem.IMPERIAL))
        }
        assertNotNull(StepTarget(StepTargetType.REPS, sets = 0, reps = 0).error(meditation))
    }

    @Test fun existingMeditationHeartRateTargetIsRetainedButCannotBeSelected() {
        val meditation = ActivityType.MEDITATION
        val saved = empty.copy(targetType = StepTargetType.HEART_RATE,
            heartRateBpm = 120, heartRateCondition = HeartRateCondition.BELOW)
        assertTrue(saved.validTarget(meditation))
        assertTrue(WorkoutDraft("Meditation", meditation).putSection(saved).errors().valid)
        assertEquals("Below 120 BPM", MeasurementFormatter.stepLabel(saved, meditation, MeasurementSystem.IMPERIAL))
        assertNotNull(StepTarget.from(saved, meditation).error(meditation))
        val changed = StepTarget(StepTargetType.TIME, minutes = 5).applyTo(saved, meditation)
        assertNull(changed.heartRateBpm)
        assertNull(changed.heartRateCondition)
    }

    @Test fun existingRestrictedTargetsRemainValidAndReadable() {
        val reps = empty.copy(targetType = StepTargetType.REPS, reps = 12)
        val calories = empty.copy(targetType = StepTargetType.CALORIES, calories = 20)
        assertTrue(WorkoutDraft("Run", ActivityType.RUNNING).putSection(reps).errors().valid)
        assertTrue(WorkoutDraft("Meditate", ActivityType.MEDITATION).putSection(calories).errors().valid)
        assertNotNull(StepTarget.from(reps, ActivityType.RUNNING).error(ActivityType.RUNNING))
        assertNotNull(StepTarget.from(calories, ActivityType.MEDITATION).error(ActivityType.MEDITATION))
        assertEquals("12 reps", MeasurementFormatter.stepLabel(reps, ActivityType.RUNNING, MeasurementSystem.IMPERIAL))
    }
    @Test fun setsAndRepsAreOptionalIndependently() {
        val strength = ActivityType.STRENGTH
        val default = StepTarget(StepTargetType.REPS)
        assertEquals(3, default.sets)
        assertEquals(12, default.reps)
        for ((sets, reps, label) in listOf(
            Triple(3, 12, "3 sets × 12 reps"),
            Triple(1, 1, "1 set × 1 rep"),
            Triple(0, 12, "12 reps"),
            Triple(3, 0, "3 sets"),
            Triple(1, 0, "1 set"),
            Triple(0, 1, "1 rep"),
            Triple(99, 999, "99 sets × 999 reps"),
        )) {
            val target = default.copy(sets = sets, reps = reps)
            val saved = target.applyTo(empty, strength)
            assertEquals(sets.takeIf { it > 0 }, saved.sets)
            assertEquals(reps.takeIf { it > 0 }, saved.reps)
            assertTrue(saved.validTarget(strength))
            assertEquals(label, MeasurementFormatter.stepLabel(saved, strength, MeasurementSystem.IMPERIAL))
            assertEquals(target, StepTarget.from(saved, strength))
            assertEquals(saved, StepTarget.from(saved, strength).applyTo(saved, strength))
            assertEquals(sets.takeIf { it > 0 }, WorkoutDraft("Strength", strength)
                .putSection(saved).duplicateSection(saved.id, "copy").sections.last().sets)
            assertFalse(saved.copy(durationSeconds = 60).validTarget(strength))
            val time = StepTarget(StepTargetType.TIME, minutes = 5).applyTo(saved, strength)
            assertNull(time.sets)
            assertNull(time.reps)
        }
        for (invalid in listOf(default.copy(sets = 0, reps = 0), default.copy(sets = -1),
            default.copy(sets = 100), default.copy(reps = -1), default.copy(reps = 1000))) {
            assertNotNull(invalid.error(strength))
        }
        assertFalse(empty.copy(targetType = StepTargetType.REPS).validTarget(strength))
        assertFalse(empty.copy(targetType = StepTargetType.REPS, sets = 0, reps = 12).validTarget(strength))
        assertFalse(empty.copy(sets = 3).validTarget(strength))
        val legacy = empty.copy(targetType = StepTargetType.REPS, reps = 12)
        assertEquals(0, StepTarget.from(legacy, strength).sets)
        assertEquals(legacy, StepTarget.from(legacy, strength).applyTo(legacy, strength))
    }
}
