package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.model.*
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

internal class DurationPickerScreen(activity: SealedLightActivity, initial: StepTarget,
    private val activityType: ActivityType, private val pickerTitle: String = "Set duration",
    private val allowClear: Boolean = false) : SimpleLightScreen<StepTarget>(activity) {
    private var target by mutableStateOf(initial)
    private val retainedYards = initial.unit == StepDistanceUnit.YARDS
    private var entryError by mutableStateOf<String?>(null)
    private var wheelVersion by mutableIntStateOf(0)
    private var attempted by mutableStateOf(false)

    private fun direct(label: String, value: Int, range: IntRange, update: (Int) -> Unit) {
        navigateTo(screenFactory = { TextEntryScreen(it, label, value.toString(), true) },
            resultCallback = { raw ->
                val number = raw.trim().toIntOrNull()
                if (number != null && number in range) {
                    update(number)
                    wheelVersion++
                    entryError = null
                } else entryError = "Enter a number from " + range.first + " to " + range.last
            })
    }


    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                EditorHeader(if (target.type == StepTargetType.REPS) target.type.labelFor(activityType) else pickerTitle, { goBack() })
                Column(Modifier.weight(1f).fillMaxWidth()
                    .padding(horizontal = 1f.gridUnitsAsDp())
                    .padding(bottom = 1f.gridUnitsAsDp())) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        key(wheelVersion) { TargetControls() }
                    }
                    entryError?.let { LightText(it, LightTextVariant.Detail) }
                    if (attempted) target.error(activityType)?.let { LightText(it, LightTextVariant.Detail) }
                }
                EditorRule()
                LightBottomBar(items = buildList {
                    if (allowClear) add(LightBarButton.Text("Clear", onClick = { goBack(StepTarget()) }))
                    add(LightBarButton.Text("Done", enabled = target.type != StepTargetType.REPS || target.error(activityType) == null && entryError == null, onClick = {
                        attempted = true
                        if (entryError == null && target.error(activityType) == null) goBack(target)
                    }))
                })
            }
        }
    }

    @Composable
    private fun TargetControls() {
        val pad: (Int) -> String = { it.toString().padStart(2, '0') }
        when (target.type) {
            StepTargetType.NONE -> Unit
            StepTargetType.TIME -> Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                StepWheel("Hours", 100, target.hours, pad, { target = target.copy(hours = it) }, Modifier.weight(1f), showLabel = false)
                LightText(":", LightTextVariant.Subheading, Modifier.padding(horizontal = 0.25f.gridUnitsAsDp()))
                StepWheel("Minutes", 60, target.minutes, pad, { target = target.copy(minutes = it) }, Modifier.weight(1f), showLabel = false)
                LightText(":", LightTextVariant.Subheading, Modifier.padding(horizontal = 0.25f.gridUnitsAsDp()))
                StepWheel("Seconds", 60, target.seconds, pad, { target = target.copy(seconds = it) }, Modifier.weight(1f), showLabel = false)
                }
                Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    listOf("Hours", "Minutes", "Seconds").forEach { label ->
                        LightText(label, LightTextVariant.Detail, Modifier.weight(1f), lighten = true,
                            align = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            StepTargetType.DISTANCE -> {
                val units = StepDistanceUnit.available(activityType, target.unit.takeIf { it == StepDistanceUnit.YARDS && retainedYards })
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    StepWheel("Whole", 10000, target.whole, { it.toString() }, { target = target.copy(whole = it); entryError = null },
                        Modifier.weight(1.25f), { direct("Whole distance", target.whole, 0..9999) { target = target.copy(whole = it) } }, showLabel = false)
                    LightText(".", LightTextVariant.Subheading, Modifier.padding(horizontal = 0.25f.gridUnitsAsDp()))
                    StepWheel("Decimal", 100, target.fraction, pad, { target = target.copy(fraction = it) }, Modifier.weight(1f), showLabel = false)
                    StepWheel("Unit", units.size, units.indexOf(target.unit).coerceAtLeast(0), { units[it].label },
                        { target = target.copy(unit = units[it]) }, Modifier.weight(1f), showLabel = false)
                }
            }
            StepTargetType.REPS -> {
                val roundsLabel = if (activityType == ActivityType.MEDITATION) "Rounds" else "Sets"
                val breathsLabel = if (activityType == ActivityType.MEDITATION) "Breaths" else "Reps"
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                    StepWheel(roundsLabel, 100, target.sets, { it.toString() },
                        { target = target.copy(sets = it); entryError = null },
                        Modifier.weight(1f), { direct(roundsLabel, target.sets, 0..99) { target = target.copy(sets = it) } })
                    StepWheel(breathsLabel, 1000, target.reps, { it.toString() },
                        { target = target.copy(reps = it); entryError = null },
                        Modifier.weight(1f), { direct(breathsLabel, target.reps, 0..999) { target = target.copy(reps = it) } })
                }
            }
            StepTargetType.CALORIES -> SingleWheel("calories", target.calories, 9999) { target = target.copy(calories = it) }
            StepTargetType.HEART_RATE -> {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                    StepWheel("Condition", HeartRateCondition.entries.size,
                        HeartRateCondition.entries.indexOf(target.condition),
                        { HeartRateCondition.entries[it].label },
                        { target = target.copy(condition = HeartRateCondition.entries[it]) },
                        Modifier.weight(1.3f), showLabel = false)
                    StepWheel("BPM", 999, target.bpm - 1, { (it + 1).toString() },
                        { target = target.copy(bpm = it + 1); entryError = null },
                        Modifier.weight(1f), { direct("BPM", target.bpm, 1..999) { target = target.copy(bpm = it) } },
                        showLabel = false)
                    LightText("BPM", LightTextVariant.Detail)
                }
            }
        }
    }

    @Composable
    private fun SingleWheel(label: String, value: Int, max: Int, update: (Int) -> Unit) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            StepWheel(label, max, value - 1, { (it + 1).toString() }, { update(it + 1); entryError = null },
                Modifier.widthIn(max = 144.dp).fillMaxWidth(),
                { direct(label, value, 1..max, update) })
        }
    }
}
