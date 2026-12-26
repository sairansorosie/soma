package com.sairansorosie.form.domain

import com.sairansorosie.form.ui.details.WorkoutOption
import com.sairansorosie.form.ui.details.workoutOptions
import com.sairansorosie.form.ui.details.labelFor
import kotlin.test.*

class WorkoutOptionsTest {
    @Test fun libraryAndCalendarActionsAreDistinct() {
        assertEquals(listOf(WorkoutOption.EDIT, WorkoutOption.DUPLICATE, WorkoutOption.DELETE, WorkoutOption.ADD_TO_CALENDAR),
            workoutOptions(false, true, false))
        assertEquals(listOf(WorkoutOption.EDIT, WorkoutOption.REMOVE_FROM_CALENDAR),
            workoutOptions(true, true, false))
    }

    @Test fun archivedAndCompletedOccurrencesKeepHistory() {
        assertEquals(listOf(WorkoutOption.EDIT, WorkoutOption.REMOVE_FROM_CALENDAR), workoutOptions(true, false, false))
        assertEquals(listOf(WorkoutOption.UNDO_COMPLETION), workoutOptions(true, false, true))
        assertEquals(listOf(WorkoutOption.UNDO_COMPLETION), workoutOptions(true, true, true))
        assertEquals(listOf(WorkoutOption.EDIT, WorkoutOption.REMOVE_FROM_CALENDAR), workoutOptions(true, true, false))
    }

    @Test fun retainedResultsActionsRequireCompletion() {
        assertEquals(listOf(WorkoutOption.UNDO_COMPLETION, WorkoutOption.DELETE_RESULTS),
            workoutOptions(true, true, true, hasResults = true))
        assertEquals(listOf(WorkoutOption.EDIT, WorkoutOption.REMOVE_FROM_CALENDAR),
            workoutOptions(true, true, false, hasResults = true))
        assertEquals(listOf(WorkoutOption.EDIT), workoutOptions(true, true, false, resultsKnown = false))
        assertEquals(listOf(WorkoutOption.UNDO_COMPLETION),
            workoutOptions(true, true, true, hasResults = true, resultsKnown = false))
    }
    @Test fun editLabelsDistinguishLibraryAndSession() {
        assertEquals("Edit workout", WorkoutOption.EDIT.labelFor(false))
        assertEquals("Edit session", WorkoutOption.EDIT.labelFor(true))
        for (option in WorkoutOption.entries.filter { it != WorkoutOption.EDIT }) {
            assertEquals(option.label, option.labelFor(false))
            assertEquals(option.label, option.labelFor(true))
        }
    }
}
