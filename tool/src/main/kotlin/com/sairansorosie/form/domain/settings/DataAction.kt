package com.sairansorosie.form.domain.settings

internal enum class DataAction(val label: String, val word: String, val warning: String) {
    LOGS("Delete workout logs", "DELETE", "All recorded results and notes will be deleted. Workouts, scheduled sessions and completion status will be kept."),
    WORKOUTS("Delete all workouts", "DELETE", "All workouts, scheduled sessions, completion history and recorded results will be deleted. Preferences will be kept."),
    RESET("Reset Soma", "RESET", "All workouts, scheduled sessions, recorded results and preferences will be deleted.");

    fun matches(input: String): Boolean = input.trim().equals(word, ignoreCase = true)
}
