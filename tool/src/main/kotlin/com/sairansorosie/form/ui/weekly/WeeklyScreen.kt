package com.sairansorosie.form.ui.weekly

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sairansorosie.soma.BuildConfig
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.ui.settings.SettingsScreen
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.ui.details.WorkoutDetailsScreen
import com.sairansorosie.form.ui.workouts.ScheduleWorkoutPickerScreen
import com.sairansorosie.form.data.local.openFormDatabase
import com.sairansorosie.form.domain.session.*
import com.sairansorosie.form.ui.calendar.CalendarScreen
import com.sairansorosie.form.ui.components.AgendaSessionRow
import com.sairansorosie.form.ui.components.DeferredDestination
import com.sairansorosie.form.ui.components.PrimaryHeader
import com.sairansorosie.form.ui.components.PrimaryNavigation
import com.sairansorosie.form.ui.components.PrimaryTab
import com.sairansorosie.form.ui.workouts.WorkoutsScreen
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@InitialScreen
class WeeklyScreen(activity: SealedLightActivity) : LightScreen<Unit, WeeklyViewModel>(activity) {
    override val viewModelClass = WeeklyViewModel::class.java

    override fun createViewModel() = WeeklyViewModel(
        database = lightContext.openFormDatabase("form.db"),
        reviewDatabase = if (BuildConfig.DEBUG) {
            { lightContext.openFormDatabase("form-m1-review.db") }
        } else null,
    )

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            WeeklyContent(
                vm = viewModel,
                openTab = ::openTab,
                openSchedule = { date ->
                    val repository = WorkoutRepository(viewModel.activeDatabase())
                    navigateTo(screenFactory = { activity ->
                        ScheduleWorkoutPickerScreen(activity, repository, date)
                    })
                },
                openSession = { session ->
                    val db = viewModel.activeDatabase()
                    navigateTo(screenFactory = { activity ->
                        WorkoutDetailsScreen(activity, WorkoutRepository(db), session.revision.workoutId,
                            SessionRepository(db), session.id)
                    })
                },
                openDeferred = { destination, context ->
                    navigateTo(screenFactory = { activity -> SettingsScreen(activity, viewModel.settings, viewModel.state.reviewFixtures) })
                },
            )
        }
    }

    /** Switch siblings through the root, rather than stacking a new screen on every tab tap. */
    private fun openTab(tab: PrimaryTab) {
        if (tab == PrimaryTab.WEEKLY) return
        viewModel.enteringLibrary()
        when (tab) {
            PrimaryTab.WORKOUTS -> navigateTo(
                screenFactory = { activity -> WorkoutsScreen(activity, viewModel::createLibraryViewModel) },
                resultCallback = ::openTab,
            )
            PrimaryTab.CALENDAR -> navigateTo(
                screenFactory = { activity -> CalendarScreen(activity, viewModel::createCalendarViewModel) },
                resultCallback = ::openTab,
            )
            PrimaryTab.WEEKLY -> Unit
        }
    }
}

private val dateColumnWidth = 36.dp
private val dateCircleSize = 28.dp
private val dateVerticalPadding = 4.dp

private val fullDateFormatter = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH)

private fun visibleAnchor(listState: LazyListState): DateAnchor? {
    val info = listState.layoutInfo
    val first = info.visibleItemsInfo.firstOrNull() ?: return null
    val key = first.key as? Long ?: return null
    return DateAnchor(LocalDate.ofEpochDay(key), (info.viewportStartOffset - first.offset).coerceAtLeast(0))
}

@Composable
private fun WeeklyContent(
    vm: WeeklyViewModel,
    openTab: (PrimaryTab) -> Unit,
    openDeferred: (String, String?) -> Unit,
    openSession: (ScheduledSession) -> Unit,
    openSchedule: (LocalDate) -> Unit,
) {
    val state = vm.state
    val colors = LightThemeTokens.colors
    val initialAnchor = vm.anchor
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = state.window.indexOf(
            initialAnchor.date.takeIf { it in state.window } ?: state.today.takeIf { it in state.window } ?: state.window.first
        ),
        initialFirstVisibleItemScrollOffset = initialAnchor.offsetPx,
    )
    val visibleDate by remember(listState) {
        derivedStateOf { visibleAnchor(listState)?.date }
    }

    LaunchedEffect(listState, vm) {
        snapshotFlow { visibleAnchor(listState) }.filterNotNull().collect { anchor ->
            vm.viewportChanged(anchor.date, anchor.offsetPx)
        }
    }
    LaunchedEffect(state.jumpTo) {
        val target = state.jumpTo ?: return@LaunchedEffect
        listState.scrollToItem(vm.state.window.indexOf(target))
        vm.jumpFinished(target)
    }

    fun captureAnchor() {
        visibleAnchor(listState)?.let { vm.viewportChanged(it.date, it.offsetPx) }
    }
    fun deferred(label: String, context: String? = null) {
        captureAnchor()
        openDeferred(label, context)
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp())) {
            PrimaryHeader(
                title = monthTitle(YearMonth.from(state.jumpTo ?: visibleDate ?: initialAnchor.date), state.today),
                titleVariant = LightTextVariant.Subheading,
                actionIcon = LightIcons.SETTINGS,
                actionLabel = "Settings",
                onAction = { deferred("Settings") },
            ) {
                AgendaAction("Today", vm::goToday)
            }
            if (state.error) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    LightText("Unable to read agenda", LightTextVariant.Detail, Modifier.weight(1f), lighten = true)
                    AgendaAction("Retry", vm::load)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(count = state.window.size, key = { state.window.dateAt(it).toEpochDay() }) { index ->
                    val date = state.window.dateAt(index)
                    val loaded = state.loadedWindow?.contains(date) == true
                    AgendaDateRow(
                        day = AgendaDay(date, state.sessions[date].orEmpty()),
                        today = state.today,
                        loaded = loaded,
                        error = state.error,
                        hasNextDay = index < state.window.size - 1,
                        weekStart = vm.weekStart,
                        listState = listState,
                        onRest = { captureAnchor(); openSchedule(date) },
                        onSession = { session ->
                            captureAnchor()
                            openSession(session)
                        },
                    )
                }
            }
        }
        PrimaryNavigation(PrimaryTab.WEEKLY) { tab ->
            when (tab) {
                PrimaryTab.WEEKLY -> vm.goToday()
                PrimaryTab.CALENDAR, PrimaryTab.WORKOUTS -> { captureAnchor(); openTab(tab) }
            }
        }
    }
}

