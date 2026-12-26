package com.sairansorosie.form.domain.session

import java.time.LocalDate
import java.time.YearMonth

/** Inclusive calendar-year bounds, including partial boundary months. */
internal class ScheduleDateRange(today: LocalDate) {
    val first = today.minusYears(1)
    val last = today.plusYears(1)
    val years = first.year..last.year

    operator fun contains(date: LocalDate) = date >= first && date <= last

    fun months(year: Int): IntRange {
        require(year in years)
        return (if (year == first.year) first.monthValue else 1)..
            (if (year == last.year) last.monthValue else 12)
    }

    fun days(year: Int, month: Int): IntRange {
        require(month in months(year))
        val ym = YearMonth.of(year, month)
        return (if (year == first.year && month == first.monthValue) first.dayOfMonth else 1)..
            (if (year == last.year && month == last.monthValue) last.dayOfMonth else ym.lengthOfMonth())
    }

    fun select(year: Int, month: Int, day: Int): LocalDate {
        val y = year.coerceIn(years)
        val m = month.coerceIn(months(y))
        return LocalDate.of(y, m, day.coerceIn(days(y, m)))
    }
}
