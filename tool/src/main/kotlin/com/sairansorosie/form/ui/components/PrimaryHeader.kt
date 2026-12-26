package com.sairansorosie.form.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.*

/** Shared header geometry: title and both primary action icons use the same vertical center. */
@Composable
fun PrimaryHeader(
    title: String,
    titleVariant: LightTextVariant,
    actionIcon: LightIconConfiguration,
    actionLabel: String,
    onAction: () -> Unit,
    leadingContent: (@Composable BoxScope.() -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {},
) {
    // A centered 3 GU action row already includes vertical whitespace.
    val headerHeight = 3f.gridUnitsAsDp()

    Spacer(Modifier.height(0.5f.gridUnitsAsDp()))
    Row(
        Modifier.fillMaxWidth().height(headerHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingContent == null) {
            LightText(title, titleVariant, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart, content = leadingContent)
        }
        trailingContent()
        // Preserve the action's existing minimum width and align it to the header.
        Box(
            Modifier.widthIn(min = 48.dp).height(headerHeight)
                .lightClickable(role = Role.Button, onClickLabel = actionLabel, onClick = onAction),
            contentAlignment = Alignment.Center,
        ) {
            LightIcon(actionIcon, contentDescription = actionLabel)
        }
    }
    // The centered action row already provides the separation below its title.
    // Do not stack an additional spacer before the following content.
}
