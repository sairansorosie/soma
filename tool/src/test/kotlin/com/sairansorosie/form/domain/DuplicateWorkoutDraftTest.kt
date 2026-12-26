package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.*
import kotlin.test.*

class DuplicateWorkoutDraftTest {
    @Test fun copyPreservesPrescriptionWithIndependentIds() {
        val steps = listOf(
            Section("a", 0, "Warm up", 300, null, "Easy", targetType = StepTargetType.TIME),
            Section("b", 1, "Run", null, 1000000, "Steady", targetType = StepTargetType.DISTANCE,
                distanceUnit = StepDistanceUnit.KILOMETERS),
            Section("c", 2, "Finish", null, null, "", targetType = StepTargetType.HEART_RATE,
                heartRateBpm = 150, heartRateCondition = HeartRateCondition.BELOW),
        )
        val source = WorkoutRevision("r2", "w", 2, "Run", ActivityType.RUNNING, 600, 2000000, 1, 1, steps)
        var next = 0
        val copy = source.duplicateDraft { "new-${next++}" }
        assertEquals("Run copy", copy.title)
        assertEquals(source.asDraft().copy(title = copy.title), copy.copy(sections = copy.sections.mapIndexed { i, s -> s.copy(id = steps[i].id) }))
        assertEquals(listOf("new-0", "new-1", "new-2"), copy.sections.map { it.id })
        assertTrue(copy.errors().valid)
        assertEquals(3, source.sections.size)
        assertEquals(2, copy.removeSection("new-0").sections.size)
    }

    @Test fun emptyWorkoutCopiesWithoutAddingTemplateSteps() {
        val source = WorkoutRevision("r1", "w", 1, "Empty", ActivityType.YOGA, null, null, 1, 1, emptyList())
        assertTrue(source.duplicateDraft { error("No step ID needed") }.sections.isEmpty())
    }
}
