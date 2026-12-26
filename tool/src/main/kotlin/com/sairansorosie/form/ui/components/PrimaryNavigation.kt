package com.sairansorosie.form.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.thelightphone.sdk.ui.*

enum class PrimaryTab(val label: String) { WEEKLY("Schedule"), CALENDAR("Calendar"), WORKOUTS("Workouts") }

@Composable
fun PrimaryNavigation(active: PrimaryTab, onSelect: (PrimaryTab) -> Unit) {
    val tokens = LightThemeTokens.typography
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(LightThemeTokens.colors.contentSecondary.copy(alpha = 0.35f)))
        Row(Modifier.fillMaxWidth()) {
            PrimaryTab.entries.forEach { tab ->
                val isActive = tab == active
                Box(
                    Modifier.weight(1f).heightIn(min = 4f.gridUnitsAsDp().coerceAtLeast(48.dp))
                        .semantics { selected = isActive }
                        .lightClickable(role = Role.Tab) { onSelect(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalLightTypography provides tokens.copy(
                        fine = tokens.fine.copy(fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal)
                    )) {
                        LightText(tab.label, LightTextVariant.Fine, lighten = !isActive, underline = isActive, maxLines = 1)
                    }
                }
            }
        }
    }
}
