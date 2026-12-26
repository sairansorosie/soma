package com.sairansorosie.form.ui.workouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntRect
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.session.ScheduleDateRange
import com.sairansorosie.form.ui.components.WorkoutRow
import com.sairansorosie.form.ui.editor.EditorAction
import com.sairansorosie.form.ui.editor.EditorHeader
import com.sairansorosie.form.ui.editor.EditorRule
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

internal class ScheduleWorkoutPickerScreen(activity: SealedLightActivity,
    private val repository: WorkoutRepository, private val date: LocalDate) :
    LightScreen<Unit, ScheduleWorkoutPickerViewModel>(activity) {
    override val viewModelClass = ScheduleWorkoutPickerViewModel::class.java
    override fun createViewModel() = ScheduleWorkoutPickerViewModel(repository, date)

    override fun goBack(result: Unit?) {
        if (result != null || !viewModel.saving) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            val rows = remember(vm.items, vm.sort) { LibraryQuery.apply(vm.items, vm.sort) }
            val listState = rememberLazyListState()
            var sortAnchor by remember { mutableStateOf(IntRect.Zero) }
            LaunchedEffect(vm.saved) { if (vm.saved) goBack(Unit) }
            LaunchedEffect(vm.sort) { listState.scrollToItem(0) }
            Column(Modifier.fillMaxSize().background(colors.background)) {
                EditorHeader("Select workout", { goBack() })
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp())) {
                    LightText(date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)),
                        LightTextVariant.Detail, lighten = true)
                    if (!vm.inRange) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            LightText("Choose a date within one year of today.", LightTextVariant.Paragraph)
                        }
                    } else if (vm.selected != null) {
                        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            LightText(requireNotNull(vm.selected).workout.revision.title, LightTextVariant.Copy)
                            if (vm.saving) LightText("Adding to calendar", LightTextVariant.Detail, lighten = true)
                            vm.saveError?.let {
                                LightText(it, LightTextVariant.Paragraph)
                                EditorAction("Retry", !vm.saving) { vm.retry() }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxWidth()) {
                            Box {
                                SelectorLabel(vm.sort.label, { vm.sortOpen = true }) { sortAnchor = it }
                                if (vm.sortOpen) SortMenu(vm.sort, { vm.sort = it; vm.sortOpen = false },
                                    { vm.sortOpen = false }, sortAnchor)
                            }
                        }
                        EditorRule()
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            when {
                                vm.loading -> LightText("Loading workouts", LightTextVariant.Detail, lighten = true)
                                vm.loadError -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LightText("Unable to read workouts", LightTextVariant.Paragraph)
                                    EditorAction("Retry", onClick = vm::load)
                                }
                                vm.items.isEmpty() -> LightText("No workouts yet. Create one in Workouts first.", LightTextVariant.Paragraph)
                                else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                                    itemsIndexed(rows, key = { _, item -> item.workout.id }) { index, item ->
                                        WorkoutRow(item, actionLabel = "Schedule workout") { vm.select(item) }
                                        if (index < rows.lastIndex) EditorRule()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal class ScheduleWorkoutPickerViewModel(private val repository: WorkoutRepository,
    private val date: LocalDate) : LightViewModel<Unit>() {
    val inRange = date in ScheduleDateRange(LocalDate.now())
    var items by mutableStateOf<List<LibraryItem>>(emptyList())
        private set
    var sort by mutableStateOf(WorkoutSort.RECENT)
    var sortOpen by mutableStateOf(false)
    var loading by mutableStateOf(true)
        private set
    var loadError by mutableStateOf(false)
        private set
    var selected by mutableStateOf<LibraryItem?>(null)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set
    private var observation: Job? = null
    private val sessionId = UUID.randomUUID().toString()

    init { if (inRange) load() }

    fun load() {
        observation?.cancel()
        loading = true
        loadError = false
        observation = viewModelScope.launch {
            try {
                repository.observeLibrary().collect { workouts ->
                    items = LibraryQuery.items(workouts)
                    loading = false
                    loadError = false
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                loading = false
                loadError = true
            }
        }
    }

    fun select(item: LibraryItem) {
        if (!inRange || selected != null || saving || saved) return
        selected = item
        retry()
    }

    fun retry() {
        val item = selected ?: return
        if (saving || saved) return
        saving = true
        saveError = null
        viewModelScope.launch {
            try {
                repository.schedule(sessionId, item.workout.id, date, LocalDate.now(), System.currentTimeMillis())
                saved = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                saveError = "Unable to schedule workout. Retry or return to check the calendar."
            } finally {
                saving = false
            }
        }
    }

    override fun onBackPressed(): Boolean = when {
        saving -> true
        sortOpen -> { sortOpen = false; true }
        else -> false
    }
}
