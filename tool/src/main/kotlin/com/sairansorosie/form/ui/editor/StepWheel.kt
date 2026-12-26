package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.*
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Bounded, independently scrollable wheel with a centered snap position. */
@Composable
internal fun StepWheel(
    label: String, count: Int, selected: Int, text: (Int) -> String,
    onChange: (Int) -> Unit, modifier: Modifier = Modifier, onDirectEntry: (() -> Unit)? = null, showLabel: Boolean = true,
    showSelectionLines: Boolean = true,
) {
    val colors = LightThemeTokens.colors
    val density = LocalDensity.current
    val rowPx = with(density) { 48.dp.roundToPx() }
    val state = rememberLazyListState(selected.coerceIn(0, count - 1))
    val scope = rememberCoroutineScope()
    val latestChange by rememberUpdatedState(onChange)
    val latestSelected by rememberUpdatedState(selected)
    val centered by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val middle = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - middle) }?.index
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { centered }.collect { index ->
            if (index != null && index != latestSelected) latestChange(index)
        }
    }
    fun move(to: Int) { scope.launch { state.animateScrollToItem(to.coerceIn(0, count - 1)) } }
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).semantics {
            stateDescription = label + " " + text(selected)
            customActions = buildList {
                if (selected > 0) add(CustomAccessibilityAction("Decrease $label") { move(selected - 1); true })
                if (selected < count - 1) add(CustomAccessibilityAction("Increase $label") { move(selected + 1); true })
            }
        }) {
            val padding = ((maxHeight - 48.dp) / 2).coerceAtLeast(0.dp)
            if (showSelectionLines) WheelSelectionLines(Modifier.align(Alignment.Center))
            LazyColumn(state = state, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = padding),
                flingBehavior = rememberSnapFlingBehavior(lazyListState = state),
                horizontalAlignment = Alignment.CenterHorizontally) {
                items(count) { index ->
                    val active = index == (centered ?: selected)
                    Box(Modifier.fillMaxWidth().height(48.dp)
                        .lightClickable(role = Role.Button, onClickLabel = label + " " + text(index)) {
                            if (active && onDirectEntry != null) onDirectEntry() else move(index)
                        }, contentAlignment = Alignment.Center) {
                        // Read live layout in composition, not only when a recycled layer is created.
                        val info = state.layoutInfo
                        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
                        val distance = if (item == null || item.size == 0) Float.POSITIVE_INFINITY
                            else abs(item.offset + item.size / 2f -
                                (info.viewportStartOffset + info.viewportEndOffset) / 2f) / item.size
                        val style = wheelVisual(distance, (info.viewportEndOffset - info.viewportStartOffset)
                            .toFloat() / rowPx.coerceAtLeast(1) / 2f)
                        LightText(text(index), LightTextVariant.Subheading,
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp).graphicsLayer {
                                alpha = style.alpha
                                scaleX = style.scaleX
                                scaleY = style.scaleY
                            },
                            align = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = colors.content)
                    }
                }
            }
        }
        if (showLabel && label.isNotEmpty()) {
            Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
            LightText(label, LightTextVariant.Detail, lighten = true)
        }
    }
}

@Composable
internal fun WheelSelectionLines(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().height(48.dp), verticalArrangement = Arrangement.SpaceBetween) {
        repeat(2) { Box(Modifier.fillMaxWidth().height(1.dp).background(LightThemeTokens.colors.contentSecondary)) }
    }
}
