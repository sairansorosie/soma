package com.sairansorosie.form.ui.details

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.domain.model.Workout
import com.sairansorosie.form.ui.editor.EditorAction
import com.sairansorosie.form.ui.editor.EditorRule
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.LightViewModel
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class DeleteWorkoutScreen(activity: SealedLightActivity,
    private val repository: WorkoutRepository, private val workout: Workout) :
    LightScreen<Unit, DeleteWorkoutViewModel>(activity) {
    override val viewModelClass = DeleteWorkoutViewModel::class.java
    override fun createViewModel() = DeleteWorkoutViewModel(repository, workout)

    override fun goBack(result: Unit?) {
        if (result != null || !viewModel.saving) super.goBack(result)
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            LaunchedEffect(vm.deleted) { if (vm.deleted) goBack(Unit) }
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)
                .padding(horizontal = 1f.gridUnitsAsDp()),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                LightText("Delete workout?", LightTextVariant.Subheading, align = TextAlign.Center)
                Spacer(Modifier.height(1f.gridUnitsAsDp()))
                LightText(workout.revision.title, LightTextVariant.Copy, align = TextAlign.Center)
                Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                LightText("This removes the workout from your library. Scheduled workouts and history are kept.",
                    LightTextVariant.Paragraph, align = TextAlign.Center)
                vm.error?.let {
                    Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
                    LightText(it, LightTextVariant.Detail, align = TextAlign.Center)
                }
                Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
                EditorAction("Cancel", !vm.saving && !vm.deleted) { goBack() }
                EditorRule()
                EditorAction(if (vm.saving) "Deleting" else "Delete", !vm.saving && !vm.deleted, vm::delete)
            }
        }
    }
}

internal class DeleteWorkoutViewModel(private val repository: WorkoutRepository,
    private val workout: Workout) : LightViewModel<Unit>() {
    var saving by mutableStateOf(false)
        private set
    var deleted by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun delete() {
        if (saving || deleted) return
        saving = true
        error = null
        viewModelScope.launch {
            try {
                repository.archive(workout.id, workout.revision.id, System.currentTimeMillis())
                deleted = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = "Unable to delete workout. Retry or reopen the workout."
            } finally {
                saving = false
            }
        }
    }
}
