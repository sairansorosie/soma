package com.sairansorosie.form.data.repository

import androidx.room.withTransaction
import com.sairansorosie.form.data.backup.*
import com.sairansorosie.form.data.local.FormDatabase
import com.sairansorosie.form.data.local.FormPreference
import com.sairansorosie.form.domain.session.WeekStart
import com.sairansorosie.form.domain.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class SettingsRepository(internal val database: FormDatabase) {
    val weekStart = database.preferences().observe("week_start").map { stored ->
        WeekStart.entries.firstOrNull { it.name == stored } ?: WeekStart.SUNDAY
    }

    suspend fun setWeekStart(value: WeekStart) {
        database.preferences().save(FormPreference("week_start", value.name))
    }

    internal suspend fun delete(action: DataAction, confirmation: String, files: BackupFiles): Set<String> {
        require(action.matches(confirmation)) { "Incorrect confirmation" }
        return backupLock.withLock {
            val paths = if (action == DataAction.RESET) {
                withContext(Dispatchers.IO) { files.resetPaths() }
            } else emptySet()
            database.withTransaction { database.clearData(action) }
            if (paths.isEmpty()) emptySet()
            else withContext(Dispatchers.IO + NonCancellable) { files.cleanup(paths) }
        }
    }

    internal suspend fun retryCleanup(files: BackupFiles, paths: Set<String>) =
        withContext(Dispatchers.IO) { backupLock.withLock { files.cleanup(paths) } }
}

internal suspend fun FormDatabase.clearData(action: DataAction) {
    logs().removeAll()
    if (action != DataAction.LOGS) {
        sessions().removeAll()
        val workouts = workouts()
        workouts.removeAllSections()
        // The current-revision foreign key is deferred until transaction commit.
        workouts.removeAllRevisions()
        workouts.removeAllWorkouts()
    }
    if (action == DataAction.RESET) preferences().clear()
}
