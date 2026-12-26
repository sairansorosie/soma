package com.sairansorosie.form.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.domain.session.ScheduleDateRange
import com.sairansorosie.form.ui.editor.EditorHeader
import com.sairansorosie.form.ui.editor.EditorRule
import com.sairansorosie.form.ui.editor.StepWheel
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal class ScheduleWorkoutScreen(activity: SealedLightActivity,
    private val repository: WorkoutRepository, private val workoutId: String) :
    LightScreen<LocalDate, ScheduleWorkoutViewModel>(activity) {
    override val viewModelClass = ScheduleWorkoutViewModel::class.java
    override fun createViewModel() = ScheduleWorkoutViewModel(repository, workoutId)

    override fun goBack(result: LocalDate?) {
        if (result != null || !viewModel.saving) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.saved) { if (vm.saved) goBack(vm.date) }
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                EditorHeader("Select date", { goBack() })
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp())
                    .padding(bottom = 1f.gridUnitsAsDp()),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!vm.locked) {
                        val date = vm.date
                        val months = vm.range.months(date.year)
                        val days = vm.range.days(date.year, date.monthValue)
                        val years = vm.range.years
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                        // Each wheel centers its lines in its actual measured viewport.
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                            key(months.first, months.last) {
                                StepWheel("Month", months.count(), date.monthValue - months.first,
                                    { Month.of(it + months.first).getDisplayName(TextStyle.FULL, Locale.ENGLISH) },
                                    { vm.select(vm.date.year, it + months.first, vm.date.dayOfMonth) },
                                    Modifier.weight(1.8f))
                            }
                            key(days.first, days.last) {
                                StepWheel("Day", days.count(), date.dayOfMonth - days.first,
                                    { (it + days.first).toString() },
                                    { vm.select(vm.date.year, vm.date.monthValue, it + days.first) },
                                    Modifier.weight(0.65f))
                            }
                            StepWheel("Year", years.count(), date.year - years.first,
                                { (it + years.first).toString() },
                                { vm.select(it + years.first, vm.date.monthValue, vm.date.dayOfMonth) },
                                Modifier.weight(1f))
                        }
                        }
                    } else {
                        LightText(vm.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)),
                            LightTextVariant.Subheading, align = TextAlign.Center)
                    }
                    vm.error?.let {
                        Spacer(Modifier.height(1f.gridUnitsAsDp()))
                        LightText(it, LightTextVariant.Detail, align = TextAlign.Center)
                    }
                }
                EditorRule()
                LightBottomBar(items = listOf(
                    LightBarButton.Text("Cancel", enabled = !vm.saving && !vm.saved, onClick = { goBack() }),
                    LightBarButton.Text(if (vm.saving) "Adding" else "Done",
                        enabled = !vm.saving && !vm.saved, onClick = vm::save),
                ))
            }
        }
    }
}

internal class ScheduleWorkoutViewModel(private val repository: WorkoutRepository,
    private val workoutId: String) : LightViewModel<LocalDate>() {
    private val today = LocalDate.now()
    val range = ScheduleDateRange(today)
    private val sessionId = UUID.randomUUID().toString()
    var date by mutableStateOf(today)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var locked by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun select(year: Int, month: Int, day: Int) {
        if (!locked) date = range.select(year, month, day)
    }

    fun save() {
        if (saving || saved) return
        locked = true
        saving = true
        error = null
        viewModelScope.launch {
            try {
                repository.schedule(sessionId, workoutId, date, LocalDate.now(), System.currentTimeMillis())
                saved = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Unable to add workout. Retry or check the calendar before adding again."
            } finally {
                saving = false
            }
        }
    }
}
