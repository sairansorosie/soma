package com.sairansorosie.form.data.backup

import com.sairansorosie.form.data.local.FormPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class BackupHardeningTest {
    // Frozen SDK 0.4.7 synthetic Tool Manager export. Do not regenerate with the current encoder.
    private val fixture = checkNotNull(javaClass.getResourceAsStream("/backup/soma-v1.json")).use { it.readBytes() }
    private val original = BackupCodec.decode(fixture)
    private val outgoing = original.copy(createdAt = 42, data = original.data.copy(
        preferences = listOf(FormPreference("week_start", "SUNDAY"))))

    private class Files : BackupFiles {
        val content = mutableMapOf<String, ByteArray>()
        val deletions = mutableListOf<String>()
        var failWrite: String? = null
        var corruptRead: String? = null
        var failDelete: String? = null
        override fun backupPaths() = content.keys.toList()
        override fun exists(path: String) = path in content
        override fun read(path: String) = content[path]?.let { if (path == corruptRead) byteArrayOf(1) else it }
        override fun write(path: String, bytes: ByteArray) {
            check(path != failWrite)
            content[path] = bytes
        }
        override fun delete(path: String) {
            deletions += path
            check(path != failDelete)
            content.remove(path)
        }
    }

    private val files = Files().apply {
        content[SAFETY] = fixture
        content[EXPORT] = fixture
    }

    @Test fun readsFrozenV1AndPreservesEveryByte() {
        assertEquals("65487bd983739a4d2e0c200426030ede5e7625c9f7f19082df156af62d1e0594", BackupCodec.digest(fixture))
        with(original.data) {
            assertEquals(workouts.single().currentRevisionId, workoutRevisions.single().id)
            assertEquals(listOf(0, 1, 2), sections.map { it.position })
            assertEquals(sessions.single().id, workoutLogs.single().sessionId)
            assertEquals(3, workoutLogs.single().effort)
            assertEquals("MONDAY", preferences.single().value)
        }
        assertContentEquals(fixture, BackupCodec.encode(original))
    }

    @Test fun freshExportUsesTheSameV1IdentityOnBetaAndProduction() {
        val fresh = Snapshot(original.createdAt, original.data)
        assertEquals("com.sairansorosie.soma", fresh.applicationId)
        val bytes = BackupCodec.encode(fresh)
        assertEquals(fresh, decodeUpload(bytes))
        // Normalize only the app version when comparing against the frozen release.
        assertContentEquals(fixture, BackupCodec.encode(fresh.copy(applicationVersion = original.applicationVersion)))
        assertFailsWith<IllegalArgumentException> {
            BackupCodec.encode(fresh.copy(applicationId = "com.sairansorosie.soma.beta"))
        }
    }

    @Test fun preflightAndInputRespectInclusiveLimits() {
        val limit = BackupCodec.MAX_BYTES.toLong()
        checkBackupSize(MAX_ROWS.toLong(), limit)
        assertFailsWith<BackupTooLarge> { checkBackupSize(MAX_ROWS + 1L, 0) }
        assertFailsWith<BackupTooLarge> { checkBackupSize(1, limit + 1) }
        assertFailsWith<BackupTooLarge> { checkBackupSize(1, Long.MAX_VALUE) }
        assertEquals(limit.toInt(), ByteArray(limit.toInt()).inputStream().readBackup().size)
        assertFailsWith<BackupTooLarge> { ByteArray(limit.toInt() + 1).inputStream().readBackup() }
    }

    @Test fun encodingBudgetIncludesEscapedTextAndEnvelope() {
        val step = original.data.sections.first()
        val steps = List(12) { step.copy(id = "s$it", position = it, instructions = "\u0001".repeat(65536)) }
        val large = original.copy(data = original.data.copy(sections = steps))
        assertFailsWith<BackupTooLarge> { BackupCodec.encode(large) }
        val smaller = large.copy(data = large.data.copy(sections = steps.take(10)))
        assertEquals(smaller, BackupCodec.decode(BackupCodec.encode(smaller)))
    }

    @Test fun exactEncodedByteLimitIncludesChecksum() {
        val step = original.data.sections.first()
        val steps = List(64) { step.copy(id = "s$it", position = it, instructions = "") }
        fun snapshot(lastLength: Int) = original.copy(data = original.data.copy(
            sections = steps.mapIndexed { index, row ->
                row.copy(instructions = "x".repeat(if (index == steps.lastIndex) lastLength else 65536))
            }))
        val room = BackupCodec.MAX_BYTES - BackupCodec.encode(snapshot(0)).size
        assertTrue(room in 1 until 65536)
        assertEquals(BackupCodec.MAX_BYTES, BackupCodec.encode(snapshot(room)).size)
        assertFailsWith<BackupTooLarge> { BackupCodec.encode(snapshot(room + 1)) }
    }

    @Test fun failureToStageOrReadBackPreventsReplacement() = runBlocking {
        for (writeError in listOf(true, false)) {
            files.failWrite = if (writeError) PENDING else null
            files.corruptRead = if (writeError) null else PENDING
            assertFailsWith<IllegalStateException> {
                files.withSafetyCopy(outgoing) { fail("Replacement ran before verification") }
            }
            assertContentEquals(fixture, files.read(SAFETY))
            assertFalse(PENDING in files.content)
        }
    }

    @Test fun rollbackPreservesPreviousSafetyAndManualExport() = runBlocking {
        assertFailsWith<IllegalStateException> {
            files.withSafetyCopy(outgoing) {
                assertContentEquals(fixture, files.read(SAFETY))
                assertEquals(outgoing, BackupCodec.decode(files.read(PENDING)!!))
                error("last insert failed")
            }
        }
        assertContentEquals(fixture, files.read(SAFETY))
        assertContentEquals(fixture, files.read(EXPORT))
        assertFalse(PENDING in files.content)
    }

    private val retryPath = "backups/pending-restore-1.json"
    private val edited = outgoing.copy(createdAt = 43, data = outgoing.data.copy(workoutLogs = emptyList()))

    @Test fun promotionFailureKeepsVerifiedRecoveryFileAcrossRetry() = runBlocking {
        files.failWrite = SAFETY
        assertEquals(SafetyResult.Pending("pending-restore.json"), files.withSafetyCopy(outgoing) {})
        val pending = files.read(PENDING)!!
        assertEquals(outgoing, BackupCodec.decode(pending))
        val result = files.withSafetyCopy(edited) {
            assertContentEquals(fixture, files.read(SAFETY))
            assertContentEquals(pending, files.read(PENDING))
        }
        assertEquals(SafetyResult.Pending("pending-restore-1.json"), result)
        assertEquals(edited, BackupCodec.decode(files.read(retryPath)!!))
        assertContentEquals(pending, files.read(PENDING))
        assertContentEquals(fixture, files.read(SAFETY))
        files.failWrite = null
        assertEquals(SafetyResult.Saved, files.withSafetyCopy(original) {})
        assertEquals(setOf(EXPORT, SAFETY), files.content.keys)
    }

    @Test fun cancelledRestoreThenEditThenRollbackPreservesBothRecoveryPoints() = runBlocking {
        assertFailsWith<CancellationException> {
            files.withSafetyCopy(outgoing) { throw CancellationException() }
        }
        val pending = files.read(PENDING)!!
        assertFailsWith<IllegalStateException> {
            files.withSafetyCopy(edited) {
                assertEquals(edited, BackupCodec.decode(files.read(retryPath)!!))
                assertContentEquals(fixture, files.read(SAFETY))
                assertContentEquals(pending, files.read(PENDING))
                error("last insert failed")
            }
        }
        assertContentEquals(fixture, files.read(SAFETY))
        assertContentEquals(fixture, files.read(EXPORT))
        assertContentEquals(pending, files.read(PENDING))
        assertFalse(retryPath in files.content)
    }

    @Test fun damagedPendingIsIgnoredUntilVerifiedSuccess() = runBlocking {
        for (bad in listOf(byteArrayOf(1), ByteArray(BackupCodec.MAX_BYTES + 1))) {
            files.content[PENDING] = bad
            val previous = files.read(SAFETY)
            assertFailsWith<IllegalStateException> {
                files.withSafetyCopy(edited) { error("rollback") }
            }
            assertContentEquals(bad, files.read(PENDING))
            files.corruptRead = SAFETY
            assertEquals(SafetyResult.Pending("pending-restore-1.json"), files.withSafetyCopy(edited) {
                assertContentEquals(bad, files.read(PENDING))
                assertContentEquals(previous, files.content[SAFETY])
            })
            assertContentEquals(bad, files.read(PENDING))
            files.corruptRead = null
            assertEquals(SafetyResult.Saved, files.withSafetyCopy(outgoing) {
                assertEquals(edited, BackupCodec.decode(files.read(retryPath)!!))
                assertContentEquals(bad, files.read(PENDING))
            })
            assertEquals(outgoing, BackupCodec.decode(files.read(SAFETY)!!))
            assertEquals(setOf(EXPORT, SAFETY), files.content.keys)
        }
    }

    @Test fun repeatedInterruptionsAndStageFailureDoNotConsumeEarlierCopies() = runBlocking {
        for (state in listOf(outgoing, edited)) {
            assertFailsWith<CancellationException> {
                files.withSafetyCopy(state) { throw CancellationException() }
            }
        }
        files.failWrite = "backups/pending-restore-2.json"
        assertFailsWith<IllegalStateException> {
            files.withSafetyCopy(original) { fail("stage write failed") }
        }
        assertContentEquals(fixture, files.read(SAFETY))
        assertEquals(outgoing, BackupCodec.decode(files.read(PENDING)!!))
        assertEquals(edited, BackupCodec.decode(files.read(retryPath)!!))
    }

    @Test fun numberedFilesCleanedOnResetWithoutTouchingLookalikes() {
        val others = setOf("backups/pending-restore-note.json", "imports/pending-restore-1.json",
            "backups/pending-restore-1.json.old", "backups/pending-restore-01.json")
        for (path in others + retryPath) files.content[path] = fixture
        assertTrue(files.cleanup(files.resetPaths()).isEmpty())
        assertEquals(others, files.content.keys)
        assertFailsWith<IllegalArgumentException> { files.cleanup(others) }
    }

    @Test fun failedPromotionReadbackKeepsRecoveryFile() = runBlocking {
        files.corruptRead = SAFETY
        assertEquals(SafetyResult.Pending("pending-restore.json"), files.withSafetyCopy(outgoing) {})
        assertEquals(outgoing, BackupCodec.decode(files.read(PENDING)!!))
    }

    @Test fun interruptedRestoreKeepsBothCopies() = runBlocking {
        assertFailsWith<CancellationException> {
            files.withSafetyCopy(outgoing) { throw CancellationException() }
        }
        assertContentEquals(fixture, files.read(SAFETY))
        assertEquals(outgoing, BackupCodec.decode(files.read(PENDING)!!))
    }

    @Test fun failedStageCleanupReportsDuplicateAfterCommit() = runBlocking {
        files.failDelete = PENDING
        assertEquals(SafetyResult.CleanupIncomplete, files.withSafetyCopy(outgoing) {})
        assertContentEquals(files.read(SAFETY), files.read(PENDING))
        assertEquals(outgoing, BackupCodec.decode(files.read(SAFETY)!!))
    }

    @Test fun resetRetriesOnlyFailedPathsAndLeavesOtherFilesAlone() {
        val unrelated = "imports/other.json"
        for (path in files.resetPaths() + unrelated) files.content[path] = fixture
        files.failDelete = SAFETY
        val failed = files.cleanup(files.resetPaths())
        assertEquals(setOf(SAFETY), failed)
        assertEquals(setOf(SAFETY, unrelated), files.content.keys)
        files.failDelete = null
        files.deletions.clear()
        assertTrue(files.cleanup(failed).isEmpty())
        assertEquals(listOf(SAFETY), files.deletions)
        assertFailsWith<IllegalArgumentException> { files.cleanup(setOf(unrelated)) }
        assertContentEquals(fixture, files.read(unrelated))
    }
}
