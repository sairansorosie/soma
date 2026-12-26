package com.sairansorosie.form.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sairansorosie.soma.BuildConfig
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.ui.settings.SettingsScreen
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.ui.details.WorkoutDetailsScreen
import com.sairansorosie.form.ui.workouts.ScheduleWorkoutPickerScreen
import com.sairansorosie.form.domain.session.*
import com.sairansorosie.form.ui.components.*
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val dayLabel = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.ENGLISH)
private val fullDateLabel = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH)
private val weekdayHeight = 18.dp
private val selectedHeaderHeight = 32.dp
private val calendarDividerPadding = 4.dp
private val calendarDividerHeight = 1.dp
private val workoutPreviewAllowance = 84.dp

class CalendarScreen(
    activity: SealedLightActivity,
    private val calendarFactory: () -> CalendarViewModel,
) : LightScreen<PrimaryTab, CalendarViewModel>(activity) {
    override val viewModelClass = CalendarViewModel::class.java
    override fun createViewModel() = calendarFactory()

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            CalendarContent(
                vm = viewModel,
                openTab = { goBack(it) },
                openJump = {
                    navigateTo(
                        screenFactory = { activity -> MonthJumpScreen(activity, viewModel.state.month) },
                        resultCallback = { result ->
                            when (result) {
                                is MonthJumpResult.Month -> viewModel.jump(result.value)
                                MonthJumpResult.CurrentMonth -> {
                                    viewModel.rememberScroll(0, 0)
                                    viewModel.goToday()
                                }
                            }
                        },
                    )
                },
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
                openDeferred = { label, context ->
                    navigateTo(screenFactory = { activity -> SettingsScreen(activity, viewModel.settings, viewModel.state.reviewFixtures) })
                },
            )
        }
    }
}