@Composable
private fun AgendaAction(label: String, action: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).lightClickable(role = Role.Button, onClick = action)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        LightText(label, LightTextVariant.Fine)
    }
}

@Composable
private fun AgendaDateRow(
    day: AgendaDay,
    today: LocalDate,
    loaded: Boolean,
    error: Boolean,
    hasNextDay: Boolean,
    weekStart: WeekStart,
    listState: LazyListState,
    onRest: () -> Unit,
    onSession: (ScheduledSession) -> Unit,
) {
    val colors = LightThemeTokens.colors
    val past = day.date < today
    val rest = loaded && day.isRestDay
    val dateOnly = !loaded || rest
    // Compact workout rows already include symmetric vertical padding.
    val dayGap = 0.5f.gridUnitsAsDp()
    // Keep the separator and inter-day space outside the sticky label bounds.
    val suffixPx = with(LocalDensity.current) { if (hasNextDay) dayGap.roundToPx() else 0 }
    var dateHeight by remember(day.date) { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth()) {
        // A rest day is one full-width action instead of two adjacent click targets.
        val restClick = if (rest) Modifier.lightClickable(
            role = Role.Button, onClickLabel = "Schedule workout on ${day.date.format(fullDateFormatter)}", onClick = onRest,
        ) else Modifier
        Row(
            Modifier.fillMaxWidth().then(restClick),
            horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
            verticalAlignment = if (dateOnly) Alignment.Bottom else Alignment.Top,
        ) {
            Column(
                Modifier.width(dateColumnWidth)
                    .offset {
                        val info = listState.layoutInfo
                        val item = info.visibleItemsInfo.firstOrNull { it.key == day.date.toEpochDay() }
                        val shift = if (item == null || dateHeight == 0) 0 else stickyDateOffset(
                            item.offset, info.viewportStartOffset, item.size - suffixPx, dateHeight, 0,
                        )
                        IntOffset(0, shift)
                    }
                    .onSizeChanged { dateHeight = it.height }
                    .heightIn(min = 48.dp)
                    .padding(vertical = dateVerticalPadding)
                    .semantics { contentDescription = day.date.format(fullDateFormatter) + if (day.date == today) ", today" else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LightText(
                    day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ROOT),
                    LightTextVariant.Superfine, lighten = past,
                )
                Box(
                    Modifier.size(dateCircleSize).background(
                        if (day.date == today) colors.content else colors.background, CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    LightText(
                        day.date.dayOfMonth.toString(), LightTextVariant.Paragraph,
                        color = if (day.date == today) colors.background else if (past) colors.contentSecondary else colors.content,
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                when {
                    dateOnly -> Box(
                        Modifier.fillMaxWidth()
                            .padding(bottom = dateVerticalPadding)
                            .heightIn(min = dateCircleSize),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        // Match the numeral's vertical slot; the date column sets the day's height.
                        LightText(
                            if (rest) "Rest day" else if (error) "Unavailable" else "Loading",
                            if (rest) LightTextVariant.Paragraph else LightTextVariant.Detail,
                            lighten = true,
                        )
                    }
                    else -> day.sessions.forEachIndexed { index, session ->
                        key(session.id) {
                            AgendaSessionRow(session, today, compact = true, showDivider = index < day.sessions.lastIndex) { onSession(session) }
                        }
                    }
                }
            }
        }
        if (hasNextDay) {
            Box(Modifier.fillMaxWidth().height(dayGap), contentAlignment = Alignment.Center) {
                if (weekStart.endsWeek(day.date)) {
                    Box(
                        Modifier.fillMaxWidth()
                            .height(1.dp)
                            .background(colors.contentSecondary.copy(alpha = 0.25f)),
                    )
                }
            }
        }
    }
}
