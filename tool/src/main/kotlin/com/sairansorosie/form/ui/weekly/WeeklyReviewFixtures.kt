package com.sairansorosie.form.ui.weekly

import androidx.room.withTransaction
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.local.SessionEntity
import com.sairansorosie.form.domain.session.RevisionBinding
import com.sairansorosie.form.ui.workouts.seedReviewFixtures
import java.time.LocalDate

/** Explicit debug fixture mode only. Dates are fixed relative to the first seed, not regenerated. */
internal suspend fun seedWeeklyReviewFixtures(database: FormDatabase, today: LocalDate, now: Long): Boolean {
    seedReviewFixtures(database)
    return database.withTransaction {
        val dao = database.sessions()
        if (dao.count() != 0) return@withTransaction false
        val rows = mutableListOf<SessionEntity>()
        fun add(dayOffset: Long, workout: Int, completed: Boolean = false) {
            val order = rows.size.toLong()
            val date = today.plusDays(dayOffset)
            val binding = if (completed || date < today) RevisionBinding.PINNED else RevisionBinding.FOLLOW_LATEST
            rows += SessionEntity(
                "weekly-fixture-$order", "fixture-workout-$workout", "fixture-revision-$workout",
                binding.name, date.toString(), order, if (completed) now else null, now, now,
            )
        }
        add(-65, 7, completed = true)
        add(-31, 2, completed = true)
        add(-7, 12, completed = true) // archived definition retained in history
        add(-2, 5, completed = true)
        add(-1, 4, completed = true)
        add(-1, 2)
        add(0, 3)
        add(0, 1)
        // Tomorrow intentionally empty. A long day exercises sticky dates and duplicate occurrences.
        listOf(6, 7, 8, 9, 10, 11, 7, 2).forEach { add(2, it) }
        add(3, 5)
        add(8, 4)
        add(32, 8)
        add(70, 7)
        dao.insertFixtures(rows)
        true
    }
}
