package com.sairansorosie.form.ui.workouts

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.ui.components.PrimaryTab
import com.thelightphone.sdk.LightViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

enum class LibraryPanel { NONE, SORT }

data class WorkoutsUiState(
    val sort: WorkoutSort = WorkoutSort.RECENT,
    val panel: LibraryPanel = LibraryPanel.NONE,
    val items: List<LibraryItem> = emptyList(),
    val loading: Boolean = true,
    val error: Boolean = false,
    val reviewFixtures: Boolean = false,
    val fixtureStatus: String = "QA fixtures only",
) {
    val visibleItems get() = LibraryQuery.apply(items, sort)
}

class WorkoutsViewModel(
    private val database: FormDatabase,
    private val reviewDatabase: (() -> FormDatabase)?,
    initialReviewFixtures: Boolean = false,
    private val onReviewFixturesChanged: (Boolean) -> Unit = {},
) : LightViewModel<PrimaryTab>() {
    var state by mutableStateOf(WorkoutsUiState(reviewFixtures = initialReviewFixtures))
        private set
    private var reviewDb: FormDatabase? = null
    private var observation: Job? = null
    var scrollIndex = 0
        private set
    var scrollOffset = 0
        private set

    fun rememberScroll(index: Int, offset: Int) {
        scrollIndex = index.coerceAtLeast(0)
        scrollOffset = offset.coerceAtLeast(0)
    }

    private fun activeDatabase(): FormDatabase = if (state.reviewFixtures) {
        reviewDb ?: requireNotNull(reviewDatabase).invoke().also { reviewDb = it }
    } else database

    internal fun activeRepository() = WorkoutRepository(activeDatabase())

    init { load() }

    fun load() {
        observation?.cancel()
        state = state.copy(loading = true, error = false)
        observation = viewModelScope.launch {
            try {
                val db = activeDatabase()
                if (state.reviewFixtures) {
                    val inserted = seedReviewFixtures(db)
                    state = state.copy(fixtureStatus = if (inserted) "QA fixtures created" else "QA fixtures restored")
                }
                WorkoutRepository(db).observeLibrary().collect { workouts ->
                    val items = LibraryQuery.items(workouts)
                    state = state.copy(
                        items = items,
                        loading = false,
                        error = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state = state.copy(loading = false, error = true)
            }
        }
    }

    fun openSort() { state = state.copy(panel = LibraryPanel.SORT) }
    fun sort(sort: WorkoutSort) {
        if (sort != state.sort) rememberScroll(0, 0)
        state = state.copy(sort = sort, panel = LibraryPanel.NONE)
    }
    fun closePanel() { state = state.copy(panel = LibraryPanel.NONE) }
    fun toggleReviewFixtures() {
        if (reviewDatabase == null) return
        rememberScroll(0, 0)
        state = WorkoutsUiState(reviewFixtures = !state.reviewFixtures)
        onReviewFixturesChanged(state.reviewFixtures)
        load()
    }

    override fun onBackPressed(): Boolean = when {
        state.panel != LibraryPanel.NONE -> { closePanel(); true }
        else -> false
    }

    override fun onCleared() {
        observation?.cancel()
        // The Weekly root owns and closes both database connections.
        super.onCleared()
    }
}
