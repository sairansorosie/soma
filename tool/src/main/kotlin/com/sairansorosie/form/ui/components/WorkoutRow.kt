package com.sairansorosie.form.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.model.LibraryItem
import com.thelightphone.sdk.ui.*

@Composable
fun WorkoutRow(item: LibraryItem, actionLabel: String = "Open workout", enabled: Boolean = true, onClick: () -> Unit) {
    val revision = item.workout.revision
    Row(
        Modifier.fillMaxWidth().lightClickable(enabled = enabled, onClickLabel = actionLabel, onClick = onClick)
            .padding(vertical = 0.5f.gridUnitsAsDp()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.5f.gridUnitsAsDp()),
    ) {
        ActivityIcon(revision.activity, size = 14.dp)
        LightText(revision.title, LightTextVariant.Copy, Modifier.weight(1f))
    }
}
