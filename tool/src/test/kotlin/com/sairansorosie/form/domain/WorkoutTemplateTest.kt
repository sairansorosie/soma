package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.*
import kotlin.test.*

class WorkoutTemplateTest {
    @Test fun titlesAvoidCaseInsensitiveCollisions() {
        assertEquals("Running Workout 3", WorkoutTemplate.title(ActivityType.RUNNING,
            listOf("running workout", "Running Workout 2")))
        assertEquals("Running Workout 2", WorkoutTemplate.title(ActivityType.RUNNING,
            listOf("Running Workout", "Running Workout 3")))
    }

    @Test fun allActivitiesHaveValidIndependentStarterSteps() {
        for (activity in ActivityType.entries) {
            var id = 0
            val draft = WorkoutTemplate.create(activity, emptyList()) { (++id).toString() }
            val expectedTitles = when (activity) {
                ActivityType.MEDITATION -> listOf("Meditation")
                ActivityType.STRENGTH -> listOf("Warm up", "Workout 1", "Cool down")
                else -> listOf("Warm up", activity.label, "Cool down")
            }
            assertEquals(expectedTitles, draft.sections.map { it.title })
            assertEquals(draft.sections.indices.toList(), draft.sections.map { it.position })
            assertTrue(draft.sections.all { it.validTarget(activity) })
            if (activity == ActivityType.STRENGTH) {
                assertEquals(listOf(StepTargetType.TIME, StepTargetType.REPS, StepTargetType.TIME), draft.sections.map { it.targetType })
                assertEquals(listOf(300L, null, 300L), draft.sections.map { it.durationSeconds })
                assertEquals(3, draft.sections[1].sets)
                assertEquals(12, draft.sections[1].reps)
            } else assertTrue(draft.sections.all { it.targetType == StepTargetType.TIME })
            assertTrue(draft.errors().valid)
            assertTrue(draft.copy(sections = emptyList()).errors().valid)
            assertEquals(if (activity == ActivityType.MEDITATION) "Step 2" else "Step 4",
                WorkoutTemplate.nextStepTitle(draft.sections))
            val expected = when (activity) {
                ActivityType.HIKING -> 70
                ActivityType.CYCLING, ActivityType.SKATING -> 40
                ActivityType.STRENGTH -> 10
                ActivityType.HIIT -> 25
                ActivityType.MEDITATION -> 10
                else -> 30
            }
            assertEquals(expected * 60L, draft.effective().durationSeconds)
        }
    }
}
