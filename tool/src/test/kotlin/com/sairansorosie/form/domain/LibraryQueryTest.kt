package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.measurement.*
import kotlin.test.*

class LibraryQueryTest {
    private fun workout(id: String, title: String = id, activity: ActivityType = ActivityType.RUNNING,
                        created: Long = 1, duration: Long? = null, distance: Long? = null,
                        sections: List<Section> = emptyList(), archived: Boolean = false): Workout =
        Workout(id, created, created, if (archived) created else null,
            WorkoutRevision("r-$id", id, 1, title, activity, duration, distance, created, created, sections))

    private fun section(duration: Long?, distance: Long?) = Section("s", 0, "Section", duration, distance, "")

    @Test fun independentOverridesAndFallback() {
        val w = workout("a", duration = 3600, sections = listOf(section(300, null), section(1800, 4_828_032), section(600, null)))
        assertEquals(PlannedMeasurements(3600, 4_828_032), PlannedMeasurementResolver.resolve(w.revision))
        assertEquals(PlannedMeasurements(2700, 4_828_032), PlannedMeasurementResolver.resolve(w.revision.copy(plannedDurationSeconds = null)))
        assertEquals(PlannedMeasurements(3600, 1000), PlannedMeasurementResolver.resolve(w.revision.copy(plannedDistanceMillimeters = 1000)))
    }

    @Test fun invalidAndZeroMeasurements() {
        assertEquals(PlannedMeasurements(null, null), PlannedMeasurementResolver.resolve(workout("a").revision))
        assertEquals(PlannedMeasurements(null, null), PlannedMeasurementResolver.resolve(workout("a", sections = listOf(section(0, 0))).revision))
        assertFailsWith<IllegalArgumentException> { PlannedMeasurementResolver.resolve(workout("a", duration = 0).revision) }
        assertFailsWith<IllegalArgumentException> { PlannedMeasurementResolver.resolve(workout("a", distance = -1).revision) }
        assertFailsWith<IllegalArgumentException> { PlannedMeasurementResolver.resolve(workout("a", sections = listOf(section(-1, null))).revision) }
        assertFailsWith<ArithmeticException> { PlannedMeasurementResolver.resolve(workout("a", sections = listOf(section(Long.MAX_VALUE, null), section(1, null))).revision) }
    }

    @Test fun libraryExcludesArchivedAndIncludesEveryActiveActivity() {
        val items = LibraryQuery.items(listOf(
            workout("a", "Morning run"), workout("b", "Morning walk", ActivityType.WALKING),
            workout("c", "Evening run"), workout("d", "Morning run", archived = true),
        ))
        assertEquals(listOf("c", "a", "b"), LibraryQuery.apply(items, WorkoutSort.AZ).map { it.workout.id })
        assertEquals(3, LibraryQuery.apply(items, WorkoutSort.RECENT).size)
    }

    @Test fun sortMenuUsesAlphabeticalOptionOrder() {
        assertEquals(listOf(WorkoutSort.AZ, WorkoutSort.ACTIVITY, WorkoutSort.RECENT, WorkoutSort.MODIFIED), WorkoutSort.entries.toList())
    }

    @Test fun sortsStableRegardlessOfMeasurements() {
        val items = LibraryQuery.items(listOf(
            workout("a", "Zulu", created = 5, duration = 1800, sections = listOf(section(100, null))),
            workout("b", "alpha", created = 4, sections = listOf(section(600, null))),
            workout("c", "Alpha", created = 3, duration = 600),
            workout("d", "Missing", created = 6),
        ))
        fun order(sort: WorkoutSort) = LibraryQuery.apply(items, sort).map { it.workout.id }
        assertEquals(listOf("d", "a", "b", "c"), order(WorkoutSort.RECENT))
        assertEquals(listOf("b", "c", "d", "a"), order(WorkoutSort.AZ))
        assertEquals(listOf("d", "a", "b", "c"), order(WorkoutSort.MODIFIED))
    }

    @Test fun recentlyModifiedUsesUpdateTimeThenCreationTimeAndId() {
        val items = LibraryQuery.items(listOf(
            workout("older-edited", created = 1).copy(updatedAt = 9),
            workout("newer-edited-b", created = 3).copy(updatedAt = 9),
            workout("newer-edited-a", created = 3).copy(updatedAt = 9),
            workout("newest-unedited", created = 5),
            workout("archived", created = 4, archived = true).copy(updatedAt = 10),
        ))
        fun order(sort: WorkoutSort) = LibraryQuery.apply(items, sort).map { it.workout.id }
        assertEquals(listOf("newer-edited-a", "newer-edited-b", "older-edited", "newest-unedited"), order(WorkoutSort.MODIFIED))
        assertEquals(listOf("newest-unedited", "newer-edited-a", "newer-edited-b", "older-edited"), order(WorkoutSort.RECENT))
        assertEquals(emptyList(), LibraryQuery.apply(emptyList(), WorkoutSort.MODIFIED))
    }

    @Test fun activitySortGroupsAlphabeticallyThenSortsTitles() {
        val items = LibraryQuery.items(listOf(
            workout("run-z", "Zulu", ActivityType.RUNNING),
            workout("yoga-a", "Alpha", ActivityType.YOGA),
            workout("cycle-z", "Zulu", ActivityType.CYCLING),
            workout("run-b", "beta", ActivityType.RUNNING),
            workout("run-a", "Alpha", ActivityType.RUNNING, created = 2),
            workout("run-a-old", "alpha", ActivityType.RUNNING, created = 1),
            workout("run-a-tie", "ALPHA", ActivityType.RUNNING, created = 2),
            workout("cycle-a", "alpha", ActivityType.CYCLING),
            workout("archived", "Aardvark", ActivityType.CYCLING, archived = true),
        ))
        val expected = listOf("cycle-a", "cycle-z", "run-a", "run-a-tie", "run-a-old", "run-b", "run-z", "yoga-a")
        assertEquals(expected, LibraryQuery.apply(items, WorkoutSort.ACTIVITY).map { it.workout.id })
        assertEquals(emptyList(), LibraryQuery.apply(emptyList(), WorkoutSort.ACTIVITY))
    }

    @Test fun formatPositiveValuesAndUnits() {
        assertEquals("1 hr 1 min 1 sec", MeasurementFormatter.duration(3661))
        assertEquals("2 hrs 35 mins 5 secs", MeasurementFormatter.duration(9305))
        assertEquals("1 min", MeasurementFormatter.duration(60))
        assertEquals("2 mins", MeasurementFormatter.duration(120))
        assertNull(MeasurementFormatter.duration(0))
        assertEquals("3 mi", MeasurementFormatter.distance(4_828_032, ActivityType.RUNNING, MeasurementSystem.IMPERIAL))
        assertEquals("1 km", MeasurementFormatter.distance(1_000_000, ActivityType.RUNNING, MeasurementSystem.METRIC))
        assertEquals("1000 yds", MeasurementFormatter.distance(914_400, ActivityType.SWIMMING, MeasurementSystem.IMPERIAL))
        assertEquals("<0.01 mi", MeasurementFormatter.distance(1, ActivityType.RUNNING, MeasurementSystem.IMPERIAL))
        assertEquals("", MeasurementFormatter.label(PlannedMeasurements(null, null), ActivityType.YOGA, MeasurementSystem.IMPERIAL))
    }
}
