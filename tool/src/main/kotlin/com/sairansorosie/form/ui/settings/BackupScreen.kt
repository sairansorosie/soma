package com.sairansorosie.form.ui.settings

import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.backup.*
import com.sairansorosie.form.ui.editor.*
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal class BackupScreen(activity: SealedLightActivity, private val repository: BackupRepository) :
    LightScreen<Unit, BackupViewModel>(activity) {
    override val viewModelClass = BackupViewModel::class.java
    override fun createViewModel() = BackupViewModel(repository)

    override fun goBack(result: Unit?) {
        if (!viewModel.busy && !viewModel.cancel()) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            val preview = vm.preview
            key(vm.help, preview != null) {
                when {
                    vm.help -> EditorFrame("Transfer files", { goBack() }) {
                        BackupParagraph("Open Tool Manager on your computer and select Soma.")
                        BackupParagraph("In Download backups, select soma-backup.json. Save the ZIP privately and extract it. Files contain personal data in plain text.")
                        BackupParagraph("In Upload for restore, upload the extracted soma-backup.json. Choose Restore backup on your phone.")
                        BackupParagraph("To undo a restore, use before-restore.json or the pending file named after restore. Extract it and rename it soma-backup.json before uploading.")
                        BackupParagraph("After an interruption, download all safety and pending files first. Review each date and count. If one is invalid, try a trusted copy. No reset is needed.")
                    }
                    preview != null -> ReviewBackup(vm, preview)
                    else -> EditorFrame("Backup and restore", { goBack() }) {
                        vm.message?.let { BackupParagraph(it) }
                        SettingsRow("Create backup", !vm.busy, vm::create)
                        EditorRule()
                        SettingsRow("Restore backup", !vm.busy, vm::review)
                        EditorRule()
                        SettingsRow("How to transfer", !vm.busy) { vm.help = true }
                        BackupParagraph("Create replaces the local backup. Download it with Tool Manager to keep it safe. Files are unencrypted.")
                    }
                }
            }
        }
    }

    @Composable
    private fun ReviewBackup(vm: BackupViewModel, preview: RestorePreview) {
        EditorFrame("Review backup", { goBack() },
            saveLabel = if (vm.busy) "Restoring" else "Restore",
            saveEnabled = !vm.busy && preview.confirmed(vm.confirmation),
            save = vm::restore, secondaryLabel = "Cancel", secondaryAction = { goBack() }) {
            val date = Instant.ofEpochMilli(preview.incoming.createdAt).atZone(ZoneId.systemDefault())
            BackupParagraph("Created " + date.format(DateTimeFormatter.ofPattern("MMM d, yyyy HH:mm")))
            with(preview.incoming.data) {
                BackupParagraph("Workouts ${workouts.size} · Sessions ${sessions.size} · Logs ${workoutLogs.size}")
            }
            BackupParagraph("Replaces workouts, history and preferences. Save older safety and pending files first. A successful restore replaces them.")
            EditorField("Type RESTORE to confirm", vm.confirmation, "RESTORE", enabled = !vm.busy) {
                navigateTo(screenFactory = { TextEntryScreen(it, "Type RESTORE", vm.confirmation, true) },
                    resultCallback = { vm.setText(it) })
            }
        }
    }

    @Composable
    private fun BackupParagraph(text: String) = LightText(text, LightTextVariant.Paragraph)
}

internal class BackupViewModel(private val repository: BackupRepository) : LightViewModel<Unit>() {
    var busy by mutableStateOf(false)
        private set
    var help by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
        private set
    var preview by mutableStateOf<RestorePreview?>(null)
        private set
    var confirmation by mutableStateOf("")
        private set

    fun cancel(): Boolean {
        if (!help && preview == null) return false
        help = false
        preview = null
        confirmation = ""
        return true
    }

    fun setText(value: String) { if (!busy && preview != null) confirmation = value }

    fun create() = perform("Creating backup", "Could not verify backup. Check space and data size.") {
        message = when (repository.create()) {
            ExportResult.VERIFIED -> "Backup verified. Download soma-backup.json with Tool Manager."
            ExportResult.EXCEEDS_RESTORE_LIMIT ->
                "Backup saved. Keep a download. This version of Soma cannot restore a schedule or library this large."
        }
    }

    fun review() = perform("Checking backup", "Invalid or unsupported backup. Data unchanged.") {
        val result = repository.preview()
        if (result.current == result.incoming.data) message = "Backup already matches your data."
        else preview = result
    }

    fun restore() {
        val approved = preview ?: return
        if (!approved.confirmed(confirmation)) return
        perform("Restoring", "Restore failed. Review the file and available space. Data unchanged.") {
            val result = repository.restore(approved, confirmation)
            cancel()
            message = when (result) {
                SafetyResult.Saved -> "Backup restored. Previous data saved in before-restore.json."
                is SafetyResult.Pending -> "Backup restored. Download ${result.filename} for your previous data."
                SafetyResult.CleanupIncomplete -> "Backup restored. Use before-restore.json for your previous data. Some pending files remain."
            }
        }
    }

    private fun perform(progress: String, failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = progress
        viewModelScope.launch {
            try {
                action()
                if (message == progress) message = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cancel()
                message = when (e) {
                    is MissingUpload -> "Upload soma-backup.json with Tool Manager first."
                    is RestoreTooLarge -> "The backup or current data exceeds safe schedule or library limits. Data unchanged."
                    is BackupTooLarge -> "Backup limit exceeded (4 MiB or 20,000 rows). Data unchanged."
                    else -> failure
                }
            } finally {
                busy = false
            }
        }
    }
}
