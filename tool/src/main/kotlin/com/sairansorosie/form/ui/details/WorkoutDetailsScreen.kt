package com.sairansorosie.form.ui.details

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.data.repository.SessionRepository
import com.sairansorosie.form.domain.session.ScheduledSession
import com.sairansorosie.form.domain.session.SessionStatus
import com.sairansorosie.form.domain.session.RevisionBinding
import com.sairansorosie.form.domain.session.canCompleteSession
import com.sairansorosie.form.domain.session.WorkoutResults
import com.sairansorosie.form.domain.measurement.*
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.ui.components.ActivityIcon
import com.sairansorosie.form.ui.components.SessionIndicator
import com.sairansorosie.form.ui.editor.*
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Committed prescription; editing returns to this screen and reloads the saved revision. */
internal class WorkoutDetailsScreen(activity: SealedLightActivity, private val repository: WorkoutRepository,
                                    private val id: String, private val sessions: SessionRepository? = null,
                                    sessionId: String? = null) : SimpleLightScreen<Unit>(activity) {
    // Screen instance survives SDK navigation; composition-local state does not.
    private var displayedId by mutableStateOf(id)
    private var displayedSessionId by mutableStateOf(sessionId)
    private var reloadVersion by mutableIntStateOf(0)
    private var addedDate by mutableStateOf<LocalDate?>(null)

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            var workout by remember { mutableStateOf<Workout?>(null) }
            var session by remember { mutableStateOf<ScheduledSession?>(null) }
            var results by remember { mutableStateOf<WorkoutResults?>(null) }
            var resultsError by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(true) }
            var error by remember { mutableStateOf(false) }
            var completing by remember { mutableStateOf(false) }
            var completionError by remember { mutableStateOf<String?>(null) }
            val scope = rememberCoroutineScope()
            LaunchedEffect(displayedId, displayedSessionId, reloadVersion) {
                loading = true
                error = false
                completionError = null
                results = null
                resultsError = false
                try {
                    val occurrenceId = displayedSessionId
                    session = occurrenceId?.let { requireNotNull(sessions).find(it) }
                    workout = repository.find(session?.revision?.workoutId ?: displayedId)
                    error = if (occurrenceId != null) session == null else workout == null
                    if (session != null && occurrenceId != null) {
                        try {
                            results = requireNotNull(sessions).results(occurrenceId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            resultsError = true
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    error = true
                } finally { loading = false }
            }
            // A scheduled occurrence must show its own prescription, never a newer library revision.
            val revision = if (displayedSessionId != null) session?.revision else workout?.revision
            val options = workoutOptions(session != null, workout != null, session?.completedAt != null,
                results?.isEmpty() == false, !resultsError)
            val canComplete = !loading && !error && session?.let {
                canCompleteSession(it.date, it.completedAt, LocalDate.now())
            } == true
            val canEditResults = !loading && !error && !resultsError && session?.completedAt != null
            val footer = when {
                canComplete -> if (completing) "Completing" else "Complete workout"
                canEditResults -> if (results?.isEmpty() != false) "Add results" else "Edit results"
                else -> null
            }
            EditorFrame("", { if (!completing) goBack() },
                saveLabel = footer,
                saveEnabled = !completing,
                footerMessage = completionError,
                save = {
                    val occurrence = session
                    if (!completing && canEditResults && occurrence != null) {
                        navigateTo(screenFactory = { WorkoutLogScreen(it, requireNotNull(sessions), occurrence,
                            if (results?.isEmpty() != false) LogEntry.ADD else LogEntry.EDIT) },
                            resultCallback = { reloadVersion++ })
                    } else if (!completing && occurrence != null &&
                        canCompleteSession(occurrence.date, occurrence.completedAt, LocalDate.now())) {
                        completing = true
                        completionError = null
                        scope.launch {
                            try {
                                val repo = requireNotNull(sessions)
                                val completed = repo.complete(occurrence.id)
                                session = completed
                                navigateTo(screenFactory = { WorkoutLogScreen(it, repo, completed, LogEntry.COMPLETION) },
                                    resultCallback = { reloadVersion++ })
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                completionError = "Unable to complete workout. Try again."
                            } finally {
                                completing = false
                            }
                        }
                    }
                },
                trailing = if (!loading && !error && !completing && revision != null && options.isNotEmpty())
                LightBarButton.Icon(verticalOptionsPainter(), contentDescription = if (session != null) "Session options" else "Workout options", onClick = {
                    val saved = workout
                    val occurrence = session
                    val shown = requireNotNull(revision)
                    navigateTo(screenFactory = { activity -> WorkoutOptionsScreen(activity, shown.title, options, scheduled = occurrence != null) },
                        resultCallback = { action ->
                            when (action) {
                                WorkoutOption.EDIT -> {
                                    if (occurrence == null) {
                                        val active = requireNotNull(saved)
                                        navigateTo(screenFactory = { activity ->
                                            CreateWorkoutScreen(activity, repository, active.revision.activity, emptyList(), active)
                                        }, resultCallback = { reloadVersion++ })
                                    } else {
                                        navigateTo(screenFactory = { activity ->
                                            CreateWorkoutScreen(activity, repository, occurrence.revision.activity,
                                                emptyList(), occurrence = occurrence)
                                        }, resultCallback = { reloadVersion++ })
                                    }
                                }
                                WorkoutOption.DUPLICATE -> navigateTo(screenFactory = { activity ->
                                    CreateWorkoutScreen(activity, repository, shown.activity,
                                        emptyList(), duplicateFrom = shown)
                                }, resultCallback = { newId ->
                                    addedDate = null
                                    displayedSessionId = null
                                    displayedId = newId
                                    reloadVersion++
                                })
                                WorkoutOption.ADD_TO_CALENDAR -> navigateTo(screenFactory = { activity ->
                                    ScheduleWorkoutScreen(activity, repository, requireNotNull(saved).id)
                                }, resultCallback = { date -> addedDate = date })
                                WorkoutOption.REMOVE_FROM_CALENDAR -> navigateTo(screenFactory = { activity ->
                                    RemoveSessionScreen(activity, requireNotNull(sessions), requireNotNull(occurrence), results?.isEmpty() == false)
                                }, resultCallback = { goBack() })
                                WorkoutOption.UNDO_COMPLETION, WorkoutOption.DELETE_RESULTS ->
                                    navigateTo(screenFactory = { activity ->
                                        SessionActionScreen(activity, requireNotNull(sessions), requireNotNull(occurrence),
                                            action == WorkoutOption.DELETE_RESULTS)
                                    }, resultCallback = { reloadVersion++ })
                                WorkoutOption.DELETE -> navigateTo(screenFactory = { activity ->
                                    DeleteWorkoutScreen(activity, repository, requireNotNull(saved))
                                }, resultCallback = { goBack() })
                            }
                        })
                }) else null) {
                when {
                    loading -> LightText("Loading workout", LightTextVariant.Detail, lighten = true)
                    error -> {
                        LightText("Unable to read workout", LightTextVariant.Paragraph)
                        EditorAction("Retry") { reloadVersion++ }
                    }
                    else -> revision?.let { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                                ActivityIcon(r.activity, size = 16.dp)
                                LightText(r.title, LightTextVariant.Heading, Modifier.weight(1f))
                            }
                            session?.let { occurrence ->
                                val status = when (occurrence.status(LocalDate.now())) {
                                    SessionStatus.COMPLETED -> "Completed"
                                    SessionStatus.MISSED -> "Missed"
                                    SessionStatus.UPCOMING -> "Upcoming"
                                }
                                val dateText = occurrence.date.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH))
                                if (occurrence.completedAt != null) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                                        LightText(dateText, LightTextVariant.Detail, Modifier.weight(1f), lighten = true)
                                        Row(verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
                                            SessionIndicator(SessionStatus.COMPLETED, occurrence.date < LocalDate.now(), 14.dp)
                                            LightText(status, LightTextVariant.Detail, lighten = true)
                                        }
                                    }
                                } else {
                                    LightText(dateText, LightTextVariant.Detail, lighten = true)
                                    LightText(status, LightTextVariant.Detail, lighten = true)
                                }
                            }
                        }
                        addedDate?.let { date ->
                            LightText("Added to calendar: " + date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)),
                                LightTextVariant.Detail)
                        }
                        val showResults = session?.completedAt != null && results?.isEmpty() == false && !resultsError
                        if (showResults) EditorRule()
                        if (session != null) {
                            if (resultsError) {
                                LightText("Unable to read results", LightTextVariant.Detail)
                                EditorAction("Retry") { reloadVersion++ }
                            } else if (session?.completedAt != null) {
                                results?.let { WorkoutResultsContent(it, r.activity) }
                            }
                        }
                        if (session?.completedAt != null) {
                            EditorRule()
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .lightClickable(role = Role.Button, onClickLabel = "Workout steps") {
                                    navigateTo(screenFactory = { WorkoutStepsScreen(it, r) })
                                },
                                verticalAlignment = Alignment.CenterVertically) {
                                LightText("Workout steps", LightTextVariant.Paragraph, Modifier.weight(1f))
                                Box(Modifier.graphicsLayer { rotationZ = 180f }) { LightIcon(LightIcons.BACK, size = 0.85f) }
                            }
                        } else {
                            WorkoutPrescription(r)
                        }
                    }
                }
            }
        }
    }
}