@Composable
private fun CalendarContent(
    vm: CalendarViewModel,
    openTab: (PrimaryTab) -> Unit,
    openJump: () -> Unit,
    openDeferred: (String, String?) -> Unit,
    openSession: (ScheduledSession) -> Unit,
    openSchedule: (LocalDate) -> Unit,
) {
    val state = vm.state
    val colors = LightThemeTokens.colors
    val monthHeaderHeight = 3f.gridUnitsAsDp()
    // Agenda rows have no library-style outer padding. Reserve a single list inset.
    val agendaTopGap = 0.5f.gridUnitsAsDp()
    // Keep the header and tabs fixed; let the body scroll on short screens or six-week months.
    val listState = key(state.month) { rememberLazyListState(vm.scrollIndex, vm.scrollOffset) }
    val scope = rememberCoroutineScope()
    fun captureScroll() = vm.rememberScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
    fun deferred(label: String, context: String?) {
        captureScroll()
        openDeferred(label, context)
    }
    val selectedSessions = if (state.selectedLoaded) state.sessions[state.selected].orEmpty() else emptyList()
    fun schedule() { captureScroll(); openSchedule(state.selected) }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 1f.gridUnitsAsDp())) {
            // Identical geometry and Today action dimensions to Schedule.
            PrimaryHeader(
                title = "",
                titleVariant = LightTextVariant.Subheading,
                actionIcon = LightIcons.SETTINGS,
                actionLabel = "Settings",
                onAction = { deferred("Settings", null) },
                leadingContent = {
                    if (BuildConfig.DEBUG) {
                        CalendarTextAction(
                            if (state.reviewFixtures) "Exit QA" else "Load QA fixtures",
                            action = vm::toggleReviewFixtures,
                        )
                    }
                },
            ) {
                CalendarTextAction("Today") {
                    vm.goToday()
                    scope.launch { listState.scrollToItem(0) }
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val weekCount = remember(state.month, vm.weekStart) { monthCells(state.month, vm.weekStart).size / 7 }
                // Give the selected date priority; omit the optional count on narrow screens
                // or when the heading needs to include a year.
                val showWorkoutCount = maxWidth >= 320.dp && state.selected.year == state.today.year &&
                    state.selectedLoaded && selectedSessions.isNotEmpty()
                // Reserve one full standard workout plus a visible start of the next, when present.
                // Keep the same grid height across date selections in a month.
                // On unusually small displays, keep a usable lower bound and allow body scrolling.
                val rowHeight = ((maxHeight - monthHeaderHeight - weekdayHeight -
                    selectedHeaderHeight - agendaTopGap - workoutPreviewAllowance - calendarDividerHeight - calendarDividerPadding * 2) / weekCount)
                    .coerceIn(28.dp, 40.dp)
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                    item(key = "month") {
                        MonthGrid(
                            state = state,
                            weekStart = vm.weekStart,
                            onSelect = vm::select,
                            onShift = vm::shiftMonth,
                            onJump = { captureScroll(); openJump() },
                            rowHeight = rowHeight,
                            monthHeaderHeight = monthHeaderHeight,
                        )
                    }
                    item(key = "selected-date") {
                        Spacer(Modifier.height(calendarDividerPadding))
                        Box(Modifier.fillMaxWidth().height(calendarDividerHeight).background(colors.contentSecondary.copy(alpha = 0.25f)))
                        Spacer(Modifier.height(calendarDividerPadding))
                        Row(Modifier.fillMaxWidth().heightIn(min = selectedHeaderHeight), verticalAlignment = Alignment.CenterVertically) {
                            LightText(
                                state.selected.format(if (state.selected.year == state.today.year) dayLabel else fullDateLabel),
                                LightTextVariant.Detail, Modifier.weight(1f), lighten = true,
                            )
                            if (showWorkoutCount) {
                                val count = selectedSessions.size
                                LightText(
                                    if (count == 1) "1 workout" else "$count workouts",
                                    LightTextVariant.Superfine,
                                    Modifier.padding(start = 0.5f.gridUnitsAsDp()),
                                    lighten = true,
                                )
                            }
                            Box(
                                Modifier.width(48.dp).heightIn(min = selectedHeaderHeight)
                                    .lightClickable(role = Role.Button, onClickLabel = "Schedule workout on ${state.selected.format(fullDateLabel)}") { schedule() },
                                contentAlignment = Alignment.Center,
                            ) {
                                LightIcon(LightIcons.ADD, size = 1.4f, contentDescription = "Schedule workout")
                            }
                        }
                        Spacer(Modifier.height(agendaTopGap))
                    }
                    if (!state.selectedLoaded) {
                        item(key = "loading") {
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                LightText(if (state.error) "Unable to read calendar" else "Loading", LightTextVariant.Detail, Modifier.weight(1f), lighten = true)
                                if (state.error) CalendarTextAction("Retry", action = vm::load)
                            }
                        }
                    } else if (selectedSessions.isEmpty()) {
                        item(key = "rest") {
                            Box(
                                Modifier.fillMaxWidth().heightIn(min = 58.dp)
                                    .lightClickable(role = Role.Button, onClickLabel = "Schedule workout") { schedule() },
                                contentAlignment = Alignment.CenterStart,
                            ) { LightText("Rest day", LightTextVariant.Copy, lighten = true) }
                        }
                    } else {
                        itemsIndexed(selectedSessions, key = { _, session -> session.id }) { index, session ->
                            AgendaSessionRow(
                                session,
                                state.today,
                                compact = true,
                                showDivider = index < selectedSessions.lastIndex,
                            ) {
                                captureScroll()
                                openSession(session)
                            }
                        }
                    }
                }
            }
        }
        PrimaryNavigation(PrimaryTab.CALENDAR) { tab -> if (tab != PrimaryTab.CALENDAR) openTab(tab) }
    }
}

