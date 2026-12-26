package com.sairansorosie.form.data.repository

import androidx.room.withTransaction
import com.sairansorosie.form.data.local.*
import com.sairansorosie.form.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import com.sairansorosie.form.domain.session.ScheduleDateRange
import com.sairansorosie.form.domain.session.RevisionBinding

class UpcomingWorkoutConfirmationRequired : IllegalStateException()

class WorkoutRepository(private val database: FormDatabase) {
    fun observeLibrary(): Flow<List<Workout>> = dao.observeLibrary().map { rows ->
        rows.groupBy { it.workoutId }.values.map { group ->
            val row = group.first()
            Workout(row.workoutId, row.workoutCreatedAt, row.workoutUpdatedAt, row.archivedAt, group.toRevision())
        }
    }

    private val dao = database.workouts()

    suspend fun find(id: String): Workout? = dao.findWorkout(id).toWorkout()

    /** One logical creation ID per draft. A repeated identical request is idempotent. */
    suspend fun create(id: String, draft: WorkoutDraft, now: Long): String {
        val normalized = draft.normalized()
        val activity = requireNotNull(normalized.activity)
        val revisionId = "$id-revision-1"
        return database.withTransaction {
            val existing = find(id)
            if (existing != null) {
                val r = existing.revision
                check(r.id == revisionId && r.number == 1 && r.title == normalized.title &&
                    r.activity == activity && r.plannedDurationSeconds == normalized.durationSeconds &&
                    r.plannedDistanceMillimeters == normalized.distanceMillimeters &&
                    r.sections == normalized.sections) { "Creation already saved with different values" }
                return@withTransaction id
            }
            dao.insertWorkout(WorkoutEntity(id, revisionId, now, now, null))
            dao.insertRevision(WorkoutRevisionEntity(revisionId, id, 1, normalized.title,
                activity.code, normalized.durationSeconds, normalized.distanceMillimeters, now, now))
            if (normalized.sections.isNotEmpty()) {
                dao.insertSections(normalized.sections.map { s ->
                    SectionEntity(s.id, revisionId, s.position, s.title, s.durationSeconds, s.distanceMillimeters, s.instructions,
                        s.targetType?.name, s.distanceUnit?.name, s.reps, s.calories, s.heartRateBpm, s.heartRateCondition?.name, s.sets)
                })
            }
            id
        }
    }

    /** Immutable revision and eligible session rebinding are committed together. */
    suspend fun edit(id: String, expectedRevisionId: String, revisionId: String,
                     draft: WorkoutDraft, now: Long, today: LocalDate, confirmUpcoming: Boolean = false): String {
        val normalized = draft.normalized()
        return database.withTransaction {
            val current = find(id) ?: error("Workout no longer available")
            val previous = current.revision
            val sections = normalized.sections.mapIndexed { index, section ->
                section.copy(id = "$revisionId-section-$index")
            }
            if (previous.id == revisionId) {
                check(previous.asDraft() == normalized.copy(sections = sections)) {
                    "Edit already saved with different values"
                }
                return@withTransaction id
            }
            check(previous.id == expectedRevisionId) { "Workout changed; reopen before editing" }
            if (previous.asDraft() == normalized) return@withTransaction id
            val timestamp = maxOf(now, current.updatedAt, previous.effectiveAt)
            val activity = requireNotNull(normalized.activity)
            val sessions = database.sessions()
            if (!confirmUpcoming && sessions.countUpcoming(id, today.toString()) > 0) {
                throw UpcomingWorkoutConfirmationRequired()
            }
            sessions.pinElapsed(today.toString(), timestamp)
            dao.insertRevision(WorkoutRevisionEntity(revisionId, id, Math.addExact(checkNotNull(dao.lastRevisionNumber(id)), 1),
                normalized.title, activity.code, normalized.durationSeconds,
                normalized.distanceMillimeters, timestamp, timestamp))
            if (sections.isNotEmpty()) dao.insertSections(sections.map { section ->
                SectionEntity(section.id, revisionId, section.position, section.title,
                    section.durationSeconds, section.distanceMillimeters, section.instructions,
                    section.targetType?.name, section.distanceUnit?.name, section.reps, section.calories,
                    section.heartRateBpm, section.heartRateCondition?.name, section.sets)
            })
            check(dao.advanceRevision(id, expectedRevisionId, revisionId, timestamp) == 1)
            sessions.followRevision(id, revisionId, today.toString(), timestamp)
            id
        }
    }

