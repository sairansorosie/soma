package com.sairansorosie.form.data.repository

import androidx.room.withTransaction
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.local.SessionRow
import com.sairansorosie.form.data.local.WorkoutLogEntity
import com.sairansorosie.form.domain.session.WorkoutResults
import com.sairansorosie.form.domain.session.AgendaWindow
import com.sairansorosie.form.domain.session.RevisionBinding
import com.sairansorosie.form.domain.session.ScheduledSession
import com.sairansorosie.form.domain.session.canCompleteSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class SessionRepository(private val database: FormDatabase) {
    private val dao = database.sessions()

    suspend fun reconcileElapsed(today: LocalDate, now: Long) {
        dao.pinElapsed(today.toString(), now)
    }

    suspend fun find(id: String): ScheduledSession? =
        dao.findSession(id).takeIf { it.isNotEmpty() }?.toSession()

    /** Commit the exact occurrence once; repeated requests retain the first completion time. */
    suspend fun complete(id: String): ScheduledSession = database.withTransaction {
        val existing = checkNotNull(dao.findEntity(id)) { "Session not found" }
        if (existing.completedAt == null) {
            val today = LocalDate.now()
            check(canCompleteSession(LocalDate.parse(existing.scheduledLocalDate), existing.completedAt, today)) {
                "Future workouts cannot be completed"
            }
            // Discard legacy retained logs only on a new completion, not an idempotent retry.
            database.logs().remove(id)
            check(dao.completeEligible(id, today.toString(), System.currentTimeMillis()) == 1)
        }
        checkNotNull(find(id))
    }

    /** Undo completion and discard its log atomically, preserving the scheduled revision. */
    suspend fun undoCompletion(id: String) = database.withTransaction {
        val existing = checkNotNull(dao.findEntity(id)) { "Session not found" }
        if (existing.completedAt != null) {
            check(dao.undoCompletion(id, System.currentTimeMillis()) == 1)
            database.logs().remove(id)
        }
    }

    suspend fun deleteResults(id: String) = database.withTransaction {
        val session = checkNotNull(dao.findEntity(id)) { "Session not found" }
        check(session.completedAt != null) { "Complete the workout first" }
        database.logs().remove(id)
    }

    suspend fun results(id: String): WorkoutResults? = database.logs().find(id)?.results()

    /** Completion is already committed; this transaction only changes the optional log. */
    suspend fun saveResults(id: String, results: WorkoutResults) = database.withTransaction {
        val session = checkNotNull(find(id)) { "Session not found" }
        check(session.completedAt != null) { "Complete the workout first" }
        results.validate(session.revision.activity)
        val logs = database.logs()
        if (results.isEmpty()) {
            logs.remove(id)
        } else {
            logs.save(WorkoutLogEntity(id, results.durationSeconds, results.distanceMillimeters,
                results.elevationGainMillimeters, results.averageHeartRateBpm, results.caloriesKcal,
                results.effort, results.satisfaction, results.notes?.takeIf { it.isNotBlank() },
                System.currentTimeMillis(), results.distanceUnit?.name, results.elevationUnit?.name))
        }
    }

    /** Remove precisely one incomplete occurrence; repeated removal is harmless. */
    suspend fun remove(id: String, confirmedResultsDeletion: Boolean = false) = database.withTransaction {
        val existing = dao.findEntity(id) ?: return@withTransaction
        check(existing.completedAt == null) { "Completed sessions are retained" }
        check(confirmedResultsDeletion || database.logs().find(id) == null) { "Confirm deletion of retained results" }
        check(dao.removeIncomplete(id) == 1)
    }

    fun observe(window: AgendaWindow): Flow<List<ScheduledSession>> =
        dao.observeRange(window.first.toString(), window.last.toString()).map { rows ->
            rows.groupBy { it.sessionId }.values.map { it.toSession() }
        }

    private fun List<SessionRow>.toSession(): ScheduledSession {
        val row = first()
        return ScheduledSession(row.sessionId, LocalDate.parse(row.scheduledLocalDate), row.stableOrder,
            map { it.workout }.toRevision(), RevisionBinding.valueOf(row.revisionBinding), row.completedAt)
    }
}
