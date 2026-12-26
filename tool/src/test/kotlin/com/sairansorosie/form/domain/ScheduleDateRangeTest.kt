package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.session.ScheduleDateRange
import java.time.LocalDate
import kotlin.test.*

class ScheduleDateRangeTest {
    @Test fun inclusiveCalendarYearBoundaries() {
        val range = ScheduleDateRange(LocalDate.of(2026, 12, 12))
        assertEquals(LocalDate.of(2025, 12, 12), range.first)
        assertEquals(LocalDate.of(2027, 12, 12), range.last)
        assertTrue(range.first in range)
        assertTrue(range.last in range)
        assertFalse(range.first.minusDays(1) in range)
        assertFalse(range.last.plusDays(1) in range)
        assertEquals(12..12, range.months(2025))
        assertEquals(12..31, range.days(2025, 12))
        assertEquals(1..12, range.days(2027, 12))
    }

    @Test fun invalidDaysAndLeapYearsClamp() {
        val range = ScheduleDateRange(LocalDate.of(2024, 2, 29))
        assertEquals(LocalDate.of(2023, 2, 28), range.first)
        assertEquals(LocalDate.of(2025, 2, 28), range.last)
        assertEquals(LocalDate.of(2024, 2, 29), range.select(2024, 2, 31))
        assertEquals(LocalDate.of(2025, 2, 28), range.select(2025, 2, 29))
        assertEquals(LocalDate.of(2024, 4, 30), range.select(2024, 4, 31))
        assertEquals(range.first, range.select(2023, 1, 1))
    }
}
