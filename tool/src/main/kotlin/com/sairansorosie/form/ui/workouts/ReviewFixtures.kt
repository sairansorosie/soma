package com.sairansorosie.form.ui.workouts

import androidx.room.withTransaction
import com.sairansorosie.form.data.local.*
import com.sairansorosie.form.domain.model.ActivityType

/**
 * Synthetic QA records; invoked only by explicit debug review action on a separate DB.
 * No writes to the production database.
 */
internal suspend fun seedReviewFixtures(database: FormDatabase) = database.withTransaction {
    val dao = database.workouts()
    if (dao.count() != 0) return@withTransaction false
    suspend fun add(index: Int, title: String, activity: ActivityType, duration: Long? = null,
                    distance: Long? = null, sections: List<Pair<Long?, Long?>> = emptyList(), archived: Boolean = false) {
        val id = "fixture-workout-$index"
        val revision = "fixture-revision-$index"
        val time = 1_700_000_000_000L + index * 1000L
        dao.insertWorkout(WorkoutEntity(id, revision, time, time, if (archived) time else null))
        dao.insertRevision(WorkoutRevisionEntity(revision, id, 1, title, activity.code, duration, distance, time, time))
        if (sections.isNotEmpty()) dao.insertSections(sections.mapIndexed { position, pair ->
            SectionEntity("$revision-section-$position", revision, position, "Section ${position + 1}", pair.first, pair.second, "")
        })
    }
    add(1, "Evening meditation", ActivityType.MEDITATION)
    add(2, "Morning mobility", ActivityType.YOGA, 900)
    add(3, "Full body Pilates", ActivityType.PILATES, 1800)
    add(4, "Zone 2 endurance run", ActivityType.RUNNING, 3600, sections = listOf(300L to null, 1800L to 4_828_032L, 600L to null))
    add(5, "Neighborhood walk", ActivityType.WALKING, sections = listOf(600L to 1_609_344L, 300L to null))
    add(6, "Hill trail with a deliberately long workout title to check wrapping", ActivityType.HIKING, 7200, 8_046_720)
    add(7, "Easy cycling", ActivityType.CYCLING, 2700, 16_093_440)
    add(8, "Pool intervals", ActivityType.SWIMMING, 1800, 914_400)
    add(9, "Strength circuit", ActivityType.STRENGTH, 1200)
    add(10, "Skating drills", ActivityType.SKATING, sections = listOf(0L to 0L))
    add(11, "Tiny distance check", ActivityType.RUNNING, 1, 1)
    add(12, "Archived fixture (must not appear)", ActivityType.WALKING, 60, archived = true)
    true
}
