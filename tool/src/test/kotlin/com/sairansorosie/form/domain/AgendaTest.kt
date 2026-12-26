package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.model.ActivityType
import com.sairansorosie.form.domain.model.WorkoutRevision
import com.sairansorosie.form.domain.session.*
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AgendaTest {
    private val today = LocalDate.of(2026, 12, 9)
    private val revision = WorkoutRevision("r", "w", 1, "Run", ActivityType.RUNNING, 3600, null, 0, 0, emptyList())
    private fun session(id: String, date: LocalDate, order: Long, completedAt: Long? = null) =
        ScheduledSession(id, date, order, revision, RevisionBinding.PINNED, completedAt)

    @Test fun statusUsesLocalDateAndCompletion() {
        assertEquals(SessionStatus.COMPLETED, sessionStatus(today.minusDays(1), 1L, today))
        assertEquals(SessionStatus.MISSED, sessionStatus(today.minusDays(1), null, today))
        assertEquals(SessionStatus.UPCOMING, sessionStatus(today, null, today))
        assertEquals(SessionStatus.UPCOMING, sessionStatus(today.plusDays(1), null, today))
        assertEquals(SessionStatus.UPCOMING, sessionStatus(today.minusDays(1), null, today.minusDays(2)))
    }

    @Test fun independentSameDateSessionsAreNotDeduplicated() {
        val items = listOf(session("b", today, 1), session("a", today, 1), session("c", today, 0), session("d", today.plusDays(1), 0))
        val grouped = groupSessions(items)
        assertEquals(listOf("c", "a", "b"), grouped.getValue(today).map { it.id })
        assertEquals(1, grouped.getValue(today.plusDays(1)).size)
        assertEquals(3600L, grouped.getValue(today).first().measurements.durationSeconds)
        assertFalse(AgendaDay(today, grouped.getValue(today)).isRestDay)
        assertTrue(AgendaDay(today.minusDays(1), grouped[today.minusDays(1)].orEmpty()).isRestDay)
    }

    @Test fun weekDividersAreSundayFirst() {
        assertTrue(AgendaDay(LocalDate.of(2026, 12, 6), emptyList()).startsWeek)
        assertFalse(AgendaDay(LocalDate.of(2026, 12, 7), emptyList()).startsWeek)
    }

    @Test fun lazyDateRangeExpandsAndKeepsStableKeys() {
        val range = AgendaWindow.around(today)
        assertEquals(113, range.size)
        assertEquals(today, range.dateAt(range.indexOf(today)))
        assertEquals(range, range.extendNear(today))
        val previous = range.extendNear(range.first.plusDays(1))
        assertEquals(range.first.minusDays(56), previous.first)
        assertEquals(today, previous.dateAt(previous.indexOf(today)))
        val next = previous.extendNear(previous.last.minusDays(1))
        assertEquals(previous.last.plusDays(56), next.last)
        assertEquals(previous.first, next.first)
    }

    @Test fun datesCrossLeapDaysAndYearBoundaries() {
        val leap = AgendaWindow(LocalDate.of(2024, 2, 28), LocalDate.of(2024, 3, 1))
        assertEquals(3, leap.size)
        assertEquals(LocalDate.of(2024, 2, 29), leap.dateAt(1))
        val year = AgendaWindow(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1))
        assertEquals(2, year.size)
        assertEquals(LocalDate.of(2027, 1, 1), year.dateAt(1))
    }

    @Test fun stickyDateStopsAtEndOfItsOwnGroup() {
        assertEquals(0, stickyDateOffset(20, 0, 200, 50, 1))
        assertEquals(59, stickyDateOffset(-60, 0, 200, 50, 1))
        assertEquals(149, stickyDateOffset(-190, 0, 200, 50, 1))
        assertEquals(0, stickyDateOffset(-20, 0, 40, 50, 1))
    }
}
