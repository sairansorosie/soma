package com.sairansorosie.form.data.backup

import com.sairansorosie.form.data.local.SectionEntity
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.session.*
import java.time.LocalDate

internal const val MAX_ROWS = 20_000

// Keep each row comfortably inside Android's cursor window, even for multi-byte text.
private fun String.checkText() = require(length <= 65_536 && '\u0000' !in this)

private fun Long.checkTime() = require(this in 0L..253402300799999L)

private fun String.checkId() = require(length in 1..256 && isNotBlank() && none { it.isISOControl() })

private fun <T> List<T>.byId(id: (T) -> String): Map<String, T> {
    forEach { id(it).checkId() }
    return associateBy(id).also { require(it.size == size) }
}

private fun SectionEntity.section() = Section(
    id, position, title, durationSeconds, distanceMillimeters, instructions,
    targetType?.let(StepTargetType::valueOf), distanceUnit?.let(StepDistanceUnit::valueOf),
    reps, calories, heartRateBpm, heartRateCondition?.let(HeartRateCondition::valueOf), sets,
)

internal fun Snapshot.validate() {
    require(format == "soma-backup" && formatVersion == 1 && databaseVersion == 7)
    require(applicationId == "com.sairansorosie.soma" && applicationVersion.isNotBlank() && applicationVersion.length <= 128)
    require(createdAt > 0)
    createdAt.checkTime()
    with(data) {
        checkBackupSize(workouts.size.toLong() + workoutRevisions.size + sections.size + sessions.size +
            workoutLogs.size + preferences.size, 0)
        val definitions = workouts.byId { it.id }
        val revisions = workoutRevisions.byId { it.id }
        val occurrences = sessions.byId { it.id }
        sections.byId { it.id }
        workoutLogs.byId { it.sessionId }
        val steps = sections.groupBy { it.revisionId }
        require(revisions.keys.containsAll(steps.keys))
        for (w in workouts) {
            w.createdAt.checkTime()
            w.updatedAt.checkTime()
            w.archivedAt?.checkTime()
            require(revisions[w.currentRevisionId]?.workoutId == w.id)
        }
        val numbers = mutableSetOf<Pair<String, Int>>()
        for (r in workoutRevisions) {
            r.title.checkText()
            r.createdAt.checkTime()
            r.effectiveAt.checkTime()
            require(r.workoutId in definitions && r.number in 1 until Int.MAX_VALUE)
            require(numbers.add(r.workoutId to r.number))
            val ordered = steps[r.id].orEmpty().sortedBy { it.position }
            ordered.forEach {
                it.title.checkText()
                it.instructions.checkText()
            }
            require(ordered.withIndex().all { (i, step) -> step.position == i })
            val draft = WorkoutDraft(r.title, ActivityType.fromCode(r.activityCode),
                r.plannedDurationSeconds, r.plannedDistanceMillimeters, ordered.map { it.section() })
            require(draft.errors().valid)
        }
        for (s in sessions) {
            require(revisions[s.revisionId]?.workoutId == s.workoutId)
            s.createdAt.checkTime()
            s.updatedAt.checkTime()
            s.completedAt?.checkTime()
            val binding = RevisionBinding.valueOf(s.revisionBinding)
            if (binding == RevisionBinding.FOLLOW_LATEST) {
                val workout = definitions.getValue(s.workoutId)
                require(s.completedAt == null && workout.archivedAt == null && s.revisionId == workout.currentRevisionId)
            }
            require(s.stableOrder in 0 until Long.MAX_VALUE)
            val date = LocalDate.parse(s.scheduledLocalDate)
            require(date.year in 1..9999 && date.toString() == s.scheduledLocalDate)
        }
        for (log in workoutLogs) {
            // A migrated incomplete occurrence can still own a legacy log (REG-04-27).
            val session = occurrences.getValue(log.sessionId)
            val revision = revisions.getValue(session.revisionId)
            log.updatedAt.checkTime()
            log.notes?.checkText()
            log.distanceUnit?.let(StepDistanceUnit::valueOf)
            log.elevationUnit?.let(ElevationUnit::valueOf)
            log.results().validate(ActivityType.fromCode(revision.activityCode))
        }
        require(preferences.size <= 1)
        preferences.forEach {
            require(it.key == "week_start")
            WeekStart.valueOf(it.value)
        }
    }
}

// The stored row limit does not bound the LEFT JOINs in SessionDao and WorkoutDao.
// Schedule can extend across all dates. Count each revision once, then charge its
// projected rows and repeated text per occurrence without building the join.
internal class RestoreTooLarge : IllegalArgumentException()

private const val MAX_JOINED_CHARS = 4L * 1024 * 1024

private class QueryBudget {
    private var rows = 0L
    private var chars = 0L

    fun add(count: Int, text: Long) {
        rows += count
        chars += text
        if (rows > MAX_ROWS || chars > MAX_JOINED_CHARS) throw RestoreTooLarge()
    }
}

internal fun BackupData.checkRestoreSize() {
    val library = QueryBudget()
    val agenda = QueryBudget()
    val steps = sections.groupBy { it.revisionId }
    val occurrences = sessions.groupBy { it.revisionId }
    val current = workouts.filter { it.archivedAt == null }.mapTo(mutableSetOf()) { it.currentRevisionId }
    for (revision in workoutRevisions) {
        val items = steps[revision.id].orEmpty()
        val rows = items.size.coerceAtLeast(1)
        val header = revision.workoutId.length.toLong() + revision.id.length +
            revision.title.length + revision.activityCode.length
        val text = rows * header + items.sumOf {
            it.id.length.toLong() + it.title.length + it.instructions.length +
                it.targetType.orEmpty().length + it.distanceUnit.orEmpty().length +
                it.heartRateCondition.orEmpty().length
        }
        if (revision.id in current) library.add(rows, text)
        for (session in occurrences[revision.id].orEmpty()) {
            val extra = session.id.length.toLong() + session.scheduledLocalDate.length + session.revisionBinding.length
            agenda.add(rows, text + rows * extra)
        }
    }
}
