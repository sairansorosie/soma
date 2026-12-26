package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlinx.coroutines.isActive
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.data.repository.WorkoutRepository
import com.sairansorosie.form.ui.components.ActivityIcon
import com.sairansorosie.form.domain.measurement.*
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.domain.session.ScheduledSession
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.launch
import java.util.UUID

internal class CreateWorkoutScreen(activity: SealedLightActivity, private val repository: WorkoutRepository, private val initialActivity: ActivityType, private val existingTitles: Collection<String>, private val existing: Workout? = null, private val duplicateFrom: WorkoutRevision? = null, private val occurrence: ScheduledSession? = null) :
    LightScreen<String, CreateWorkoutViewModel>(activity) {
    override val viewModelClass = CreateWorkoutViewModel::class.java
    override fun createViewModel() = CreateWorkoutViewModel(repository, initialActivity, existingTitles, existing, duplicateFrom, occurrence)

    override fun goBack(result: String?) {
        val vm = viewModel
        when {
            result != null -> super.goBack(result)
            vm.saving || vm.savedId != null -> Unit
            vm.confirmUpcoming -> vm.cancelUpcomingConfirmation()
            vm.removeId != null -> vm.removeId = null
            vm.stepMenuId != null -> vm.stepMenuId = null
            vm.reorderId != null -> vm.reorderId = null
            vm.reordering -> vm.reordering = false
            vm.discard -> vm.discard = false
            vm.dirty -> vm.discard = true
            else -> super.goBack(null)
        }
    }

    private fun discard() = super.goBack(null)

    private fun title() = navigateTo(
        screenFactory = { TextEntryScreen(it, "Title", viewModel.draft.title, singleLine = true) },
        resultCallback = { viewModel.update(viewModel.draft.copy(title = it)) },
    )

    private fun section(existing: Section?) {
        val draft = viewModel.draft
        val initial = existing ?: Section(UUID.randomUUID().toString(), draft.sections.size, WorkoutTemplate.nextStepTitle(draft.sections), null, null, "", targetType = StepTargetType.NONE)
        navigateTo(screenFactory = { SectionEditorScreen(it, initial, existing == null, requireNotNull(draft.activity)) },
            resultCallback = { result ->
                val current = viewModel.draft
                viewModel.update(when (result) {
                    is SectionResult.Saved -> current.putSection(result.section)
                    is SectionResult.Removed -> current.removeSection(result.id)
                })
            })
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            val vm = viewModel
            val draft = vm.draft
            LaunchedEffect(vm.savedId) { vm.savedId?.let { goBack(it) } }
            when {
                vm.confirmUpcoming -> EditorConfirmation("Update scheduled workouts?",
                    "These changes will also apply to all upcoming workouts already scheduled in your calendar, including individually edited workouts. Past and completed workouts will not be affected.",
                    "Cancel", "Save changes", vm::cancelUpcomingConfirmation, vm::saveConfirmed)
                vm.discard -> EditorConfirmation("Discard workout?", "Unsaved changes will be lost.",
                    "Continue editing", "Discard", { vm.discard = false }, ::discard)
                vm.removeId != null -> EditorConfirmation("Remove step?", "Remove this step from the workout?",
                    "Cancel", "Remove", { vm.removeId = null }, {
                        vm.removeId?.let { vm.update(vm.draft.removeSection(it)) }
                        vm.removeId = null
                    })
                vm.reorderId != null -> {
                    val id = requireNotNull(vm.reorderId)
                    val index = draft.sections.indexOfFirst { it.id == id }
                    EditorFrame("Move step", { vm.reorderId = null }) {
                        LightText(draft.sections.getOrNull(index)?.title.orEmpty(), LightTextVariant.Copy)
                        LightText("Position " + (index + 1) + " of " + draft.sections.size, LightTextVariant.Detail, lighten = true)
                        EditorAction("Move up", index > 0) { vm.move(id, -1) }
                        EditorAction("Move down", index >= 0 && index < draft.sections.lastIndex) { vm.move(id, 1) }
                        EditorAction("Done") { vm.reorderId = null }
                    }
                }
                else -> {
                    val errors = if (vm.attempted) draft.errors() else DraftErrors()
                    val scope = rememberCoroutineScope()
                    val type = requireNotNull(draft.activity)
                    val enabled = !vm.saving && !vm.reordering
                    var viewport by remember { mutableStateOf(Rect.Zero) }
                    val drag = remember { StepDragState() }
                    val edge = with(LocalDensity.current) { 48.dp.toPx() }
                    val maxScroll = with(LocalDensity.current) { 12.dp.toPx() }
                    LaunchedEffect(vm.reordering) { if (!vm.reordering) drag.clear() }
                    LaunchedEffect(drag.activeId, drag.settling) {
                        if (drag.activeId == null || drag.settling) return@LaunchedEffect
                        while (isActive) {
                            withFrameNanos { }
                            val speed = drag.edgeSpeed(viewport.top, viewport.bottom, edge, maxScroll)
                            if (speed != 0f) drag.addScroll(vm.scroll.scrollBy(speed))
                        }
                    }
                    EditorFrame(when { occurrence != null -> "Edit session"; existing != null -> "Edit workout"; duplicateFrom != null -> "Duplicate workout"; else -> "New workout" }, { goBack() }, scroll = vm.scroll,
                        saveLabel = "Add a step", footerIcon = LightIcons.ADD, saveEnabled = enabled && vm.savedId == null,
                        footerMessage = vm.saveError, save = { section(null) },
                        trailing = LightBarButton.Text(
                            text = if (vm.saving) "Saving" else "Save",
                            enabled = enabled && vm.savedId == null,
                            onClick = {
                                vm.save()
                                if (!draft.errors().valid) scope.launch { vm.scroll.animateScrollTo(0) }
                            },
                        ), bodyGap = 0f, viewportModifier = Modifier.onGloballyPositioned { viewport = it.boundsInRoot() }) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                            ActivityIcon(type, size = 14.dp, decorative = true)
                            LightText(type.label, LightTextVariant.Detail, lighten = true)
                        }
                        Spacer(Modifier.height(0.25f.gridUnitsAsDp()))
                        EditorField("", draft.title, "Workout title", error = errors.title, enabled = enabled, onClick = ::title)
                        // Reorder's 48 dp row already contributes vertical whitespace.
                        errors.measurements?.let { LightText(it, LightTextVariant.Detail) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            LightText("Steps", LightTextVariant.Paragraph, Modifier.weight(1f))
                            if (draft.sections.size >= 2) {
                                Box(Modifier.heightIn(min = 48.dp)
                                    .lightClickable(enabled = !vm.saving && drag.activeId == null, role = Role.Button, onClickLabel = if (vm.reordering) "Done reordering" else "Reorder") {
                                        vm.reordering = !vm.reordering
                                        vm.stepMenuId = null
                                    }, contentAlignment = Alignment.Center) {
                                    LightText(if (vm.reordering) "Done" else "Reorder", LightTextVariant.Fine)
                                }
                            }
                        }
                        if (draft.sections.isNotEmpty()) {
                            Column {
                                draft.sections.forEachIndexed { index, item ->
                                    key(item.id, drag.generation) {
                                        val active = drag.activeId == item.id
                                        val offset by animateFloatAsState(
                                            targetValue = drag.offsetFor(index),
                                            animationSpec = tween(180),
                                            label = "Step displacement",
                                        )
                                        val colors = LightThemeTokens.colors
                                        Column(Modifier.fillMaxWidth()
                                            .onSizeChanged { drag.heights[item.id] = it.height.toFloat() }
                                            .zIndex(if (active) 1f else 0f)
                                            .graphicsLayer { translationY = if (active) drag.displacement else offset }
                                            .background(if (active) colors.contentSecondary.copy(alpha = 0.18f) else colors.background)) {
                                        StepSummary(item, type, index, draft.sections.lastIndex, !vm.saving, vm.reordering,
                                            menuOpen = vm.stepMenuId == item.id,
                                            edit = { section(item) }, options = { if (drag.activeId == null) vm.reorderId = item.id },
                                            openMenu = { vm.stepMenuId = item.id }, closeMenu = { vm.stepMenuId = null },
                                            duplicate = {
                                                vm.stepMenuId = null
                                                vm.update(vm.draft.duplicateSection(item.id, UUID.randomUUID().toString()))
                                            }, remove = { vm.stepMenuId = null; vm.removeId = item.id },
                                            move = { if (drag.activeId == null) vm.move(item.id, it) },
                                            dragEnabled = drag.activeId == null || active,
                                            startDrag = { y -> drag.start(item.id, draft.sections.map { it.id }, y) },
                                            dragBy = { if (drag.activeId == item.id && !drag.settling) drag.dragBy(it) },
                                            endDrag = {
                                                if (drag.activeId == item.id && !drag.settling) {
                                                    drag.settling = true
                                                    scope.launch {
                                                        val destination = drag.targetIndex
                                                        Animatable(drag.displacement).animateTo(drag.destinationOffset(), tween(180)) {
                                                            drag.displacement = value
                                                        }
                                                        if (vm.reordering && drag.activeId == item.id) {
                                                            vm.update(vm.draft.moveSection(item.id, destination))
                                                        }
                                                        drag.clear()
                                                    }
                                                }
                                            })
                                        if (index < draft.sections.lastIndex) EditorRule()
                                        }
                                    }
                                }
                            }
                        }
                        errors.sections?.let { LightText(it, LightTextVariant.Detail) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepSummary(section: Section, activity: ActivityType, index: Int, last: Int,
                        enabled: Boolean, reordering: Boolean, menuOpen: Boolean,
                        edit: () -> Unit, options: () -> Unit, openMenu: () -> Unit, closeMenu: () -> Unit,
                        duplicate: () -> Unit, remove: () -> Unit, move: (Int) -> Unit,
                        dragEnabled: Boolean, startDrag: (Float) -> Unit,
                        dragBy: (Float) -> Unit, endDrag: () -> Unit) {
    val startLatest by rememberUpdatedState(startDrag)
    val dragLatest by rememberUpdatedState(dragBy)
    val endLatest by rememberUpdatedState(endDrag)
    var handleTop by remember { mutableFloatStateOf(0f) }
    val metadata = MeasurementFormatter.stepLabel(section, activity, MeasurementSystem.IMPERIAL)
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically) {
        LightText((index + 1).toString(), LightTextVariant.Detail, Modifier.width(1.25f.gridUnitsAsDp()), lighten = true)
        Column(Modifier.weight(1f).heightIn(min = 48.dp).padding(vertical = 0.75f.gridUnitsAsDp())
            .then(if (!reordering) Modifier.lightClickable(enabled = enabled, role = Role.Button,
                onClickLabel = "Edit step", onClick = edit) else Modifier),
            verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp(), Alignment.CenterVertically)) {
            LightText(section.title, LightTextVariant.Paragraph)
            if (metadata.isNotEmpty()) LightText(metadata, LightTextVariant.Detail, lighten = true)
        }
        if (reordering) {
            Box(Modifier.size(48.dp).onGloballyPositioned { handleTop = it.positionInRoot().y }.semantics {
                customActions = if (!enabled || !dragEnabled) emptyList() else buildList {
                    if (index > 0) add(CustomAccessibilityAction("Move up") { move(-1); true })
                    if (index < last) add(CustomAccessibilityAction("Move down") { move(1); true })
                }
            }.pointerInput(section.id, enabled) {
                if (!enabled) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { startLatest(handleTop + it.y) },
                    onDragEnd = { endLatest() },
                    onDragCancel = { endLatest() },
                ) { change, amount ->
                    change.consume()
                    dragLatest(amount)
                }
            }.lightClickable(enabled = enabled && dragEnabled, role = Role.Button, onClickLabel = "Move step", onClick = options),
                contentAlignment = Alignment.Center) {
                LightIcon(LightIcons.LIST, size = 1.25f, contentDescription = "Reorder step")
            }
        } else Box {
            Box(Modifier.size(48.dp).lightClickable(enabled = enabled, role = Role.Button,
                onClickLabel = "Step options", onClick = openMenu), contentAlignment = Alignment.Center) {
                LightIcon(LightIcons.ELLIPSES, modifier = Modifier.rotate(90f), size = 1f, contentDescription = "Step options")
            }
            if (menuOpen) EditorMenu(closeMenu) {
                EditorAction("Duplicate", onClick = duplicate)
                EditorRule()
                EditorAction("Remove", onClick = remove)
            }
        }
    }
}
