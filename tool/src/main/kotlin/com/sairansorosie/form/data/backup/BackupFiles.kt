package com.sairansorosie.form.data.backup

import com.thelightphone.sdk.LightFileShare
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import java.io.ByteArrayOutputStream
import java.io.InputStream

internal const val EXPORT = "backups/soma-backup.json"
internal const val SAFETY = "backups/before-restore.json"
internal const val PENDING = "backups/pending-restore.json"
internal const val IMPORT = "imports/soma-backup.json"

// File operations can extend past the Room commit. Serialize them across Settings screens.
internal val backupLock = Mutex()
private val fixedPaths = setOf(IMPORT, PENDING, SAFETY, EXPORT)
private val pendingName = Regex("""backups/pending-restore(-[1-9][0-9]*)?\.json""")

private fun BackupFiles.pendingPaths() = backupPaths().filterTo(mutableSetOf(), pendingName::matches)

internal fun BackupFiles.resetPaths(): Set<String> = fixedPaths + pendingPaths()

internal fun InputStream.readBackup(): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) return out.toByteArray()
        checkBackupSize(0, out.size().toLong() + count)
        out.write(buffer, 0, count)
    }
}

internal interface BackupFiles {
    fun backupPaths(): List<String>
    fun exists(path: String): Boolean
    fun read(path: String): ByteArray?
    fun write(path: String, bytes: ByteArray)
    fun delete(path: String)
}

internal class SharedBackupFiles(private val share: LightFileShare) : BackupFiles {
    override fun backupPaths() = share.list("backups").filter { it.isFile }.map { "backups/${it.name}" }
    override fun exists(path: String) = share.exists(path)
    override fun read(path: String) = share.readStream(path) { it.readBackup() }
    override fun write(path: String, bytes: ByteArray) = share.writeBytes(path, bytes)
    override fun delete(path: String) {
        if (share.exists(path)) check(share.delete(path))
    }
}

internal fun BackupFiles.saveVerified(path: String, snapshot: Snapshot) {
    val bytes = BackupCodec.encode(snapshot)
    check(BackupCodec.decode(bytes) == snapshot)
    writeVerified(path, bytes)
}

private fun BackupFiles.writeVerified(path: String, bytes: ByteArray) {
    write(path, bytes)
    check(bytes.contentEquals(read(path)))
}

// A retry must only touch failed files. The database reset has already committed.
internal fun BackupFiles.cleanup(paths: Set<String>): Set<String> {
    require(paths.all { it in fixedPaths || pendingName.matches(it) })
    return paths.filterTo(mutableSetOf()) {
        try {
            delete(it)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            true
        }
    }
}

internal sealed interface SafetyResult {
    data object Saved : SafetyResult
    data class Pending(val filename: String) : SafetyResult
    data object CleanupIncomplete : SafetyResult
}

internal suspend fun BackupFiles.withSafetyCopy(current: Snapshot, replace: suspend () -> Unit): SafetyResult {
    // A leftover may be the only recovery point. Never decode, promote or overwrite it on retry.
    val previous = pendingPaths()
    var stage = PENDING
    var suffix = 1
    while (stage in previous || exists(stage)) {
        stage = "backups/pending-restore-${suffix++}.json"
    }
    val bytes = BackupCodec.encode(current)
    check(BackupCodec.decode(bytes) == current)
    try {
        writeVerified(stage, bytes)
        replace()
    } catch (e: CancellationException) {
        // Cancellation may race commit. Leave this attempt's verified file available.
        throw e
    } catch (e: Exception) {
        cleanup(setOf(stage))
        throw e
    }

    // Room has committed. Keep every pending file until the new safety copy is verified.
    try {
        writeVerified(SAFETY, bytes)
    } catch (e: Exception) {
        return SafetyResult.Pending(stage.substringAfterLast('/'))
    }
    return if (cleanup(previous + stage).isEmpty()) SafetyResult.Saved else SafetyResult.CleanupIncomplete
}