@Composable
private fun MonthGrid(
    state: CalendarUiState,
    weekStart: WeekStart,
    onSelect: (LocalDate) -> Unit,
    onShift: (Long) -> Unit,
    onJump: () -> Unit,
    rowHeight: Dp,
    monthHeaderHeight: Dp,
) {
    val cells = remember(state.month, weekStart) { monthCells(state.month, weekStart) }
    val threshold = with(LocalDensity.current) { 48.dp.toPx() }
    val shift by rememberUpdatedState(onShift)
    val colors = LightThemeTokens.colors
    Column(Modifier.fillMaxWidth().pointerInput(threshold) {
        var distance = 0f
        detectHorizontalDragGestures(
            onDragStart = { distance = 0f },
            onDragEnd = {
                if (distance >= threshold) shift(-1)
                else if (distance <= -threshold) shift(1)
                distance = 0f
            },
            onDragCancel = { distance = 0f },
        ) { change, amount -> change.consume(); distance += amount }
    }) {
        Row(Modifier.fillMaxWidth().height(monthHeaderHeight), verticalAlignment = Alignment.CenterVertically) {
            CalendarArrow("Previous month", previous = true, enabled = state.month > firstCalendarMonth,
                iconSize = 1.15f, targetHeight = monthHeaderHeight) { onShift(-1) }
            Row(
                Modifier.weight(1f).fillMaxHeight()
                    .lightClickable(role = Role.Button, onClickLabel = "Jump to month", onClick = onJump),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LightText(monthTitle(state.month, state.today), LightTextVariant.Subheading,
                    Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                LightIcon(LightIcons.DOWN, size = 0.85f, contentDescription = null)
            }
            CalendarArrow("Next month", previous = false, enabled = state.month < lastCalendarMonth,
                iconSize = 1.15f, targetHeight = monthHeaderHeight) { onShift(1) }
        }
        Row(Modifier.fillMaxWidth().height(weekdayHeight), verticalAlignment = Alignment.CenterVertically) {
            weekStart.weekdays.forEach { day ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    LightText(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).uppercase(Locale.ROOT), LightTextVariant.Superfine, lighten = true)
                }
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { date ->
                    Box(Modifier.weight(1f).height(rowHeight), contentAlignment = Alignment.Center) {
                        val inMonth = YearMonth.from(date) == state.month
                        val isToday = inMonth && date == state.today
                        val isSelected = date == state.selected
                        val adjacentColor = colors.contentSecondary.copy(alpha = 0.65f)
                        val hasSession = inMonth && state.loaded && !state.sessions[date].isNullOrEmpty()
                        val cellAction = if (inMonth) Modifier
                            .semantics {
                                selected = isSelected
                                contentDescription = date.format(fullDateLabel) +
                                    (if (isToday) ", today" else "") +
                                    (if (hasSession) ", workouts scheduled" else "")
                            }
                            .lightClickable(role = Role.Button, onClickLabel = "Select date") { onSelect(date) }
                            else Modifier.semantics {
                                selected = isSelected
                                contentDescription = date.format(fullDateLabel) + ", outside displayed month"
                            }
                        Column(
                            Modifier.fillMaxSize().then(cellAction),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            val circle = when {
                                isToday -> Modifier.background(colors.content, CircleShape)
                                isSelected -> Modifier.border(1.dp, if (inMonth) colors.content else adjacentColor, CircleShape)
                                else -> Modifier
                            }
                            // Keep the marker immediately beneath its own date, not halfway to the next row.
                            Box(Modifier.size((rowHeight - 4.dp).coerceAtMost(24.dp)).then(circle), contentAlignment = Alignment.Center) {
                                LightText(
                                    date.dayOfMonth.toString(),
                                    LightTextVariant.Paragraph,
                                    color = when {
                                        isToday -> colors.background
                                        !inMonth -> adjacentColor
                                        else -> colors.content
                                    },
                                )
                            }
                            Spacer(Modifier.height(1.dp))
                            Box(Modifier.height(3.dp), contentAlignment = Alignment.TopCenter) {
                                if (hasSession) {
                                    // Plain numerals leave unused space inside the circle-sized slot.
                                    // Move only the marker, keeping numerals and hit areas aligned.
                                    val markerOffset = if (isToday || isSelected) 0.dp else (-5).dp
                                    Box(
                                        Modifier.offset(y = markerOffset)
                                            .size(3.dp)
                                            .background(colors.content, CircleShape),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CalendarTextAction(label: String, minHeight: Dp = 48.dp, action: () -> Unit) {
    Box(
        Modifier.heightIn(min = minHeight).lightClickable(role = Role.Button, onClick = action).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { LightText(label, LightTextVariant.Fine) }
}

@Composable
internal fun CalendarArrow(
    label: String,
    previous: Boolean,
    enabled: Boolean = true,
    iconSize: Float = 2f,
    targetHeight: Dp = 48.dp,
    action: () -> Unit,
) {
    Box(
        Modifier.width(48.dp).height(targetHeight)
            .then(if (enabled) Modifier.lightClickable(role = Role.Button, onClickLabel = label, onClick = action) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (enabled) LightIcon(if (previous) LightIcons.BACK else LightIcons.ARROW_RIGHT, size = iconSize, contentDescription = label)
    }
}
