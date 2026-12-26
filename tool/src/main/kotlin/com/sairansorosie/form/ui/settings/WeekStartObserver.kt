package com.sairansorosie.form.ui.settings

import com.sairansorosie.form.domain.session.WeekStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/** Called on the UI thread when a screen opens or reloads. */
internal class WeekStartObserver(
    private val preferences: Flow<WeekStart>,
    private val onValue: (WeekStart) -> Unit,
) {
    private var job: Job? = null

    fun ensureStarted(scope: CoroutineScope): Job {
        job?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            preferences.catch { cause ->
                if (cause is CancellationException || cause !is Exception) throw cause
                // Keep the initial or last observed value. The next load can resubscribe.
            }.collect(onValue)
        }.also { job = it }
    }
}
