package com.sairansorosie.form.ui.workouts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.sairansorosie.form.domain.model.*
import com.sairansorosie.form.ui.components.*
import com.sairansorosie.form.ui.editor.CreateWorkoutScreen
import com.sairansorosie.form.ui.editor.ActivityPickerScreen
import com.sairansorosie.form.ui.details.WorkoutDetailsScreen
import com.thelightphone.sdk.*
import com.thelightphone.sdk.ui.*

class WorkoutsScreen(
    activity: SealedLightActivity,
    private val libraryFactory: () -> WorkoutsViewModel,
) : LightScreen<PrimaryTab, WorkoutsViewModel>(activity) {
    override val viewModelClass = WorkoutsViewModel::class.java

    override fun createViewModel(): WorkoutsViewModel = libraryFactory()

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            LibraryContent(
                vm = viewModel,
                openTab = { tab -> viewModel.closePanel(); goBack(tab) },
                openCreate = {
                    val repository = viewModel.activeRepository()
                    navigateTo(screenFactory = { activity -> ActivityPickerScreen(activity, null, "New workout") },
                        resultCallback = { selected ->
                            navigateTo(screenFactory = { activity -> CreateWorkoutScreen(activity, repository, selected, viewModel.state.items.map { it.workout.revision.title }) },
                                resultCallback = { id ->
                                    navigateTo(screenFactory = { activity -> WorkoutDetailsScreen(activity, repository, id) })
                                })
                        })
                },
                openWorkout = { id ->
                    val repository = viewModel.activeRepository()
                    navigateTo(screenFactory = { activity -> WorkoutDetailsScreen(activity, repository, id) })
                },
            )
        }
    }
}

@Composable
private fun LibraryContent(vm: WorkoutsViewModel, openTab: (PrimaryTab) -> Unit,
                           openCreate: () -> Unit, openWorkout: (String) -> Unit) {
    val state = vm.state
    val colors = LightThemeTokens.colors
    // Match the fixed library header margins in Tao Reader and Audiobooks.
    val horizontalMargin = 1f.gridUnitsAsDp()
    var sortAnchor by remember { mutableStateOf(IntRect.Zero) }
    val listState = rememberLazyListState(vm.scrollIndex, vm.scrollOffset)
    val rows = remember(state.items, state.sort) { state.visibleItems }

    LaunchedEffect(state.sort, state.reviewFixtures, rows.isNotEmpty()) {
        if (rows.isNotEmpty()) listState.scrollToItem(vm.scrollIndex.coerceIn(0, rows.lastIndex), vm.scrollOffset)
    }

    fun rememberViewport() {
        vm.rememberScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        vm.closePanel()
    }

    Column(Modifier.fillMaxSize().background(colors.background)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().padding(horizontal = horizontalMargin)) {
                PrimaryHeader(
                    title = "Workouts",
                    titleVariant = LightTextVariant.Heading,
                    actionIcon = LightIcons.ADD,
                    actionLabel = "Create workout",
                    onAction = { rememberViewport(); openCreate() },
                )
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    // Anchor the popup to the selector, not the entire row.
                    Box {
                        SelectorLabel(state.sort.label, vm::openSort) { sortAnchor = it }
                        if (state.panel == LibraryPanel.SORT) SortMenu(state.sort, vm::sort, vm::closePanel, sortAnchor)
                    }
                }
                Rule()
                // Offset the smaller first-row padding to preserve the metadata-to-list gap.
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 0.5f.gridUnitsAsDp())) {
                    when {
                        state.loading -> EmptyMessage("Loading workouts")
                        state.error -> EmptyMessage("Unable to read workouts", "Retry", vm::load)
                        rows.isEmpty() -> EmptyMessage("No workouts yet")
                        else -> LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(rows, key = { _, item -> item.workout.id }) { index, item ->
                                WorkoutRow(item) {
                                    rememberViewport()
                                    openWorkout(item.workout.id)
                                }
                                if (index < rows.lastIndex) Rule(alpha = 0.25f)
                            }
                        }
                    }
                }
            }
        }
        PrimaryNavigation(PrimaryTab.WORKOUTS) { tab ->
            vm.closePanel()
            if (tab != PrimaryTab.WORKOUTS) openTab(tab)
        }
    }
}

@Composable
internal fun SelectorLabel(label: String, action: () -> Unit, onAnchor: (IntRect) -> Unit) {
    // Compact toolbar geometry, separate from ordinary list-row touch targets.
    Box(
        Modifier.heightIn(min = 2f.gridUnitsAsDp()).lightClickable(role = Role.Button, onClick = action),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.onGloballyPositioned { coordinates ->
                val rect = coordinates.boundsInWindow()
                onAnchor(IntRect(rect.left.roundToInt(), rect.top.roundToInt(), rect.right.roundToInt(), rect.bottom.roundToInt()))
            },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
        ) {
            LightText(label, LightTextVariant.Fine, Modifier.weight(1f, fill = false))
            LightIcon(LightIcons.DOWN, size = 0.85f, contentDescription = null)
        }
    }
}

@Composable
internal fun SortMenu(current: WorkoutSort, onSort: (WorkoutSort) -> Unit, onDismiss: () -> Unit, anchor: IntRect) {
    val colors = LightThemeTokens.colors
    val gap = 0.25f.gridUnitsAsDp()
    val gapPx = with(LocalDensity.current) { gap.roundToPx() }
    Popup(
        popupPositionProvider = SortMenuPositionProvider(anchor, gapPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            Modifier.width(IntrinsicSize.Max)
                .heightIn(max = 248.dp)
                .background(colors.background)
                .border(1.dp, colors.contentSecondary)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            WorkoutSort.entries.forEach { sort ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .semantics { selected = sort == current }
                        .lightClickable(role = Role.RadioButton) { onSort(sort) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val isSelected = sort == current
                    val typography = LightThemeTokens.typography
                    CompositionLocalProvider(LocalLightTypography provides typography.copy(
                        fine = typography.fine.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal),
                    )) {
                        LightText(sort.label, LightTextVariant.Fine, underline = isSelected)
                    }
                }
            }
        }
    }
}

// Use the visible selector bounds, not its clickable container.
private class SortMenuPositionProvider(private val target: IntRect, private val gapPx: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        val x = target.left.coerceIn(0, maxX)
        val below = target.bottom + gapPx
        val above = target.top - popupContentSize.height - gapPx
        val y = (if (below <= maxY) below else above).coerceIn(0, maxY)
        return IntOffset(x, y)
    }
}

@Composable
private fun EmptyMessage(message: String, actionLabel: String? = null, action: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        LightText(message, LightTextVariant.Copy, lighten = true)
        if (actionLabel != null && action != null) TextAction(actionLabel, action = action)
    }
}

@Composable
private fun TextAction(label: String, action: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).lightClickable(role = Role.Button, onClick = action).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center) {
        LightText(label, LightTextVariant.Fine)
    }
}

@Composable
private fun Rule(alpha: Float = 0.3f) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(LightThemeTokens.colors.contentSecondary.copy(alpha = alpha)))
}
