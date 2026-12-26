package com.sairansorosie.form.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.SettingsRepository
import com.sairansorosie.form.data.backup.*
import com.sairansorosie.form.domain.session.WeekStart
import com.sairansorosie.form.domain.settings.DataAction
import com.sairansorosie.form.ui.editor.*
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class SettingsScreen(activity: SealedLightActivity, private val repository: SettingsRepository,
                              private val reviewMode: Boolean) : LightScreen<Unit, SettingsViewModel>(activity) {
    override val viewModelClass = SettingsViewModel::class.java
    override fun createViewModel() = SettingsViewModel(repository)

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            EditorFrame("Settings", { goBack() }, bodyGap = 0f) {
                LightText("Week starts on", LightTextVariant.Detail, lighten = true)
                SettingsRow(vm.weekStart?.let { if (it == WeekStart.SUNDAY) "Sunday" else "Monday" } ?: "Loading",
                    enabled = vm.weekStart != null) {
                    navigateTo(screenFactory = { WeekStartScreen(it, repository, requireNotNull(vm.weekStart)) })
                }
                EditorRule()
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                LightText("Data management", LightTextVariant.Detail, lighten = true)
                if (reviewMode) {
                    LightText("Exit QA mode before managing personal data.", LightTextVariant.Paragraph)
                } else {
                    SettingsRow("Backup and restore") {
                        val backups = BackupRepository(repository.database, SharedBackupFiles(lightContext.fileShare))
                        navigateTo(screenFactory = { BackupScreen(it, backups) })
                    }
                    EditorRule()
                    DataAction.entries.forEachIndexed { index, action ->
                        SettingsRow(action.label) {
                            navigateTo(screenFactory = { DataConfirmationScreen(it, repository, action) })
                        }
                        if (index < DataAction.entries.lastIndex) EditorRule()
                    }
                }
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                EditorRule()
                SettingsRow("About Soma") {
                    navigateTo(screenFactory = { AboutFormScreen(it) })
                }
                vm.error?.let { LightText(it, LightTextVariant.Detail) }
            }
        }
    }
}

internal class SettingsViewModel(repository: SettingsRepository) : LightViewModel<Unit>() {
    var weekStart by mutableStateOf<WeekStart?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    init {
        viewModelScope.launch {
            try { repository.weekStart.collect { weekStart = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "Unable to read preferences. Reopen Settings." }
        }
    }
}

@Composable
internal fun SettingsRow(label: String, enabled: Boolean = true, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = action)
        .padding(vertical = 0.75f.gridUnitsAsDp()), verticalAlignment = Alignment.CenterVertically) {
        LightText(label, LightTextVariant.Copy, Modifier.weight(1f), lighten = !enabled)
        LightIcon(LightIcons.ARROW_RIGHT, size = 0.85f)
    }
}

internal class WeekStartScreen(activity: SealedLightActivity, private val repository: SettingsRepository,
                               private val initial: WeekStart) : LightScreen<Unit, WeekStartViewModel>(activity) {
    override val viewModelClass = WeekStartViewModel::class.java
    override fun createViewModel() = WeekStartViewModel(repository)
    override fun goBack(result: Unit?) { if (!viewModel.busy) super.goBack(result) }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.finished, vm.busy) { if (vm.finished && !vm.busy) goBack(Unit) }
            EditorFrame("Week starts on", { goBack() }, bodyGap = 0f) {
                WeekStart.entries.forEach { day ->
                    val label = if (day == WeekStart.SUNDAY) "Sunday" else "Monday"
                    LightText(label, LightTextVariant.Copy, Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .lightClickable(enabled = !vm.busy && !vm.finished, role = Role.Button) { vm.save(day) }
                        .padding(vertical = 0.75f.gridUnitsAsDp()), underline = day == initial)
                }
                vm.error?.let { LightText(it, LightTextVariant.Detail) }
            }
        }
    }
}

