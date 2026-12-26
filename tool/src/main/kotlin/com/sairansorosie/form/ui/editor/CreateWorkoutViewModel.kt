package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.*
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.data.repository.UpcomingWorkoutConfirmationRequired
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.session.ScheduledSession
import com.thelightphone.sdk.LightViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.UUID
import java.time.LocalDate

internal class CreateWorkoutViewModel(private val repository: WorkoutRepository, initialActivity: ActivityType, existingTitles: Collection<String>, private val existing: Workout? = null, duplicateFrom: WorkoutRevision? = null, private val occurrence: ScheduledSession? = null) : LightViewModel<String>() {
    private val creationId = UUID.randomUUID().toString()
    private var createdAt: Long? = null
    val scroll = ScrollState(0)
    private val initial = occurrence?.revision?.asDraft() ?: existing?.revision?.asDraft()
        ?: duplicateFrom?.duplicateDraft { UUID.randomUUID().toString() }
        ?: WorkoutTemplate.create(initialActivity, existingTitles) { UUID.randomUUID().toString() }
    var draft by mutableStateOf(initial)
        private set
    var attempted by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var savedId by mutableStateOf<String?>(null)
        private set
    var saveError by mutableStateOf<String?>(null)
        private set
    var confirmUpcoming by mutableStateOf(false)
        private set
    fun cancelUpcomingConfirmation() { confirmUpcoming = false }
    var discard by mutableStateOf(false)
    var reorderId by mutableStateOf<String?>(null)
    var reordering by mutableStateOf(false)
    var stepMenuId by mutableStateOf<String?>(null)
    var removeId by mutableStateOf<String?>(null)

    val dirty get() = (existing == null && occurrence == null) || draft != initial

    fun update(next: WorkoutDraft) {
        if (saving || savedId != null) return
        draft = next
        saveError = null
    }

    fun move(id: String, direction: Int) {
        val index = draft.sections.indexOfFirst { it.id == id }
        if (index >= 0) update(draft.moveSection(id, index + direction))
    }

    fun save() = saveInternal(false)

    fun saveConfirmed() {
        if (!confirmUpcoming) return
        confirmUpcoming = false
        saveInternal(true)
    }

    private fun saveInternal(confirmed: Boolean) {
        if (saving || savedId != null || confirmUpcoming) return
        attempted = true
        if (!draft.errors().valid) return
        val snapshot = draft
        val time = createdAt ?: System.currentTimeMillis().also { createdAt = it }
        saving = true
        saveError = null
        viewModelScope.launch {
            try {
                savedId = when {
                    occurrence != null -> repository.editOccurrence(occurrence.id, occurrence.revision.id, creationId, snapshot, time)
                    existing != null -> repository.edit(existing.id, existing.revision.id, creationId, snapshot, time, LocalDate.now(), confirmed)
                    else -> repository.create(creationId, snapshot, time)
                }
            } catch (_: UpcomingWorkoutConfirmationRequired) {
                confirmUpcoming = true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Retry with the same creation identity, even if commit status is ambiguous.
                saveError = "Unable to save workout. Retry, or reopen the workout."
            } finally {
                saving = false
            }
        }
    }
}
