package com.sairansorosie.form.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

internal enum class WorkoutOption(val label: String) { EDIT("Edit workout"), DUPLICATE("Duplicate"), DELETE("Delete"), ADD_TO_CALENDAR("Add to calendar"), REMOVE_FROM_CALENDAR("Remove from calendar"), UNDO_COMPLETION("Undo completion"), DELETE_RESULTS("Delete results") }

internal class WorkoutOptionsScreen(activity: SealedLightActivity, private val title: String, private val options: List<WorkoutOption>, private val scheduled: Boolean) :
    SimpleLightScreen<WorkoutOption>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }, contentDescription = "Back"),
                    center = LightTopBarCenter.Text(if (scheduled) "Session options" else "Workout options"),
                )
                LightText(title, LightTextVariant.Detail, Modifier.fillMaxWidth()
                    .padding(start = 1f.gridUnitsAsDp(), end = 1f.gridUnitsAsDp(),
                        top = 1f.gridUnitsAsDp(), bottom = 0.5f.gridUnitsAsDp()),
                    align = TextAlign.Center, lighten = true)
                LightScrollView {
                    options.forEach { option ->
                        val label = option.labelFor(scheduled)
                        LightText(label, LightTextVariant.Copy,
                            Modifier.fillMaxWidth().lightClickable(onClickLabel = label) { goBack(option) }
                                .heightIn(min = 48.dp).padding(start = 1f.gridUnitsAsDp(),
                                    top = 0.75f.gridUnitsAsDp(), bottom = 0.75f.gridUnitsAsDp()))
                    }
                }
            }
        }
    }
}

/** Context limits destructive actions and keeps archived prescriptions readable. */
internal fun workoutOptions(scheduled: Boolean, active: Boolean, completed: Boolean, hasResults: Boolean = false, resultsKnown: Boolean = true): List<WorkoutOption> = buildList {
    if ((!scheduled && active) || (scheduled && !completed)) add(WorkoutOption.EDIT)
    if (!scheduled) {
        add(WorkoutOption.DUPLICATE)
        if (active) {
            add(WorkoutOption.DELETE)
            add(WorkoutOption.ADD_TO_CALENDAR)
        }
    }
    if (scheduled) {
        if (completed) add(WorkoutOption.UNDO_COMPLETION)
        if (completed && resultsKnown && hasResults) add(WorkoutOption.DELETE_RESULTS)
        if (!completed && resultsKnown) add(WorkoutOption.REMOVE_FROM_CALENDAR)
    }
}

internal fun WorkoutOption.labelFor(scheduled: Boolean): String =
    if (this == WorkoutOption.EDIT && scheduled) "Edit session" else label
