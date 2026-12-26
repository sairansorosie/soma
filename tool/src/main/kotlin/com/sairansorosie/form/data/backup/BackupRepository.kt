package com.sairansorosie.form.data.backup

import androidx.room.withTransaction
import com.sairansorosie.form.data.local.BackupDao
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.repository.clearData
import com.sairansorosie.form.domain.settings.DataAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal enum class ExportResult { VERIFIED, EXCEEDS_RESTORE_LIMIT }

internal fun decodeUpload(bytes: ByteArray): Snapshot =
    BackupCodec.decode(bytes).also { it.data.checkRestoreSize() }

internal class MissingUpload : Exception()

internal data class RestorePreview(val incoming: Snapshot, val current: BackupData) {
    fun verify(upload: Snapshot, live: BackupData) {
        check(incoming == upload && current == live && incoming.data != live)
    }

    fun confirmed(text: String) = text.trim().equals("RESTORE", ignoreCase = true)
}

private suspend fun BackupDao.snapshot(): BackupData {
    checkBackupSize(rowCount(), 0)
    checkBackupSize(0, textBytes())
    return BackupData(workouts(), revisions(), sections(), sessions(), logs(), preferences())
}

internal class BackupRepository(private val database: FormDatabase, private val files: BackupFiles) {
    private val dao = database.backup()

    private fun uploaded() = decodeUpload(files.read(IMPORT) ?: throw MissingUpload())

    suspend fun create() = withContext(Dispatchers.IO) {
        backupLock.withLock {
            val current = database.withTransaction { dao.snapshot() }
            files.saveVerified(EXPORT, Snapshot(System.currentTimeMillis(), current))
            try {
                current.checkRestoreSize()
                ExportResult.VERIFIED
            } catch (_: RestoreTooLarge) {
                ExportResult.EXCEEDS_RESTORE_LIMIT
            }
        }
    }

    suspend fun preview() = withContext(Dispatchers.IO) {
        val incoming = uploaded()
        val current = database.withTransaction { dao.snapshot() }
        // Never replace live data if the safety copy would be refused on recovery.
        current.checkRestoreSize()
        RestorePreview(incoming, current)
    }

    suspend fun restore(preview: RestorePreview, confirmation: String) = withContext(Dispatchers.IO) {
        require(preview.confirmed(confirmation))
        backupLock.withLock {
            val current = database.withTransaction { dao.snapshot() }
            preview.verify(uploaded(), current)
            current.checkRestoreSize()
            files.withSafetyCopy(Snapshot(System.currentTimeMillis(), current)) {
                database.withTransaction {
                    // Either the upload or the live records could change while writing the copy.
                    preview.verify(uploaded(), dao.snapshot())
                    val data = preview.incoming.data
                    currentCoroutineContext().ensureActive()
                    database.clearData(DataAction.RESET)
                    dao.insertWorkouts(data.workouts)
                    dao.insertRevisions(data.workoutRevisions)
                    dao.insertSections(data.sections)
                    dao.insertSessions(data.sessions)
                    dao.insertLogs(data.workoutLogs)
                    dao.insertPreferences(data.preferences)
                    check(dao.snapshot() == data)
                    currentCoroutineContext().ensureActive()
                }
            }
        }
    }
}
