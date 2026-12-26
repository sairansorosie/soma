package com.sairansorosie.form.ui.details

import kotlin.math.roundToLong
import com.sairansorosie.form.domain.session.elevationMillimeters
import com.sairansorosie.form.domain.session.ElevationUnit
import com.sairansorosie.form.domain.session.ElevationSelection
import com.sairansorosie.form.domain.session.ResultField
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.ui.editor.*
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*

/** -1 denotes explicit Clear, while Back returns no result. */
internal class ResultNumberScreen(activity: SealedLightActivity, private val title: String,
    private val unit: String, initial: Int, private val range: IntRange) : SimpleLightScreen<Int>(activity) {
    private var number by mutableIntStateOf(initial.coerceIn(range))
    private var version by mutableIntStateOf(0)
    private var error by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(colors.background)) {
                EditorHeader(title, { goBack() })
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp()),
                    contentAlignment = Alignment.Center) {
                    key(version) {
                        StepWheel(unit, range.last - range.first + 1, number - range.first,
                            { (it + range.first).toString() },
                            { number = it + range.first; error = null },
                            Modifier.widthIn(max = 144.dp).fillMaxWidth(),
                            { navigateTo(screenFactory = { TextEntryScreen(it, title, number.toString(), true) },
                                resultCallback = { raw ->
                                    val parsed = raw.trim().toIntOrNull()
                                    if (parsed != null && parsed in range) {
                                        number = parsed; version++; error = null
                                    } else error = "Enter a number from ${range.first} to ${range.last}"
                                }) })
                    }
                }
                error?.let { LightText(it, LightTextVariant.Detail, Modifier.padding(1f.gridUnitsAsDp())) }
                Spacer(Modifier.height(1f.gridUnitsAsDp()))
                EditorRule()
                LightBottomBar(items = listOf(
                    LightBarButton.Text("Clear", onClick = { goBack(-1) }),
                    LightBarButton.Text("Done", onClick = { if (error == null) goBack(number) }),
                ))
            }
        }
    }
}

internal class ResultRatingScreen(activity: SealedLightActivity, private val field: ResultField,
    private val labels: List<String>, private val current: Int?) : SimpleLightScreen<Int>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(colors.background)) {
                EditorHeader(field.label, { goBack() })
                LightScrollView {
                    labels.forEachIndexed { index, label ->
                        val rating = index + 1
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .semantics { selected = rating == current }
                            .lightClickable(role = Role.RadioButton, onClickLabel = label) { goBack(rating) }
                            .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                            LightText(label, LightTextVariant.Copy, Modifier.weight(1f), underline = rating == current)
                            RatingGraphic(field, rating, Modifier.width(72.dp).height(22.dp))
                        }
                    }
                    EditorRule()
                    EditorAction("Clear rating") { goBack(0) }
                }
            }
        }
    }
}

/** Whole elevation in feet or meters; explicit clear returns an empty selection. */
internal class ElevationPickerScreen(activity: SealedLightActivity,
    private val initialMillimeters: Long?, initialUnit: ElevationUnit?) : SimpleLightScreen<ElevationSelection>(activity) {
    private val startingUnit = initialUnit ?: ElevationUnit.FEET
    private val initialAmount = ((initialMillimeters ?: 0L) / startingUnit.mmPerUnit).roundToLong().coerceIn(0L, 99999L).toInt()
    private var amount by mutableIntStateOf(initialAmount)
    private var unit by mutableIntStateOf(startingUnit.ordinal)
    private var version by mutableIntStateOf(0)
    private var error by mutableStateOf<String?>(null)

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(colors.background)) {
                EditorHeader("Elevation gain", { goBack() })
                Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                    key(version) {
                        StepWheel("Elevation", 100000, amount, { it.toString() },
                            { amount = it; error = null }, Modifier.weight(1.25f),
                            { navigateTo(screenFactory = { TextEntryScreen(it, "Elevation gain", amount.toString(), true) },
                                resultCallback = { raw ->
                                    val parsed = raw.trim().toIntOrNull()
                                    if (parsed != null && parsed in 0..99999) {
                                        amount = parsed; version++; error = null
                                    } else error = "Enter a number from 0 to 99999"
                                }) }, showLabel = false)
                    }
                    StepWheel("Unit", 2, unit, { if (it == 0) "ft" else "m" },
                        { unit = it }, Modifier.weight(1f), showLabel = false)
                }
                error?.let { LightText(it, LightTextVariant.Detail, Modifier.padding(1f.gridUnitsAsDp())) }
                Spacer(Modifier.height(1f.gridUnitsAsDp()))
                EditorRule()
                LightBottomBar(items = listOf(
                    LightBarButton.Text("Clear", onClick = { goBack(ElevationSelection(null, null)) }),
                    LightBarButton.Text("Done", onClick = {
                        if (error == null) {
                            val selected = ElevationUnit.entries[unit]
                            val mm = if (initialMillimeters != null && amount == initialAmount && selected == startingUnit)
                                initialMillimeters else elevationMillimeters(amount, selected == ElevationUnit.FEET)
                            goBack(ElevationSelection(mm, selected))
                        }
                    }),
                ))
            }
        }
    }
}
