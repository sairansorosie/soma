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

internal class RemoveSessionScreen(activity: SealedLightActivity,
    private val repository: SessionRepository, private val session: ScheduledSession,
    private val hasResults: Boolean = false) :
    LightScreen<Unit, RemoveSessionViewModel>(activity) {
    override val viewModelClass = RemoveSessionViewModel::class.java
    override fun createViewModel() = RemoveSessionViewModel(repository, session.id, hasResults)

    override fun goBack(result: Unit?) {
        if (result != null || !viewModel.saving) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.removed) { if (vm.removed) goBack(Unit) }
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)
                .padding(horizontal = 1f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                LightText("Remove from calendar?", LightTextVariant.Subheading, align = TextAlign.Center)
                Spacer(Modifier.height(1f.gridUnitsAsDp()))
                LightText(session.revision.title, LightTextVariant.Copy, align = TextAlign.Center)
                LightText(session.date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)),
                    LightTextVariant.Detail, align = TextAlign.Center, lighten = true)
                Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                LightText(if (hasResults) "This occurrence and its recorded results will be deleted. Your workout and other scheduled sessions are kept."
                    else "Only this occurrence will be removed. Your workout and other scheduled sessions are kept.",
                    LightTextVariant.Paragraph, align = TextAlign.Center)
                vm.error?.let {
                    Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                    LightText(it, LightTextVariant.Detail, align = TextAlign.Center)
                }
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                EditorAction("Cancel", !vm.saving && !vm.removed) { goBack() }
                EditorRule()
                EditorAction(if (vm.saving) "Removing" else "Remove", !vm.saving && !vm.removed, vm::remove)
            }
        }
    }
}

internal class RemoveSessionViewModel(private val repository: SessionRepository,
    private val id: String, private val hasResults: Boolean) : LightViewModel<Unit>() {
    var saving by mutableStateOf(false)
        private set
    var removed by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun remove() {
        if (saving || removed) return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                repository.remove(id, confirmedResultsDeletion = hasResults)
                removed = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Unable to remove this occurrence. Completed workouts are kept."
            } finally {
                saving = false
            }
        }
    }
}
