package com.sairansorosie.form.data.backup

import com.sairansorosie.form.data.local.*
import com.sairansorosie.soma.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.encodeToStream
import java.io.ByteArrayOutputStream
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/** Format 1 uses the raw v7 rows. Keep nulls, including pre-v6 units and pre-v7 sets. */
@Serializable
internal data class BackupData(
    val workouts: List<WorkoutEntity>,
    val workoutRevisions: List<WorkoutRevisionEntity>,
    val sections: List<SectionEntity>,
    val sessions: List<SessionEntity>,
    val workoutLogs: List<WorkoutLogEntity>,
    val preferences: List<FormPreference>,
)

@Serializable
internal data class Snapshot(
    val createdAt: Long,
    val data: BackupData,
    val format: String = "soma-backup",
    val formatVersion: Int = 1,
    val applicationId: String = "com.sairansorosie.soma",
    val applicationVersion: String = BuildConfig.VERSION_NAME,
    val databaseVersion: Int = 7,
)

@Serializable
private data class Envelope(val snapshot: Snapshot, val checksum: String)

internal class BackupTooLarge : IllegalArgumentException()

internal fun checkBackupSize(rows: Long, bytes: Long) {
    if (rows > MAX_ROWS || bytes > BackupCodec.MAX_BYTES) throw BackupTooLarge()
}

private class LimitedOutput : ByteArrayOutputStream() {
    override fun write(b: Int) {
        checkBackupSize(0, size().toLong() + 1)
        super.write(b)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        checkBackupSize(0, size().toLong() + len)
        super.write(b, off, len)
    }
}

internal object BackupCodec {
    const val MAX_BYTES = 4 * 1024 * 1024
    private val json = Json { encodeDefaults = true }

    // Corruption detection only. Validate even files with a correct checksum.
    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }

    @OptIn(ExperimentalSerializationApi::class)
    private inline fun <reified T> boundedJson(value: T): ByteArray {
        val output = LimitedOutput()
        json.encodeToStream(value, output)
        return output.toByteArray()
    }

    private fun checksum(snapshot: Snapshot) = digest(boundedJson(snapshot))

    fun encode(snapshot: Snapshot): ByteArray {
        snapshot.validate()
        return boundedJson(Envelope(snapshot, checksum(snapshot)))
    }

    fun decode(bytes: ByteArray): Snapshot {
        require(bytes.size in 1..MAX_BYTES)
        val text = bytes.decodeToString(throwOnInvalidSequence = true)
        // Reject excessive nesting and row counts before allocating lists of untrusted objects.
        var escaped = false
        var quoted = false
        var depth = 0
        var objects = 0
        for (c in text) {
            when {
                escaped -> escaped = false
                quoted && c == '\\' -> escaped = true
                c == '"' -> quoted = !quoted
                !quoted && (c == '{' || c == '[') -> {
                    require(++depth <= 5)
                    if (c == '{') require(++objects <= MAX_ROWS + 3)
                }
                !quoted && (c == '}' || c == ']') -> require(--depth >= 0)
            }
        }
        val envelope = json.decodeFromString<Envelope>(text)
        // Only accept the exact format emitted by Soma, including all keys, exactly once.
        require(boundedJson(envelope).contentEquals(bytes))
        require(checksum(envelope.snapshot) == envelope.checksum)
        return envelope.snapshot.also { it.validate() }
    }
}
