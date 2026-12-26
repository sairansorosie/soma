package com.sairansorosie.form.ui.calendar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.data.repository.SettingsRepository
import com.sairansorosie.form.domain.session.*
import com.sairansorosie.form.ui.components.PrimaryTab
import com.sairansorosie.form.ui.weekly.seedWeeklyReviewFixtures
import com.sairansorosie.form.ui.settings.WeekStartObserver
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class CalendarUiState(
    val today: LocalDate,
    val position: CalendarPosition,
    val reviewFixtures: Boolean,
    val loadedMonth: YearMonth? = null,
    val loadedOutsideDate: LocalDate? = null,
    val sessions: Map<LocalDate, List<ScheduledSession>> = emptyMap(),
    val error: Boolean = false,
    val fixtureStatus: String = "QA fixtures only",
) {
    val month: YearMonth get() = position.month
    val selected: LocalDate get() = position.selected
    val loaded: Boolean get() = loadedMonth == month && !error
    val selectedLoaded: Boolean
        get() = !error && (loadedMonth == YearMonth.from(selected) || loadedOutsideDate == selected)
}

class CalendarViewModel(
    private val database: FormDatabase,
    private val reviewDatabase: (() -> FormDatabase)?,
    initialReviewFixtures: Boolean,
    initialPosition: CalendarPosition,
    weekStart: WeekStart,
    private val onReviewFixturesChanged: (Boolean) -> Unit,
    private val onPositionChanged: (CalendarPosition) -> Unit,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    internal val settings: SettingsRepository = SettingsRepository(database),
) : LightViewModel<PrimaryTab>() {
    var weekStart by mutableStateOf(weekStart)
        private set
    private val weekStartObserver = WeekStartObserver(settings.weekStart) { this.weekStart = it }

    internal fun activeDatabase(): FormDatabase = if (state.reviewFixtures) requireNotNull(reviewDatabase).invoke() else database

    private fun localToday() = LocalDate.now(clock.withZone(zone()))
    var state by mutableStateOf(CalendarUiState(localToday(), initialPosition, initialReviewFixtures))
        private set

    var scrollIndex = 0
        private set
    var scrollOffset = 0
        private set

    fun rememberScroll(index: Int, offset: Int) {
        scrollIndex = index.coerceAtLeast(0)
        scrollOffset = offset.coerceAtLeast(0)
    }

    private var observation: Job? = null
    private var clockJob: Job? = null
    private var visible = false

    override fun onScreenShow(screen: SimpleLightScreen<PrimaryTab>) {
        visible = true
        state = state.copy(today = localToday())
        load()
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            while (true) {
                delay(30_000)
                val today = localToday()
                if (today != state.today) {
                    state = state.copy(today = today)
                    load()
                }
            }
        }
    }

    private fun stopObserving() {
        visible = false
        observation?.cancel()
        clockJob?.cancel()
    }

    override fun onScreenHide(screen: SimpleLightScreen<PrimaryTab>) = stopObserving()
    override fun onAppPause() = stopObserving()

    fun load() {
        if (!visible) return
        weekStartObserver.ensureStarted(viewModelScope)
        observation?.cancel()
        val position = state.position
        val month = position.month
        val outside = position.outsideSelectionWindow
        val review = state.reviewFixtures
        val today = state.today
        state = state.copy(error = false)
        observation = viewModelScope.launch {
            try {
                val db = if (review) {
                    val fixture = requireNotNull(reviewDatabase).invoke()
                    val created = seedWeeklyReviewFixtures(fixture, today, clock.millis())
                    state = state.copy(fixtureStatus = if (created) "QA fixtures created" else "QA fixtures restored")
                    fixture
                } else database
                val repository = SessionRepository(db)
                repository.reconcileElapsed(today, clock.millis())
                val monthFlow = repository.observe(monthWindow(month))
                val sessionsFlow = if (outside == null) monthFlow else
                    combine(monthFlow, repository.observe(outside)) { visibleSessions, selectedSessions ->
                        visibleSessions + selectedSessions
                    }
                sessionsFlow.collect { sessions ->
                    state = state.copy(
                        loadedMonth = month,
                        loadedOutsideDate = outside?.first,
                        sessions = groupSessions(sessions),
                        error = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = state.copy(error = true, loadedMonth = null, loadedOutsideDate = null, sessions = emptyMap())
            }
        }
    }

    private fun changePosition(next: CalendarPosition, today: LocalDate = state.today) {
        val previous = state.position
        if (next == previous && today == state.today) return
        val monthChanged = next.month != previous.month
        val outsideChanged = next.outsideSelectionWindow != previous.outsideSelectionWindow
        val todayChanged = today != state.today
        if (monthChanged) rememberScroll(0, 0)
        // Retain known coverage for the unchanged selected date during a month reload.
        // Never treat an unqueried date as a rest day.
        val retainedSelection = next.selected.takeIf { it == state.selected && state.selectedLoaded }
        state = state.copy(
            today = today,
            position = next,
            loadedOutsideDate = retainedSelection,
        )
        if (next != previous) onPositionChanged(next)
        if (monthChanged || outsideChanged || todayChanged) load()
    }

    fun select(date: LocalDate) = changePosition(state.position.select(date))

    fun jump(month: YearMonth) = changePosition(state.position.browse(month))

    fun shiftMonth(offset: Long) = jump(calendarMonth(state.month, offset))

    fun goToday() {
        val today = localToday()
        changePosition(CalendarPosition(today), today)
    }

    fun toggleReviewFixtures() {
        if (reviewDatabase == null) return
        observation?.cancel()
        state = state.copy(
            reviewFixtures = !state.reviewFixtures,
            loadedMonth = null,
            loadedOutsideDate = null,
            sessions = emptyMap(),
            error = false,
            fixtureStatus = "QA fixtures only",
        )
        onReviewFixturesChanged(state.reviewFixtures)
        load()
    }

    override fun onCleared() {
        stopObserving()
        // The Schedule root owns and closes both database connections.
        super.onCleared()
    }
}
