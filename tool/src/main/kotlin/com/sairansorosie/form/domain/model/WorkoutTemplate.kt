package com.sairansorosie.form.domain.model

import java.util.Locale

/** Editable starter values; no persistence until the enclosing workout is saved. */
object WorkoutTemplate {
    fun title(activity: ActivityType, existing: Collection<String>): String {
        val base = "${activity.label} Workout"
        val used = existing.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        var candidate = base
        var counter = 2
        while (candidate.lowercase(Locale.ROOT) in used) candidate = "$base ${counter++}"
        return candidate
    }

    fun create(activity: ActivityType, existing: Collection<String>, id: () -> String): WorkoutDraft {
        val main = when (activity) {
            ActivityType.HIKING -> 60
            ActivityType.CYCLING, ActivityType.SKATING, ActivityType.STRENGTH -> 30
            ActivityType.HIIT -> 15
            ActivityType.MEDITATION -> 10
            else -> 20
        }
        val starterSteps = if (activity == ActivityType.MEDITATION) listOf(activity.label to main)
            else listOf("Warm up" to 5, activity.label to main, "Cool down" to 5)
        val sections = starterSteps.mapIndexed { index, (label, minutes) ->
                if (activity == ActivityType.STRENGTH && index == 1)
                    Section(id(), index, "Workout 1", null, null, "", targetType = StepTargetType.REPS, reps = 12, sets = 3)
                else Section(id(), index, label, minutes * 60L, null, "", targetType = StepTargetType.TIME)
            }
        return WorkoutDraft(title(activity, existing), activity, sections = sections)
    }

    fun nextStepTitle(sections: List<Section>): String {
        val used = sections.map { it.title.trim().lowercase(Locale.ROOT) }.toSet()
        var number = sections.size + 1
        while ("step $number" in used) number++
        return "Step $number"
    }
}
