package com.sairansorosie.form.domain.session

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Shared presentation preference. Dates and recurrence membership never change. */
enum class WeekStart(val firstDay: DayOfWeek) {
    SUNDAY(DayOfWeek.SUNDAY),
    MONDAY(DayOfWeek.MONDAY);

    val weekdays: List<DayOfWeek> get() = List(7) { firstDay.plus(it.toLong()) }
    fun endsWeek(date: LocalDate): Boolean = date.dayOfWeek.plus(1) == firstDay
}

/** Date-only SQLite storage uses the four-digit ISO year range. */
val firstCalendarMonth: YearMonth = YearMonth.of(1, 1)
val lastCalendarMonth: YearMonth = YearMonth.of(9999, 12)

fun calendarMonth(month: YearMonth, offset: Long): YearMonth =
    month.plusMonths(offset).coerceIn(firstCalendarMonth, lastCalendarMonth)

/** Full calendar weeks, including adjacent-month dates for muted display. */
fun monthCells(month: YearMonth, weekStart: WeekStart): List<LocalDate> {
    val first = month.atDay(1)
    val leading = (first.dayOfWeek.value - weekStart.firstDay.value + 7) % 7
    val length = month.lengthOfMonth()
    val count = ((leading + length + 6) / 7) * 7
    return List(count) { index -> first.plusDays((index - leading).toLong()) }
}

fun monthWindow(month: YearMonth): AgendaWindow = AgendaWindow(month.atDay(1), month.atEndOfMonth())

/** Browsing and selecting are independent, including across tab switches. */
data class CalendarPosition(
    val selected: LocalDate,
    val month: YearMonth = YearMonth.from(selected),
) {
    fun browse(target: YearMonth): CalendarPosition =
        copy(month = target.coerceIn(firstCalendarMonth, lastCalendarMonth))

    fun select(date: LocalDate): CalendarPosition =
        if (YearMonth.from(date) == month) copy(selected = date) else this

    /** Query only the selected day when it is outside the visible month's range. */
    val outsideSelectionWindow: AgendaWindow?
        get() = if (YearMonth.from(selected) == month) null else AgendaWindow(selected, selected)
}

private val currentYearMonthTitle = DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH)
private val otherYearMonthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

/** Omit the year only when the displayed month is in the current local calendar year. */
fun monthTitle(month: YearMonth, today: LocalDate): String =
    month.format(if (month.year == today.year) currentYearMonthTitle else otherYearMonthTitle)
