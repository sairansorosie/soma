package com.sairansorosie.form.ui.editor

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.*

@Composable
internal fun EditorFrame(
    title: String,
    back: () -> Unit,
    scroll: ScrollState = rememberScrollState(),
    saveLabel: String? = null,
    saveEnabled: Boolean = true,
    save: () -> Unit = {},
    trailing: LightTopBarButton? = null,
    bodyGap: Float = 0.5f,
    secondaryLabel: String? = null,
    secondaryAction: () -> Unit = {},
    footerMessage: String? = null,
    footerIcon: LightIconConfiguration? = null,
    viewportModifier: Modifier = Modifier,
    body: @Composable ColumnScope.() -> Unit,
) {
    val colors = LightThemeTokens.colors
    Column(Modifier.fillMaxSize().background(colors.background)) {
        EditorHeader(title, back, trailing)
        Column(Modifier.weight(1f).fillMaxWidth().then(viewportModifier).verticalScroll(scroll)
            .padding(start = 1f.gridUnitsAsDp(), end = 1f.gridUnitsAsDp(), top = 1f.gridUnitsAsDp(), bottom = 1f.gridUnitsAsDp()),
            verticalArrangement = Arrangement.spacedBy(bodyGap.gridUnitsAsDp()), content = body)
        if (saveLabel != null) {
            footerMessage?.let {
                LightText(it, LightTextVariant.Detail, Modifier.padding(horizontal = 1f.gridUnitsAsDp(),
                    vertical = 0.5f.gridUnitsAsDp()))
            }
            EditorRule()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (secondaryLabel != null) {
                    Box(Modifier.weight(1f).heightIn(min = maxOf(48.dp, 4f.gridUnitsAsDp()))
                        .lightClickable(role = Role.Button, onClickLabel = secondaryLabel, onClick = secondaryAction),
                        contentAlignment = Alignment.Center) {
                        LightText(secondaryLabel, LightTextVariant.Button, align = TextAlign.Center)
                    }
                }
                Box(Modifier.weight(1f).heightIn(min = maxOf(48.dp, 4f.gridUnitsAsDp()))
                    .lightClickable(enabled = saveEnabled, role = Role.Button, onClickLabel = saveLabel, onClick = save),
                    contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
                        footerIcon?.let { LightIcon(it, size = 1.25f) }
                        LightText(saveLabel, LightTextVariant.Button, lighten = !saveEnabled, align = TextAlign.Center)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorHeader(title: String, back: () -> Unit, trailing: LightTopBarButton? = null) {
    LightTopBar(
        leftButton = LightBarButton.LightIcon(icon = LightIcons.BACK, onClick = back, contentDescription = "Back"),
        center = LightTopBarCenter.Text(title),
        rightButton = trailing,
    )
}

@Composable
internal fun EditorIcon(icon: LightIconConfiguration, label: String, action: () -> Unit) {
    Box(Modifier.size(48.dp).lightClickable(role = Role.Button, onClickLabel = label, onClick = action),
        contentAlignment = Alignment.Center) { LightIcon(icon, size = 1.5f, contentDescription = label) }
}

@Composable
internal fun EditorRule() {
    Box(Modifier.fillMaxWidth().height(1.dp)
        .background(LightThemeTokens.colors.contentSecondary.copy(alpha = 0.3f)))
}

@Composable
internal fun EditorAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center) {
        LightText(label, LightTextVariant.Fine, lighten = !enabled)
    }
}

@Composable
internal fun EditorField(label: String, value: String, placeholder: String, source: String? = null,
                         error: String? = null, modifier: Modifier = Modifier, enabled: Boolean = true,
                         onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().heightIn(min = 48.dp)
        .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = if (label.isBlank()) "Edit title" else "Edit $label", onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(0.25f.gridUnitsAsDp())) {
        if (label.isNotBlank()) LightText(label, LightTextVariant.Detail, lighten = true)
        LightText(value.ifBlank { placeholder }, LightTextVariant.Copy, lighten = value.isBlank() || !enabled)
        source?.let { LightText(it, LightTextVariant.Detail, lighten = true) }
        Spacer(Modifier.height(0.25f.gridUnitsAsDp()))
        EditorRule()
        error?.let { LightText(it, LightTextVariant.Detail) }
    }
}

@Composable
internal fun MeasurementFields(showDistance: Boolean, duration: @Composable (Modifier) -> Unit,
                               distance: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (showDistance && maxWidth >= 280.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                duration(Modifier.weight(1f))
                distance(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(1f.gridUnitsAsDp())) {
                duration(Modifier.fillMaxWidth())
                if (showDistance) distance(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun EditorConfirmation(title: String, message: String, cancelLabel: String,
                                confirmLabel: String, cancel: () -> Unit, confirm: () -> Unit) {
    Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)
        .padding(horizontal = 1f.gridUnitsAsDp()), verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally) {
        LightText(title, LightTextVariant.Subheading, align = TextAlign.Center)
        Spacer(Modifier.height(1f.gridUnitsAsDp()))
        LightText(message, LightTextVariant.Paragraph, align = TextAlign.Center)
        Spacer(Modifier.height(1.5f.gridUnitsAsDp()))
        EditorAction(cancelLabel, onClick = cancel)
        EditorRule()
        EditorAction(confirmLabel, onClick = confirm)
    }
}

@Composable
internal fun PropertyRow(label: String, value: String, enabled: Boolean = true, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .lightClickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = action)
        .padding(vertical = 0.75f.gridUnitsAsDp()), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp())) {
        LightText(label, LightTextVariant.Detail, Modifier.weight(1f), lighten = true)
        LightText(value, LightTextVariant.Paragraph, Modifier.weight(1f), lighten = !enabled, align = TextAlign.End)
        if (enabled) LightIcon(LightIcons.DOWN, size = 0.85f)
    }
    EditorRule()
}