internal class WeekStartViewModel(private val repository: SettingsRepository) : LightViewModel<Unit>() {
    var busy by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    fun save(day: WeekStart) {
        if (busy || finished) return
        busy = true
        error = null
        viewModelScope.launch {
            try { repository.setWeekStart(day); finished = true }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "Unable to save preference. Try again." }
            finally { busy = false }
        }
    }
}

internal class DataConfirmationScreen(activity: SealedLightActivity, private val repository: SettingsRepository,
                                      private val action: DataAction) : LightScreen<Unit, DataConfirmationViewModel>(activity) {
    override val viewModelClass = DataConfirmationViewModel::class.java
    override fun createViewModel() = DataConfirmationViewModel(repository, action, SharedBackupFiles(lightContext.fileShare))
    override fun goBack(result: Unit?) { if (!viewModel.busy) super.goBack(result) }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.finished, vm.busy) { if (vm.finished && !vm.busy) goBack(Unit) }
            if (vm.cleanupPending) {
                EditorFrame("Reset complete", { goBack() },
                    saveLabel = if (vm.busy) "Retrying" else "Retry cleanup",
                    saveEnabled = !vm.busy, save = vm::confirm,
                    secondaryLabel = "Close", secondaryAction = { goBack() }) {
                    LightText("Records and preferences were reset. These local files remain.", LightTextVariant.Paragraph)
                    vm.remaining.forEach { LightText(it, LightTextVariant.Detail) }
                    LightText("Retry deletes only these files.", LightTextVariant.Paragraph)
                }
                return@LightTheme
            }
            EditorFrame(action.label, { goBack() },
                saveLabel = if (vm.busy) "Deleting" else action.label,
                saveEnabled = action.matches(vm.confirmation) && !vm.busy && !vm.finished,
                save = vm::confirm, secondaryLabel = "Cancel", secondaryAction = { goBack() },
                footerMessage = vm.error, bodyGap = 0.75f) {
                LightText(action.warning, LightTextVariant.Paragraph)
                LightText(if (action == DataAction.RESET)
                    "Soma’s local backup, safety copies and restore file will also be deleted. Downloaded copies remain."
                else "Backup files will be kept.", LightTextVariant.Paragraph)
                LightText("This cannot be undone.", LightTextVariant.Paragraph)
                Spacer(Modifier.height(0.75f.gridUnitsAsDp()))
                EditorField("Type ${action.word} to confirm", vm.confirmation, action.word,
                    enabled = !vm.busy && !vm.finished) {
                    navigateTo(screenFactory = { TextEntryScreen(it, "Type ${action.word}", vm.confirmation, true) },
                        resultCallback = { vm.setText(it) })
                }
            }
        }
    }
}

internal class DataConfirmationViewModel(private val repository: SettingsRepository,
                                         private val action: DataAction,
                                         private val files: BackupFiles) : LightViewModel<Unit>() {
    var confirmation by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var remaining by mutableStateOf<Set<String>>(emptySet())
        private set
    val cleanupPending get() = remaining.isNotEmpty()

    fun setText(value: String) { if (!busy && !finished) confirmation = value }
    fun confirm() {
        if (busy || finished || (!cleanupPending && !action.matches(confirmation))) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                remaining = if (cleanupPending) repository.retryCleanup(files, remaining)
                    else repository.delete(action, confirmation, files)
                confirmation = ""
                finished = !cleanupPending
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "Unable to delete data. Try again." }
            finally { busy = false }
        }
    }
}

internal class AboutFormScreen(activity: SealedLightActivity) : SimpleLightScreen<Unit>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            EditorFrame("About Soma", { goBack() }, bodyGap = 0.75f) {
                LightText("Soma", LightTextVariant.Heading)
                LightText("Version " + com.sairansorosie.soma.BuildConfig.VERSION_NAME, LightTextVariant.Detail, lighten = true)
                LightText("An offline workout planner and log for Light Phone.", LightTextVariant.Paragraph)
                LightText("Source", LightTextVariant.Detail, lighten = true)
                LightText("github.com/sairansorosie/soma", LightTextVariant.Paragraph)
                LightText("Built with the Light SDK.", LightTextVariant.Detail, lighten = true)
            }
        }
    }
}
