package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.*
import kotlin.test.*

class SavedWorkoutDraftTest {
    @Test fun savedDraftPreservesLegacyValuesAndOrder() {
        val section = Section("step", 0, "Run", 300, 1000000, "Notes")
        val revision = WorkoutRevision("r1", "w", 1, "Run", ActivityType.RUNNING,
            600, 2000000, 1, 1, listOf(section))
        val draft = revision.asDraft()
        assertEquals(listOf(section), draft.sections)
        assertEquals(600L, draft.durationSeconds)
        assertEquals(2000000L, draft.distanceMillimeters)
        assertTrue(draft.errors().valid)
        assertEquals("Run", revision.title)
        assertEquals("Changed", draft.copy(title = "Changed").normalized().title)
    }
}
