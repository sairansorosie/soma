package com.sairansorosie.form.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.domain.session.ScheduledSession
import com.sairansorosie.form.ui.editor.EditorAction
import com.sairansorosie.form.ui.editor.EditorRule
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class SessionActionScreen(activity: SealedLightActivity,
    private val repository: SessionRepository, private val session: ScheduledSession,
    private val deleteResults: Boolean) : LightScreen<Unit, SessionActionViewModel>(activity) {
    override val viewModelClass = SessionActionViewModel::class.java
    override fun createViewModel() = SessionActionViewModel(repository, session.id, deleteResults)

    override fun goBack(result: Unit?) {
        if (!viewModel.saving) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.finished, vm.saving) { if (vm.finished && !vm.saving) goBack(Unit) }
            val action = if (deleteResults) "Delete results" else "Undo completion"
            Column(Modifier.fillMaxSize().background(colors.background)
                .padding(horizontal = 1f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                LightText("$action?", LightTextVariant.Subheading, align = TextAlign.Center)
                Spacer(Modifier.height(1f.gridUnitsAsDp()))
                LightText(session.revision.title, LightTextVariant.Copy, align = TextAlign.Center)
                LightText(session.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)),
                    LightTextVariant.Detail, align = TextAlign.Center, lighten = true)
                Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                LightText(
                    if (deleteResults) "Your recorded results and notes will be deleted. Your workout will remain scheduled and its completion status will not change."
                    else "Your workout will be marked incomplete. Any recorded results and notes will be permanently deleted. Your scheduled workout and original steps will be kept.",
                    LightTextVariant.Paragraph, align = TextAlign.Center)
                vm.error?.let { LightText(it, LightTextVariant.Detail, align = TextAlign.Center) }
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                EditorAction("Cancel", !vm.saving && !vm.finished) { goBack() }
                EditorRule()
                EditorAction(if (vm.saving) "Saving" else action, !vm.saving && !vm.finished, vm::confirm)
            }
        }
    }
}

internal class SessionActionViewModel(private val repository: SessionRepository,
    private val id: String, private val deleteResults: Boolean) : LightViewModel<Unit>() {
    var saving by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun confirm() {
        if (saving || finished) return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                if (deleteResults) repository.deleteResults(id) else repository.undoCompletion(id)
                finished = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Unable to save changes. Try again."
            } finally { saving = false }
        }
    }
}
