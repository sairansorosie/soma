package com.sairansorosie.form.data.backup

import com.sairansorosie.form.data.local.*
import kotlin.test.*

class BackupTest {
    private val workout = WorkoutEntity("w", "r2", 1, 2, 3)
    private val revision = WorkoutRevisionEntity("r", "w", 1, "Intervals", "hiit", null, null, 1, 1)
    private val step = SectionEntity("s", "r", 0, "Steps", null, null, "[]{}",
        targetType = "REPS", reps = 8, sets = 3)
    private val session = SessionEntity("o", "w", "r", "PINNED", "2026-12-18", 0, 3, 1, 3)
    private val log = WorkoutLogEntity("o", 60, 123L, null, null, null, 3, null, "Été\n\"\\{}", 3)
    private val data = BackupData(listOf(workout),
        listOf(revision, revision.copy(id = "r2", number = 2, title = "Edited")),
        listOf(step), listOf(session), listOf(log), listOf(FormPreference("week_start", "MONDAY")))
    private val backup = Snapshot(4, data)

    @Test fun preservesArchiveHistorySetsUnitsAndNotes() {
        val bytes = BackupCodec.encode(backup)
        assertEquals(backup, BackupCodec.decode(bytes))
        assertContentEquals(bytes, BackupCodec.encode(BackupCodec.decode(bytes)))
    }

    @Test fun preservesLegacyIncompleteLogAndSteps() {
        val legacy = backup.copy(data = data.copy(
            sessions = listOf(session.copy(completedAt = null)),
            sections = listOf(step.copy(targetType = null, reps = null, sets = null))))
        assertEquals(legacy, BackupCodec.decode(BackupCodec.encode(legacy)))
    }

