package com.sairansorosie.form.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.session.*
import com.sairansorosie.form.ui.editor.*
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class WorkoutLogViewModel(private val repository: SessionRepository,
    private val session: ScheduledSession) : LightViewModel<Unit>() {
    var draft by mutableStateOf(WorkoutResults())
    var loading by mutableStateOf(true)
        private set
    var loadFailed by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init { load() }

    fun load() {
        loading = true
        loadFailed = false
        error = null
        viewModelScope.launch {
            try {
                draft = repository.results(session.id) ?: WorkoutResults()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loadFailed = true
                error = "Unable to read results"
            } finally { loading = false }
        }
    }

    fun save() {
        if (loading || loadFailed || saving || saved) return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                repository.saveResults(session.id, draft)
                saved = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Unable to save results. Try again."
            } finally { saving = false }
        }
    }
}

internal enum class LogEntry(val title: String, val cancelLabel: String) {
    COMPLETION("Log workout", "Skip"), ADD("Add results", "Cancel"), EDIT("Edit results", "Cancel")
}

internal class WorkoutLogScreen(activity: SealedLightActivity, private val repository: SessionRepository,
    private val session: ScheduledSession, private val entry: LogEntry) : LightScreen<Unit, WorkoutLogViewModel>(activity) {
    override val viewModelClass = WorkoutLogViewModel::class.java
    override fun createViewModel() = WorkoutLogViewModel(repository, session)
    private val activityType = session.revision.activity

    override fun goBack(result: Unit?) {
        if (!viewModel.saving) super.goBack(result)
    }

    private fun editTarget(field: ResultField) {
        val draft = viewModel.draft
        val time = field == ResultField.DURATION
        val unit = draft.distanceUnit ?: if (activityType == ActivityType.SWIMMING) StepDistanceUnit.YARDS else StepDistanceUnit.MILES
        val initial = StepTarget.from(Section("", 0, "", if (time) draft.durationSeconds else null,
            if (time) null else draft.distanceMillimeters, "",
            targetType = if (time) StepTargetType.TIME else StepTargetType.DISTANCE,
            distanceUnit = if (time) null else unit), activityType)
        navigateTo(screenFactory = { DurationPickerScreen(it, initial, activityType, field.label, allowClear = true) },
            resultCallback = { target ->
                val current = viewModel.draft
                if (target.type == StepTargetType.NONE) {
                    viewModel.draft = if (time) current.copy(durationSeconds = null) else current.copy(distanceMillimeters = null, distanceUnit = null)
                } else if (time) {
                    viewModel.draft = current.copy(durationSeconds = target.hours * 3600L + target.minutes * 60L + target.seconds)
                } else if (target != initial || current.distanceMillimeters == null) {
                    viewModel.draft = current.copy(distanceMillimeters = target.unit.millimeters(target.whole, target.fraction), distanceUnit = target.unit)
                } else if (current.distanceUnit == null) {
                    viewModel.draft = current.copy(distanceUnit = target.unit)
                }
            })
    }

    private fun editNumber(field: ResultField, unit: String, value: Int, range: IntRange) {
        navigateTo(screenFactory = { ResultNumberScreen(it, field.label, unit, value, range) }, resultCallback = { result ->
            val number = result.takeIf { it >= 0 }
            val draft = viewModel.draft
            viewModel.draft = when (field) {
                ResultField.HEART_RATE -> draft.copy(averageHeartRateBpm = number)
                ResultField.CALORIES -> draft.copy(caloriesKcal = number)
                else -> draft
            }
        })
    }

    private fun edit(field: ResultField) {
        val draft = viewModel.draft
        when (field) {
            ResultField.DURATION, ResultField.DISTANCE -> editTarget(field)
            ResultField.ELEVATION -> navigateTo(screenFactory = { ElevationPickerScreen(it, draft.elevationGainMillimeters, draft.elevationUnit) },
                resultCallback = { selection -> viewModel.draft = viewModel.draft.copy(
                    elevationGainMillimeters = selection.millimeters, elevationUnit = selection.unit) })
            ResultField.HEART_RATE -> editNumber(field, "BPM", draft.averageHeartRateBpm ?: 150, 1..999)
            ResultField.CALORIES -> editNumber(field, "kcal", draft.caloriesKcal ?: 200, 0..9999)
            ResultField.EFFORT, ResultField.SATISFACTION -> {
                val effort = field == ResultField.EFFORT
                navigateTo(screenFactory = { ResultRatingScreen(it, field,
                    if (effort) effortLabels else satisfactionLabels, if (effort) draft.effort else draft.satisfaction) },
                    resultCallback = { rating ->
                        val value = rating.takeIf { it > 0 }
                        viewModel.draft = if (effort) viewModel.draft.copy(effort = value) else viewModel.draft.copy(satisfaction = value)
                    })
            }
            ResultField.NOTES -> navigateTo(screenFactory = { TextEntryScreen(it, "Notes", draft.notes.orEmpty(), false) },
                resultCallback = { viewModel.draft = viewModel.draft.copy(notes = it.takeIf { text -> text.isNotBlank() }) })
        }
    }


    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.saved, vm.saving) { if (vm.saved && !vm.saving) goBack(Unit) }
            Column(Modifier.fillMaxSize().background(colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.Text(entry.cancelLabel, enabled = !vm.saving, onClick = { goBack() }),
                    center = LightTopBarCenter.Text(entry.title),
                    rightButton = LightBarButton.Text(if (vm.saving) "Saving" else "Save",
                        enabled = !vm.loading && !vm.loadFailed && !vm.saving && !vm.saved, onClick = vm::save),
                )
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 1f.gridUnitsAsDp(), vertical = 1f.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.spacedBy(0.75f.gridUnitsAsDp())) {
                    Column(verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
                        LightText(session.revision.title, LightTextVariant.Heading)
                        LightText(session.date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)),
                            LightTextVariant.Detail, lighten = true)
                    }
                    vm.error?.let { LightText(it, LightTextVariant.Detail) }
                    when {
                        vm.loading -> LightText("Loading results", LightTextVariant.Detail)
                        vm.loadFailed -> EditorAction("Retry", onClick = vm::load)
                        else -> {
                            val available = ResultField.available(activityType)
                            val measurements = available.filter { it.ordinal <= ResultField.CALORIES.ordinal }
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val stacked = maxWidth < 280.dp
                                Column(verticalArrangement = Arrangement.spacedBy(0.75f.gridUnitsAsDp())) {
                                    if (stacked) {
                                        measurements.forEach { Field(it, vm.draft, Modifier.fillMaxWidth(), !vm.saving) }
                                    } else {
                                        measurements.chunked(2).forEach { pair ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                                                pair.forEach { Field(it, vm.draft, Modifier.weight(1f), !vm.saving) }
                                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val stacked = maxWidth < 280.dp
                                if (stacked) {
                                    Column(verticalArrangement = Arrangement.spacedBy(0.75f.gridUnitsAsDp())) {
                                        Field(ResultField.EFFORT, vm.draft, Modifier.fillMaxWidth(), !vm.saving)
                                        Field(ResultField.SATISFACTION, vm.draft, Modifier.fillMaxWidth(), !vm.saving)
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                                        Field(ResultField.EFFORT, vm.draft, Modifier.weight(1f), !vm.saving)
                                        Field(ResultField.SATISFACTION, vm.draft, Modifier.weight(1f), !vm.saving)
                                    }
                                }
                            }
                            Field(ResultField.NOTES, vm.draft, Modifier.fillMaxWidth(), !vm.saving)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Field(field: ResultField, draft: WorkoutResults, modifier: Modifier, enabled: Boolean) {
        val value = WorkoutResultFormatter.value(field, draft, activityType, MeasurementSystem.IMPERIAL)
        Column(modifier.fillMaxWidth()
            .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = field.label) { edit(field) },
            verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
            Column(Modifier.fillMaxWidth().heightIn(min = 48.dp),
                verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp(), Alignment.CenterVertically)) {
                LightText(if (field == ResultField.HEART_RATE) "Avg. HR" else field.label,
                    LightTextVariant.Detail, lighten = true)
                if (field == ResultField.EFFORT || field == ResultField.SATISFACTION) {
                    RatingGraphic(field, if (field == ResultField.EFFORT) draft.effort else draft.satisfaction,
                        Modifier.widthIn(max = 100.dp).fillMaxWidth().height(24.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                    LightText(value ?: if (field == ResultField.NOTES) "Add notes" else "Not set",
                        if (field == ResultField.EFFORT || field == ResultField.SATISFACTION || field == ResultField.NOTES)
                            LightTextVariant.Paragraph else LightTextVariant.Copy,
                        Modifier.weight(1f), lighten = value == null)
                    if (field == ResultField.NOTES) {
                        Box(Modifier.graphicsLayer { rotationZ = 180f }) { LightIcon(LightIcons.BACK, size = 0.85f) }
                    } else {
                        LightIcon(LightIcons.DOWN, size = 0.85f)
                    }
                }
            }
            EditorRule()
        }
    }
}