/** Read-only view of the occurrence's frozen prescription. */
internal class WorkoutStepsScreen(activity: SealedLightActivity, private val revision: WorkoutRevision) :
    SimpleLightScreen<Unit>(activity) {
    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            EditorFrame("Workout steps", { goBack() }) {
                LightText(revision.title, LightTextVariant.Heading)
                WorkoutPrescription(revision, showHeading = false)
            }
        }
    }
}

/** Shared prescription content for both library definitions and scheduled occurrences. */
@Composable
private fun WorkoutPrescription(revision: WorkoutRevision, showHeading: Boolean = true) {
    Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
    if (showHeading) LightText("Steps", LightTextVariant.Paragraph)
    if (revision.sections.isEmpty()) {
        LightText("No steps added", LightTextVariant.Detail, lighten = true)
    } else {
        revision.sections.forEachIndexed { index, section ->
            val metadata = MeasurementFormatter.stepLabel(section, revision.activity, MeasurementSystem.IMPERIAL)
            Column(verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
                LightText(section.title, LightTextVariant.Copy)
                if (metadata.isNotEmpty()) LightText(metadata, LightTextVariant.Detail, lighten = true)
                if (section.instructions.isNotEmpty()) LightText(section.instructions, LightTextVariant.Paragraph)
            }
            if (index < revision.sections.lastIndex) EditorRule()
        }
    }
}

/** Match the SDK ellipsis proportions, rotated vertically, with native theme contrast. */
@Composable
private fun verticalOptionsPainter(): Painter {
    val color = LightThemeTokens.colors.content
    return remember(color) {
        object : Painter() {
            override val intrinsicSize = Size(26f, 26f)
            override fun DrawScope.onDraw() {
                val unit = size.minDimension / 26f * 0.72f
                for (position in listOf(-9.5f, 0f, 9.5f)) {
                    drawCircle(color, radius = 2.8f * unit,
                        center = Offset(size.width / 2f, size.height / 2f + position * unit))
                }
            }
        }
    }
}
