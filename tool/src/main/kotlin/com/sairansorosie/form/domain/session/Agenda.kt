package com.sairansorosie.form.domain.session

import com.sairansorosie.form.domain.measurement.PlannedMeasurementResolver
import com.sairansorosie.form.domain.model.WorkoutRevision
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class RevisionBinding { FOLLOW_LATEST, PINNED }
enum class SessionStatus { COMPLETED, MISSED, UPCOMING }

data class ScheduledSession(
    val id: String,
    val date: LocalDate,
    val stableOrder: Long,
    val revision: WorkoutRevision,
    val binding: RevisionBinding,
    val completedAt: Long?,
) {
    val measurements = PlannedMeasurementResolver.resolve(revision)
    fun status(today: LocalDate): SessionStatus = sessionStatus(date, completedAt, today)
}

/** Completion is available only for incomplete occurrences on or before today. */
fun canCompleteSession(date: LocalDate, completedAt: Long?, today: LocalDate): Boolean =
    completedAt == null && date <= today

fun sessionStatus(date: LocalDate, completedAt: Long?, today: LocalDate): SessionStatus = when {
    completedAt != null -> SessionStatus.COMPLETED
    date < today -> SessionStatus.MISSED
    else -> SessionStatus.UPCOMING
}

data class AgendaDay(val date: LocalDate, val sessions: List<ScheduledSession>) {
    val isRestDay: Boolean get() = sessions.isEmpty()
    val startsWeek: Boolean get() = date.dayOfWeek == WeekStart.SUNDAY.firstDay
}

fun groupSessions(sessions: List<ScheduledSession>): Map<LocalDate, List<ScheduledSession>> =
    sessions.groupBy { it.date }.mapValues { (_, items) ->
        items.sortedWith(compareBy<ScheduledSession> { it.stableOrder }.thenBy { it.id })
    }

/** A lazy date-index range; no list of dates or rest records is materialized. */
data class AgendaWindow(val first: LocalDate, val last: LocalDate) {
    init { require(!last.isBefore(first)) }
    val size: Int get() = Math.toIntExact(ChronoUnit.DAYS.between(first, last) + 1)
    operator fun contains(date: LocalDate): Boolean = date >= first && date <= last
    fun dateAt(index: Int): LocalDate {
        require(index in 0 until size)
        return first.plusDays(index.toLong())
    }
    fun indexOf(date: LocalDate): Int {
        require(date in this)
        return Math.toIntExact(ChronoUnit.DAYS.between(first, date))
    }
    fun extendNear(date: LocalDate): AgendaWindow {
        if (date !in this) return around(date)
        return when {
            ChronoUnit.DAYS.between(first, date) <= EDGE_DAYS -> copy(first = first.minusDays(PAGE_DAYS))
            ChronoUnit.DAYS.between(date, last) <= EDGE_DAYS -> copy(last = last.plusDays(PAGE_DAYS))
            else -> this
        }
    }
    companion object {
        private const val PAGE_DAYS = 56L
        private const val EDGE_DAYS = 14L
        fun around(date: LocalDate) = AgendaWindow(date.minusDays(PAGE_DAYS), date.plusDays(PAGE_DAYS))
    }
}

data class DateAnchor(val date: LocalDate, val offsetPx: Int = 0)

/** Pin the label within its own day, then let the next day push it out. */
fun stickyDateOffset(itemOffset: Int, viewportStart: Int, itemHeight: Int, labelHeight: Int, prefixHeight: Int): Int =
    (viewportStart - itemOffset - prefixHeight)
        .coerceIn(0, (itemHeight - labelHeight - prefixHeight).coerceAtLeast(0))
