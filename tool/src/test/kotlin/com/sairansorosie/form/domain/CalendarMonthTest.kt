package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.session.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CalendarMonthTest {
    @Test fun weekdayOrderAndBoundariesFollowPreference() {
        for (start in WeekStart.entries) {
            assertEquals(start.firstDay, start.weekdays.first())
            assertEquals(7, start.weekdays.toSet().size)
        }
        val saturday = LocalDate.of(2026, 12, 5)
        val sunday = saturday.plusDays(1)
        assertTrue(WeekStart.SUNDAY.endsWeek(saturday))
        assertFalse(WeekStart.SUNDAY.endsWeek(sunday))
        assertFalse(WeekStart.MONDAY.endsWeek(saturday))
        assertTrue(WeekStart.MONDAY.endsWeek(sunday))
    }

    @Test fun gridCoversEveryDayExactlyOnceForBothWeekStarts() {
        for (year in 1900..2100) for (number in 1..12) for (start in WeekStart.entries) {
            val month = YearMonth.of(year, number)
            val cells = monthCells(month, start)
            assertTrue(cells.size in 28..42 && cells.size % 7 == 0)
            assertEquals((1..month.lengthOfMonth()).map(month::atDay), cells.filter { YearMonth.from(it) == month })
            cells.forEachIndexed { index, date ->
                assertEquals(start.weekdays[index % 7], date.dayOfWeek)
                if (index > 0) assertEquals(cells[index - 1].plusDays(1), date)
            }
        }
    }

    @Test fun fourFiveAndSixWeekMonthsAndLeapYears() {
        assertEquals(28, monthCells(YearMonth.of(2026, 2), WeekStart.SUNDAY).size)
        assertEquals(35, monthCells(YearMonth.of(2026, 12), WeekStart.SUNDAY).size)
        assertEquals(42, monthCells(YearMonth.of(2026, 8), WeekStart.SUNDAY).size)
        assertTrue(LocalDate.of(2024, 2, 29) in monthCells(YearMonth.of(2024, 2), WeekStart.MONDAY))
        assertEquals(28, monthCells(YearMonth.of(1900, 2), WeekStart.MONDAY).count { it.monthValue == 2 })
        assertEquals(29, monthCells(YearMonth.of(2000, 2), WeekStart.MONDAY).count { it.monthValue == 2 })
    }

    @Test fun adjacentMonthDatesFillLeadingAndTrailingCells() {
        val month = YearMonth.of(2026, 12)
        val sunday = monthCells(month, WeekStart.SUNDAY)
        assertEquals(listOf(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30)), sunday.take(2))
        assertEquals(LocalDate.of(2027, 1, 2), sunday.last())
        val monday = monthCells(month, WeekStart.MONDAY)
        assertEquals(LocalDate.of(2026, 11, 30), monday.first())
        assertEquals(LocalDate.of(2027, 1, 3), monday.last())
        assertEquals(LocalDate.of(1, 1, 1), monthCells(firstCalendarMonth, WeekStart.MONDAY).first())
        assertEquals(10000, monthCells(lastCalendarMonth, WeekStart.SUNDAY).last().year)
    }

    @Test fun monthNavigationAndSelectionCrossYears() {
        val today = LocalDate.of(2026, 12, 9)
        val december = YearMonth.from(today)
        val january = calendarMonth(december, 1)
        assertEquals(YearMonth.of(2027, 1), january)
        val position = CalendarPosition(today).browse(january)
        assertEquals(january, position.month)
        assertEquals(today, position.selected)
        assertEquals(CalendarPosition(today), position.browse(calendarMonth(january, -1)))
        assertEquals(firstCalendarMonth, calendarMonth(firstCalendarMonth, -1))
        assertEquals(lastCalendarMonth, calendarMonth(lastCalendarMonth, 1))
    }

    @Test fun browsingDoesNotChangeSelectionEvenAcrossYears() {
        val selected = LocalDate.of(2026, 12, 17)
        val original = CalendarPosition(selected)
        val january = original.browse(YearMonth.of(2027, 1))
        assertEquals(selected, january.selected)
        assertEquals(AgendaWindow(selected, selected), january.outsideSelectionWindow)
        assertEquals(january, january.browse(january.month))
        val distant = january.browse(YearMonth.of(2040, 3))
        assertEquals(selected, distant.selected)
        assertEquals(AgendaWindow(selected, selected), distant.outsideSelectionWindow)
        assertEquals(original, distant.browse(original.month))
        assertEquals(null, original.outsideSelectionWindow)
    }

    @Test fun explicitSelectionReplacesPreservedDateAndTodayResetsBoth() {
        val original = CalendarPosition(LocalDate.of(2024, 2, 29))
        val browsed = original.browse(YearMonth.of(2026, 12))
        assertEquals(original.selected, browsed.selected)
        // Adjacent-month display-only cells cannot change selection.
        assertEquals(browsed, browsed.select(LocalDate.of(2026, 11, 30)))
        val next = browsed.select(LocalDate.of(2026, 12, 17))
        assertEquals(CalendarPosition(LocalDate.of(2026, 12, 17)), next)
        assertEquals(null, next.outsideSelectionWindow)
        val today = LocalDate.of(2026, 12, 9)
        val reset = CalendarPosition(today)
        assertEquals(today, reset.selected)
        assertEquals(YearMonth.from(today), reset.month)
    }

    @Test fun monthTitlesOnlyIncludeYearsOutsideTheCurrentLocalYear() {
        val december2026 = LocalDate.of(2026, 12, 9)
        val january2027 = LocalDate.of(2027, 1, 1)
        assertEquals("December", monthTitle(YearMonth.of(2026, 12), december2026))
        assertEquals("January", monthTitle(YearMonth.of(2026, 1), december2026))
        assertEquals("December 2025", monthTitle(YearMonth.of(2025, 12), december2026))
        assertEquals("January 2027", monthTitle(YearMonth.of(2027, 1), december2026))
        assertEquals("January", monthTitle(YearMonth.of(2027, 1), january2027))
        assertEquals("December 2026", monthTitle(YearMonth.of(2026, 12), january2027))
        assertEquals("July", monthTitle(YearMonth.of(2027, 7), january2027))
    }

    @Test fun queryWindowIsExactMonthAndIndependentOfWeekStart() {
        val month = YearMonth.of(2024, 2)
        val window = monthWindow(month)
        assertEquals(29, window.size)
        assertEquals(month.atDay(1), window.first)
        assertEquals(month.atEndOfMonth(), window.last)
        assertFalse(month.atEndOfMonth().plusDays(1) in window)
    }
}
