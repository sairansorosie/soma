package com.sairansorosie.form.domain.model

import com.sairansorosie.form.domain.measurement.PlannedMeasurementResolver
import com.sairansorosie.form.domain.measurement.PlannedMeasurements
import java.util.Locale

enum class WorkoutSort(val label: String) {
    AZ("A–Z"), ACTIVITY("Activity"), RECENT("Recently added"), MODIFIED("Recently modified")
}

data class LibraryItem(val workout: Workout, val measurements: PlannedMeasurements)

object LibraryQuery {
    fun items(workouts: List<Workout>): List<LibraryItem> =
        workouts.filter { it.archivedAt == null }.map { LibraryItem(it, PlannedMeasurementResolver.resolve(it.revision)) }

    fun apply(items: List<LibraryItem>, sort: WorkoutSort): List<LibraryItem> {
        val recent = compareByDescending<LibraryItem> { it.workout.createdAt }.thenBy { it.workout.id }
        val title = compareBy<LibraryItem> { it.workout.revision.title.lowercase(Locale.ROOT) }
        val ordering = when (sort) {
            WorkoutSort.RECENT -> recent
            WorkoutSort.MODIFIED -> compareByDescending<LibraryItem> { it.workout.updatedAt }.then(recent)
            WorkoutSort.AZ -> title.then(recent)
            WorkoutSort.ACTIVITY -> compareBy<LibraryItem> { it.workout.revision.activity.label.lowercase(Locale.ROOT) }
                .then(title).then(recent)
        }
        return items.sortedWith(ordering)
    }
}
