package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.model.*
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.launch

internal sealed interface SectionResult {
    data class Saved(val section: Section) : SectionResult
    data class Removed(val id: String) : SectionResult
}

internal class SectionEditorScreen(activity: SealedLightActivity, private val initial: Section,
    private val isNew: Boolean, private val activityType: ActivityType) : SimpleLightScreen<SectionResult>(activity) {
    private val originalTarget = StepTarget.from(initial, activityType)
    private var target by mutableStateOf(originalTarget)
    private var titleValue by mutableStateOf(initial.title)
    private var notesValue by mutableStateOf(initial.instructions)
    private var attempted by mutableStateOf(false)
    private var remove by mutableStateOf(false)
    private val scroll = ScrollState(0)

    override fun goBack(result: SectionResult?) {
        when {
            result != null -> super.goBack(result)
            remove -> remove = false
            else -> save()
        }
    }

    private fun title() = navigateTo(screenFactory = { TextEntryScreen(it, "Step title", titleValue, true) },
        resultCallback = { titleValue = it })
    private fun notes() = navigateTo(screenFactory = { TextEntryScreen(it, "Notes", notesValue, false) },
        resultCallback = { notesValue = it })

    private fun save() {
        attempted = true
        if (titleValue.isBlank() || (target != originalTarget && target.error(activityType) != null)) return
        val section = initial.copy(title = titleValue.trim(), instructions = notesValue)
        goBack(SectionResult.Saved(if (target == originalTarget) section else target.applyTo(section, activityType)))
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val scope = rememberCoroutineScope()
            if (remove) EditorConfirmation("Remove step?", "Remove this step from the workout?",
                "Cancel", "Remove step", { remove = false }, { goBack(SectionResult.Removed(initial.id)) })
            else EditorFrame(if (isNew) "Add step" else "Edit step", {
                goBack()
                if (titleValue.isBlank()) scope.launch { scroll.animateScrollTo(0) }
            }, scroll, bodyGap = 0f,
                trailing = LightBarButton.Text("Remove", onClick = { remove = true })) {
                EditorField("Title", titleValue, "Step title",
                    error = if (attempted && titleValue.isBlank()) "Title is required" else null, onClick = ::title)
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                val available = target.type in StepTargetType.available(activityType)
                val canEditDuration = available && target.type != StepTargetType.NONE
                val summary = if (target == originalTarget)
                    com.sairansorosie.form.domain.measurement.MeasurementFormatter.stepLabel(initial, activityType, MeasurementSystem.IMPERIAL)
                else if (target.error(activityType) == null)
                    com.sairansorosie.form.domain.measurement.MeasurementFormatter.stepLabel(
                        target.applyTo(initial, activityType), activityType, MeasurementSystem.IMPERIAL)
                    else ""
                val selectType: () -> Unit = {
                    navigateTo(screenFactory = { DurationTypeScreen(it, activityType, target.type) },
                        resultCallback = { type ->
                            if (type != target.type) target = StepTarget(type = type,
                                minutes = if (type == StepTargetType.TIME) 5 else 0,
                                whole = if (type == StepTargetType.DISTANCE) 1 else 0,
                                unit = if (activityType == ActivityType.SWIMMING) StepDistanceUnit.METERS else StepDistanceUnit.MILES)
                        })
                }
                val selectDuration: () -> Unit = {
                    navigateTo(screenFactory = { DurationPickerScreen(it, target, activityType) },
                        resultCallback = { target = it })
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // Long values keep their full text and never squeeze the adjacent control.
                    val stacked = maxWidth < 280.dp || summary.length > 15
                    if (stacked) {
                        Column(verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                            DurationField("Duration type", target.type.labelFor(activityType), true, action = selectType)
                            DurationField("Set duration", summary.ifEmpty { "Not set" },
                                canEditDuration, action = selectDuration)
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                            DurationField("Duration type", target.type.labelFor(activityType), true, Modifier.weight(1f), selectType)
                            DurationField("Set duration", summary.ifEmpty { "Not set" },
                                canEditDuration, Modifier.weight(1f), selectDuration)
                        }
                    }
                }
                if (!available) LightText("Saved target retained. Choose an available duration type to change it.", LightTextVariant.Detail)
                if (attempted && target != originalTarget) target.error(activityType)?.let { LightText(it, LightTextVariant.Detail) }
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                EditorField("Notes", notesValue, "Add notes", onClick = ::notes)
            }
        }
    }

}

@Composable
private fun DurationField(label: String, value: String, enabled: Boolean,
                          modifier: Modifier = Modifier, action: () -> Unit) {
    Column(modifier.fillMaxWidth().heightIn(min = 48.dp)
        .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = action),
        verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
        LightText(label, LightTextVariant.Detail, lighten = true)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
            LightText(value, LightTextVariant.Copy, Modifier.weight(1f), lighten = !enabled)
            // Reserve equal space even when the target is disabled.
            Box(Modifier.width(1f.gridUnitsAsDp()), contentAlignment = Alignment.Center) {
                if (enabled) LightIcon(LightIcons.DOWN, size = 0.85f)
            }
        }
        Spacer(Modifier.height(0.25f.gridUnitsAsDp()))
        EditorRule()
    }
}
