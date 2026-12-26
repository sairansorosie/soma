package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.thelightphone.sdk.ui.*

@Composable
internal fun EditorMenu(dismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = LightThemeTokens.colors
    Popup(popupPositionProvider = EditorMenuPosition, onDismissRequest = dismiss,
        properties = PopupProperties(focusable = true)) {
        Column(Modifier.width(176.dp).heightIn(max = 288.dp).background(colors.background)
            .border(1.dp, colors.contentSecondary).verticalScroll(rememberScrollState())
            .padding(horizontal = 0.5f.gridUnitsAsDp()), content = content)
    }
}
private object EditorMenuPosition : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
        layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val maxY = (windowSize.height - popupContentSize.height).coerceAtLeast(0)
        val below = anchorBounds.bottom
        val above = anchorBounds.top - popupContentSize.height
        return IntOffset((anchorBounds.right - popupContentSize.width).coerceIn(0, maxX),
            (if (below <= maxY) below else above).coerceIn(0, maxY))
    }
}
