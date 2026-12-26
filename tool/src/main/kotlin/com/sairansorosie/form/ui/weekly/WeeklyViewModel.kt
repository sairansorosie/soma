package com.sairansorosie.form.ui.weekly

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.data.repository.SettingsRepository
import com.sairansorosie.form.domain.session.*
import com.sairansorosie.form.ui.calendar.CalendarViewModel
import com.sairansorosie.form.ui.workouts.WorkoutsViewModel
import com.sairansorosie.form.ui.settings.WeekStartObserver
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SimpleLightScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class WeeklyUiState(
    val today: LocalDate,
    val window: AgendaWindow = AgendaWindow.around(today),
    val loadedWindow: AgendaWindow? = null,
    val sessions: Map<LocalDate, List<ScheduledSession>> = emptyMap(),
    val error: Boolean = false,
    val reviewFixtures: Boolean = false,
    val fixtureStatus: String = "QA fixtures only",
    val jumpTo: LocalDate? = null,
)

class WeeklyViewModel(
    private val database: FormDatabase,
    private val reviewDatabase: (() -> FormDatabase)?,
    private val clock: Clock = Clock.systemUTC(),
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    weekStart: WeekStart = WeekStart.SUNDAY,
) : LightViewModel<Unit>() {
    internal val settings = SettingsRepository(database)
    var weekStart by mutableStateOf(weekStart)
        private set

    private val weekStartObserver = WeekStartObserver(settings.weekStart) { this.weekStart = it }

    internal fun activeDatabase(): FormDatabase = if (state.reviewFixtures) reviewDb() else database

    private fun localToday() = LocalDate.now(clock.withZone(zone()))

    var state by mutableStateOf(WeeklyUiState(localToday()))
        private set
    var anchor = DateAnchor(state.today)
        private set
    private var reviewDb: FormDatabase? = null
    private var observation: Job? = null
    private var clockJob: Job? = null
    private var visible = false
    private var freshOnReturn = false

    private fun reviewDb(): FormDatabase =
        reviewDb ?: requireNotNull(reviewDatabase).invoke().also { reviewDb = it }

    /** The root owns the DB connections; child screens only borrow them. */
    fun createLibraryViewModel(): WorkoutsViewModel = WorkoutsViewModel(
        database = database,
        reviewDatabase = if (reviewDatabase != null) ({ reviewDb() }) else null,
        initialReviewFixtures = state.reviewFixtures,
        onReviewFixturesChanged = ::changeReviewMode,
    )

    private var calendarPosition: CalendarPosition? = null

    fun createCalendarViewModel(): CalendarViewModel = CalendarViewModel(
        database = database,
        reviewDatabase = if (reviewDatabase != null) ({ reviewDb() }) else null,
        initialReviewFixtures = state.reviewFixtures,
        initialPosition = calendarPosition ?: CalendarPosition(localToday()),
        weekStart = weekStart,
        settings = settings,
        onReviewFixturesChanged = ::changeReviewMode,
        onPositionChanged = { calendarPosition = it },
        clock = clock,
        zone = zone,
    )

    fun enteringLibrary() {
        freshOnReturn = true
    }

    override fun onScreenShow(screen: SimpleLightScreen<Unit>) {
        visible = true
        val today = localToday()
        if (freshOnReturn) {
            freshOnReturn = false
            state = state.copy(today = today, window = AgendaWindow.around(today), jumpTo = null)
            anchor = DateAnchor(today)
        } else if (today != state.today) {
            state = state.copy(today = today)
        }
        load()
        clockJob?.cancel()
        clockJob = viewModelScope.launch {
            while (true) {
                delay(30_000)
                val current = localToday()
                if (current != state.today) {
                    state = state.copy(today = current)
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

    override fun onScreenHide(screen: SimpleLightScreen<Unit>) = stopObserving()
    override fun onAppPause() = stopObserving()

    fun load() {
        if (!visible) return
        weekStartObserver.ensureStarted(viewModelScope)
        observation?.cancel()
        val requested = state.window
        val useReview = state.reviewFixtures
        val today = state.today
        state = state.copy(error = false)
        observation = viewModelScope.launch {
            try {
                val db = if (useReview) {
                    val fixtureDb = reviewDb()
                    val created = seedWeeklyReviewFixtures(fixtureDb, today, clock.millis())
                    state = state.copy(fixtureStatus = if (created) "QA fixtures created" else "QA fixtures restored")
                    fixtureDb
                } else database
                val repository = SessionRepository(db)
                repository.reconcileElapsed(today, clock.millis())
                repository.observe(requested).collect { sessions ->
                    state = state.copy(loadedWindow = requested, sessions = groupSessions(sessions), error = false)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = state.copy(error = true)
            }
        }
    }

    fun viewportChanged(date: LocalDate, offsetPx: Int) {
        if (state.jumpTo != null || date !in state.window) return
        anchor = DateAnchor(date, offsetPx.coerceAtLeast(0))
        val expanded = state.window.extendNear(date)
        if (expanded != state.window) {
            state = state.copy(window = expanded)
            load()
        }
    }

    fun goToday() {
        val today = localToday()
        val window = if (today in state.window) state.window else AgendaWindow.around(today)
        val reload = window != state.window || today != state.today
        state = state.copy(today = today, window = window, jumpTo = today)
        anchor = DateAnchor(today)
        if (reload) load()
    }

    fun jumpFinished(date: LocalDate) {
        if (state.jumpTo == date) {
            anchor = DateAnchor(date)
            state = state.copy(jumpTo = null)
        }
    }

    fun toggleReviewFixtures() = changeReviewMode(!state.reviewFixtures)

    private fun changeReviewMode(enabled: Boolean) {
        if (reviewDatabase == null || enabled == state.reviewFixtures) return
        observation?.cancel()
        val today = localToday()
        state = WeeklyUiState(today, reviewFixtures = enabled, jumpTo = today)
        anchor = DateAnchor(today)
        load()
    }

    override fun onCleared() {
        stopObserving()
        reviewDb?.close()
        database.close()
        super.onCleared()
    }
}