    @Test fun emptyDatabaseRoundTrips() {
        val empty = backup.copy(data = BackupData(emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), emptyList()))
        assertEquals(empty, BackupCodec.decode(BackupCodec.encode(empty)))
    }

    @Test fun rejectsForeignAndFutureFormats() {
        for (bad in listOf(backup.copy(applicationId = "other"), backup.copy(format = "other"),
            backup.copy(formatVersion = 2), backup.copy(databaseVersion = 8), backup.copy(createdAt = 0))) {
            assertFails { BackupCodec.encode(bad) }
        }
    }

    @Test fun rejectsEditsTruncationDuplicatesAndInvalidEncoding() {
        val json = BackupCodec.encode(backup).decodeToString()
        for (bad in listOf(json.replace("Edited", "Forged"), json.dropLast(1),
            json.replace("\"createdAt\":4", "\"createdAt\":1,\"createdAt\":4"), json + "{}")) {
            assertFails { BackupCodec.decode(bad.encodeToByteArray()) }
        }
        assertFails { BackupCodec.decode(byteArrayOf(-1)) }
    }

    @Test fun boundsInput() {
        val bytes = ByteArray(BackupCodec.MAX_BYTES + 1)
        assertFails { bytes.inputStream().readBackup() }
        assertFails { BackupCodec.decode(bytes) }
        assertFails { BackupCodec.decode("[".repeat(10000).encodeToByteArray()) }
        assertFails { backup.copy(data = data.copy(sections = List(MAX_ROWS) { step })).validate() }
    }

    @Test fun rejectsBrokenReferencesAndDuplicateKeys() {
        for (bad in listOf(data.copy(workouts = listOf(workout.copy(currentRevisionId = "gone"))),
            data.copy(workoutRevisions = listOf(revision, revision.copy(id = "r2"))),
            data.copy(sections = listOf(step.copy(revisionId = "gone"))),
            data.copy(sections = listOf(step, step.copy(id = "other"))),
            data.copy(sessions = listOf(session.copy(workoutId = "gone"))),
            data.copy(sessions = listOf(session, session)),
            data.copy(workoutLogs = listOf(log.copy(sessionId = "gone"))))) {
            assertFails { backup.copy(data = bad).validate() }
        }
    }

    @Test fun rejectsInvalidValues() {
        for (bad in listOf(data.copy(preferences = listOf(FormPreference("week_start", "SATURDAY"))),
            data.copy(sections = listOf(step.copy(sets = 0))),
            data.copy(workoutLogs = listOf(log.copy(effort = 6))),
            data.copy(workoutLogs = listOf(log.copy(distanceUnit = "UNKNOWN"))),
            data.copy(sessions = listOf(session.copy(revisionBinding = "FOLLOW_LATEST"))),
            data.copy(sessions = listOf(session.copy(scheduledLocalDate = "2025-02-29"))))) {
            assertFails { backup.copy(data = bad).validate() }
        }
    }

    @Test fun verificationFailsClosedOnWriteOrReadbackErrors() {
        val files = object : BackupFiles {
            override fun backupPaths() = emptyList<String>()
            override fun exists(path: String) = bytes != null
            var bytes: ByteArray? = null
            var full = false
            override fun write(path: String, bytes: ByteArray) { check(!full) }
            override fun read(path: String) = bytes
            override fun delete(path: String) = error("unexpected deletion")
        }
        assertFails { files.saveVerified(SAFETY, backup) }
        files.bytes = byteArrayOf(1)
        assertFails { files.saveVerified(SAFETY, backup) }
        files.bytes = BackupCodec.encode(backup)
        files.saveVerified(SAFETY, backup)
        files.full = true
        assertFails { files.saveVerified(SAFETY, backup) }
    }

    @Test fun staleAndRepeatedRestoreAreRejected() {
        val current = data.copy(preferences = emptyList())
        val preview = RestorePreview(backup, current)
        preview.verify(backup, current)
        assertFails { preview.verify(backup.copy(createdAt = 5), current) }
        assertFails { preview.verify(backup, current.copy(workoutLogs = emptyList())) }
        assertFails { RestorePreview(backup, data).verify(backup, data) }
    }

    @Test fun rejectsUnrepresentableTextAndTimes() {
        assertFails { backup.copy(createdAt = Long.MAX_VALUE).validate() }
        for (text in listOf("x".repeat(65537), "a\u0000b")) {
            assertFails { backup.copy(data = data.copy(workoutLogs = listOf(log.copy(notes = text)))).validate() }
        }
    }

    @Test fun confirmationRequiresWholeWord() {
        val preview = RestorePreview(backup, data)
        assertFalse(preview.confirmed(""))
        assertFalse(preview.confirmed("RESET"))
        assertFalse(preview.confirmed("restore now"))
        assertTrue(preview.confirmed(" restore "))
    }

    private fun repeated(steps: Int, count: Int): Snapshot = backup.copy(data = data.copy(
        sections = List(steps) { step.copy(id = "s$it", position = it) },
        sessions = List(count) { session.copy(id = "o$it", stableOrder = it.toLong()) },
        workoutLogs = emptyList(),
    ))

    @Test fun rejectsMillionRowUploadWithoutChangingTheExportFormat() {
        val source = repeated(1000, 1000)
        val bytes = BackupCodec.encode(source)
        assertEquals(source, BackupCodec.decode(bytes))
        assertFailsWith<RestoreTooLarge> { decodeUpload(bytes) }
    }

    @Test fun countsPinnedRevisionsAndStepFreeSessionsAcrossDates() {
        // The archived workout's current revision has no steps. Its older revision has 100.
        val limit = repeated(100, 200)
        assertEquals(limit, decodeUpload(BackupCodec.encode(limit)))
        val extra = session.copy(revisionId = "r2", scheduledLocalDate = "2020-01-01")
        val over = limit.copy(data = limit.data.copy(sessions = limit.data.sessions + extra))
        assertFailsWith<RestoreTooLarge> { decodeUpload(BackupCodec.encode(over)) }
    }

    @Test fun rejectsRepeatedTextEvenWithFewJoinedRows() {
        val source = repeated(1, 64)
        val large = source.data.copy(sections = listOf(step.copy(instructions = "x".repeat(65536))))
        assertFailsWith<RestoreTooLarge> { decodeUpload(BackupCodec.encode(source.copy(data = large))) }
        large.copy(sessions = large.sessions.take(63)).checkRestoreSize()
    }

    @Test fun boundsRepeatedLibraryTitlesEvenWithoutSessions() {
        val source = repeated(64, 0)
        val large = source.data.copy(
            workouts = listOf(workout.copy(currentRevisionId = "r", archivedAt = null)),
            workoutRevisions = listOf(revision.copy(title = "x".repeat(65536))),
        )
        assertFailsWith<RestoreTooLarge> { decodeUpload(BackupCodec.encode(source.copy(data = large))) }
        large.copy(workouts = listOf(workout.copy(currentRevisionId = "r"))).checkRestoreSize()
    }
}