    /** Create an immutable revision for exactly one incomplete occurrence, without advancing the library. */
    suspend fun editOccurrence(sessionId: String, expectedRevisionId: String, revisionId: String,
                               draft: WorkoutDraft, now: Long): String = database.withTransaction {
        val normalized = draft.normalized()
        val sessions = database.sessions()
        val occurrence = checkNotNull(sessions.findEntity(sessionId)) { "Session unavailable" }
        check(occurrence.completedAt == null) { "Completed workouts cannot be edited" }
        val previous = checkNotNull(SessionRepository(database).find(sessionId)).revision
        val sections = normalized.sections.mapIndexed { index, section ->
            section.copy(id = "$revisionId-section-$index")
        }
        if (previous.id == revisionId) {
            check(previous.asDraft() == normalized.copy(sections = sections)) {
                "Edit already saved with different values"
            }
            return@withTransaction sessionId
        }
        check(previous.id == expectedRevisionId) { "Workout changed; reopen before editing" }
        check(normalized.activity == previous.activity) { "Activity cannot be changed" }
        if (previous.asDraft() == normalized) return@withTransaction sessionId
        val timestamp = maxOf(now, occurrence.updatedAt, previous.effectiveAt)
        val workoutId = occurrence.workoutId
        dao.insertRevision(WorkoutRevisionEntity(revisionId, workoutId,
            Math.addExact(checkNotNull(dao.lastRevisionNumber(workoutId)), 1),
            normalized.title, requireNotNull(normalized.activity).code, normalized.durationSeconds,
            normalized.distanceMillimeters, timestamp, timestamp))
        if (sections.isNotEmpty()) dao.insertSections(sections.map { section ->
            SectionEntity(section.id, revisionId, section.position, section.title,
                section.durationSeconds, section.distanceMillimeters, section.instructions,
                section.targetType?.name, section.distanceUnit?.name, section.reps, section.calories,
                section.heartRateBpm, section.heartRateCondition?.name, section.sets)
        })
        check(sessions.customize(sessionId, expectedRevisionId, revisionId, timestamp) == 1)
        sessionId
    }

    /** Archive the definition without deleting revisions or scheduled occurrences. */
    suspend fun archive(id: String, expectedRevisionId: String, now: Long) {
        database.withTransaction {
            val current = dao.findEntity(id) ?: error("Workout no longer available")
            if (current.archivedAt != null) return@withTransaction
            check(current.currentRevisionId == expectedRevisionId) { "Workout changed; reopen before deleting" }
            val timestamp = maxOf(now, current.updatedAt)
            check(dao.archive(id, expectedRevisionId, timestamp) == 1)
            database.sessions().pinForArchive(id, timestamp)
        }
    }

    /** Each explicit scheduling request has its own ID; retries reuse that ID. */
    suspend fun schedule(sessionId: String, workoutId: String, date: LocalDate,
                         today: LocalDate, now: Long): String = database.withTransaction {
        val sessions = database.sessions()
        val existing = sessions.findEntity(sessionId)
        if (existing != null) {
            check(existing.workoutId == workoutId && existing.scheduledLocalDate == date.toString())
            return@withTransaction sessionId
        }
        require(date in ScheduleDateRange(today))
        val workout = dao.findEntity(workoutId) ?: error("Workout unavailable")
        check(workout.archivedAt == null) { "Workout archived" }
        val order = Math.addExact(sessions.lastOrder(date.toString()) ?: -1L, 1L)
        val binding = if (date < today) RevisionBinding.PINNED else RevisionBinding.FOLLOW_LATEST
        sessions.insertSession(SessionEntity(sessionId, workoutId, workout.currentRevisionId,
            binding.name, date.toString(), order, null, now, now))
        sessionId
    }

    private fun List<LibraryRow>.toWorkout(): Workout? = firstOrNull()?.let { row ->
        Workout(row.workoutId, row.workoutCreatedAt, row.workoutUpdatedAt, row.archivedAt, toRevision())
    }
}

// The library and agenda read the same revision/section representation.
internal fun List<LibraryRow>.toRevision(): WorkoutRevision {
    val row = first()
    return WorkoutRevision(
        row.revisionId, row.workoutId, row.revisionNumber, row.title,
        ActivityType.fromCode(row.activityCode), row.plannedDurationSeconds,
        row.plannedDistanceMillimeters, row.effectiveAt, row.revisionCreatedAt,
        mapNotNull { item ->
            item.sectionId?.let { id ->
                Section(id, requireNotNull(item.sectionPosition), requireNotNull(item.sectionTitle),
                    item.sectionDurationSeconds, item.sectionDistanceMillimeters,
                    requireNotNull(item.sectionInstructions),
                    item.sectionTargetType?.let(StepTargetType::valueOf),
                    item.sectionDistanceUnit?.let(StepDistanceUnit::valueOf),
                    item.sectionReps, item.sectionCalories, item.sectionHeartRateBpm,
                    item.sectionHeartRateCondition?.let(HeartRateCondition::valueOf), item.sectionSets)
            }
        }.sortedBy { it.position },
    )
}
