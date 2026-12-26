package com.sairansorosie.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import com.sairansorosie.form.data.local.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.room.withTransaction

class HomeViewModel(
    private val database: FoundationDatabase
) : LightViewModel<Unit>() {

    private val dao = database.records()

    var record by mutableStateOf<FoundationRecord?>(null)
        private set

    var status by mutableStateOf("Reading database")
        private set

    var busy by mutableStateOf(false)
        private set

    init {
        read()
    }

    private fun execute(action: suspend () -> String) {
        if (busy) return
        busy = true

        viewModelScope.launch {
            try {
                val result = action()
                record = dao.read()
                status = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Failed: " + (e.message ?: "Database error")
            } finally {
                busy = false
            }
        }
    }

    fun read() = execute {
        "Read successful"
    }

    fun create() = execute {
        dao.insert(FoundationRecord(id = 1, value = 1))
        "Create successful"
    }

    fun update() = execute {
        check(dao.increment() == 1)
        "Update successful"
    }

    fun delete() = execute {
        check(dao.delete() == 1)
        "Delete successful"
    }

    private class ExpectedRollback : Exception()

    fun testRollback() = execute {
        val before = requireNotNull(dao.read())

        try {
            database.withTransaction {
                check(dao.increment() == 1)
                throw ExpectedRollback()
            }
        } catch (_: ExpectedRollback) {
            check(dao.read() == before)
        }

        "Rollback successful"
    }

    override fun onCleared() {
        database.close()
        super.onCleared()
    }
}

// Retained M0 fixture; no longer the initial screen.
class HomeScreen(activity: SealedLightActivity) :
    LightScreen<Unit, HomeViewModel>(activity) {

    override val viewModelClass = HomeViewModel::class.java

    override fun createViewModel() = HomeViewModel(
        lightContext.buildDatabase(
            FoundationDatabase::class.java,
            "form-foundation.db"
        ) {
            addMigrations(MIGRATION_1_2)
        }
    )

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()

        LightTheme(colors = colors) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LightThemeTokens.colors.background)
                    .padding(32.dp)
            ) {
                LightText(
                    text = "Soma",
                    variant = LightTextVariant.Heading
                )

                LightText(
                    text = "Database v2",
                    variant = LightTextVariant.Copy,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                LightText(
                    text = "Value: " + (
                        viewModel.record?.value?.toString() ?: "None"
                    ),
                    variant = LightTextVariant.Copy
                )

                LightText(
                    text = "Note: " + (viewModel.record?.note ?: "None"),
                    variant = LightTextVariant.Copy
                )

                LightText(
                    text = viewModel.status,
                    variant = LightTextVariant.Detail,
                    modifier = Modifier.padding(vertical = 12.dp)
                )

                if (!viewModel.busy) {
                    if (viewModel.record == null) {
                        TestAction("Create record") {
                            viewModel.create()
                        }
                    } else {
                        TestAction("Update record") {
                            viewModel.update()
                        }
                        TestAction("Test rollback") {
                            viewModel.testRollback()
                        }
                        TestAction("Delete record") {
                            viewModel.delete()
                        }
                    }
                    TestAction("Read database") {
                        viewModel.read()
                    }
                }
            }
        }
    }

    @Composable
    private fun TestAction(label: String, action: () -> Unit) {
        LightText(
            text = label,
            variant = LightTextVariant.Copy,
            modifier = Modifier
                .fillMaxWidth()
                .lightClickable { action() }
                .padding(vertical = 12.dp)
        )
    }
}
