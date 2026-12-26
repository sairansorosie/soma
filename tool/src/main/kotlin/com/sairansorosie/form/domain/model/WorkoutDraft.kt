package com.sairansorosie.form.domain.model

import com.sairansorosie.form.domain.measurement.PlannedMeasurementResolver
import com.sairansorosie.form.domain.measurement.PlannedMeasurements

val ActivityType.supportsDistance: Boolean
    get() = StepTargetType.DISTANCE in StepTargetType.available(this)

/** Unsaved definition; section IDs remain stable throughout editing/reordering. */
data class WorkoutDraft(
    val title: String = "",
    val activity: ActivityType? = null,
    val durationSeconds: Long? = null,
    val distanceMillimeters: Long? = null,
    val sections: List<Section> = emptyList(),
) {
    val hasDistance get() = distanceMillimeters != null || sections.any { it.distanceMillimeters != null }
    fun needsDistanceConfirmation(next: ActivityType) = !next.supportsDistance && hasDistance
    fun changeActivity(next: ActivityType, removeDistance: Boolean = false): WorkoutDraft {
        require(!needsDistanceConfirmation(next) || removeDistance)
        return if (next.supportsDistance) copy(activity = next) else copy(
            activity = next, distanceMillimeters = null,
            sections = sections.map {
                it.copy(distanceMillimeters = null, distanceUnit = null,
                    targetType = if (it.targetType == StepTargetType.DISTANCE) StepTargetType.NONE else it.targetType)
            },
        )
    }

    fun putSection(section: Section): WorkoutDraft {
        val existing = sections.indexOfFirst { it.id == section.id }
        val next = if (existing < 0) sections + section else sections.mapIndexed { i, old ->
            if (i == existing) section else old
        }
        return copy(sections = next.mapIndexed { i, s -> s.copy(position = i) })
    }

    fun duplicateSection(id: String, newId: String): WorkoutDraft {
        require(sections.none { it.id == newId })
        val index = sections.indexOfFirst { it.id == id }
        if (index < 0) return this
        val next = sections.toMutableList()
        next.add(index + 1, sections[index].copy(id = newId))
        return copy(sections = next.mapIndexed { i, item -> item.copy(position = i) })
    }

    fun removeSection(id: String) = copy(sections = sections.filterNot { it.id == id }
        .mapIndexed { i, s -> s.copy(position = i) })

    fun moveSection(id: String, to: Int): WorkoutDraft {
        val from = sections.indexOfFirst { it.id == id }
        if (from < 0 || to !in sections.indices || from == to) return this
        val next = sections.toMutableList()
        next.add(to, next.removeAt(from))
        return copy(sections = next.mapIndexed { i, s -> s.copy(position = i) })
    }

    fun automatic(): PlannedMeasurements = PlannedMeasurementResolver.resolve(null, null, sections)
    fun effective(): PlannedMeasurements = PlannedMeasurementResolver.resolve(durationSeconds, distanceMillimeters, sections)

    fun errors(): DraftErrors {
        val titleError = if (title.isBlank()) "Title is required" else null
        val activityError = if (activity == null) "Select an activity" else null
        val sectionError = if (sections.any { it.title.isBlank() } ||
            sections.map { it.id }.distinct().size != sections.size) "Check step titles and order" else null
        val measurementError = when {
            activity?.supportsDistance != true && hasDistance -> "Distance is not available for this activity"
            activity != null && sections.any { !it.validTarget(activity) } -> "Check step targets"
            else -> try { effective(); null } catch (_: ArithmeticException) {
                "Measurement totals are too large"
            } catch (_: IllegalArgumentException) { "Check planned measurements" }
        }
        return DraftErrors(titleError, activityError, sectionError, measurementError)
    }

    fun normalized(): WorkoutDraft {
        require(errors().valid) { "Invalid workout" }
        return copy(title = title.trim(), sections = sections.mapIndexed { i, s ->
            s.copy(title = s.title.trim(), position = i)
        })
    }
}

data class DraftErrors(
    val title: String? = null,
    val activity: String? = null,
    val sections: String? = null,
    val measurements: String? = null,
) {
    val valid get() = title == null && activity == null && sections == null && measurements == null
}

/** Open the exact saved prescription, including legacy measurement overrides. */
fun WorkoutRevision.asDraft() = WorkoutDraft(title, activity, plannedDurationSeconds,
    plannedDistanceMillimeters, sections)

/** Independent, unsaved copy of the current prescription; no session or history data. */
fun WorkoutRevision.duplicateDraft(newSectionId: () -> String): WorkoutDraft =
    asDraft().copy(title = "$title copy", sections = sections.mapIndexed { index, section ->
        section.copy(id = newSectionId(), position = index)
    })
