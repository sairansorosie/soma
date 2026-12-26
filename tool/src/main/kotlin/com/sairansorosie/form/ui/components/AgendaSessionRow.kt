package com.sairansorosie.form.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.session.ScheduledSession
import com.sairansorosie.form.domain.session.SessionStatus
import com.thelightphone.sdk.ui.*
import java.time.LocalDate

@Composable
fun AgendaSessionRow(
    session: ScheduledSession,
    today: LocalDate,
    compact: Boolean = false,
    showDivider: Boolean = false,
    onClick: () -> Unit,
) {
    val past = session.date < today
    val revision = session.revision
    val gap = 0.5f.gridUnitsAsDp()
    val iconSize = if (compact) 14.dp else 16.dp
    val dividerColor = LightThemeTokens.colors.contentSecondary.copy(alpha = 0.25f)
    val divider = if (compact && showDivider) Modifier.drawBehind {
        // Draw within the existing row bounds; no additional list height.
        val stroke = 1.dp.toPx()
        val y = size.height - stroke / 2
        val inset = (iconSize + gap).toPx()
        if (size.width > inset) {
            drawLine(dividerColor, Offset(inset, y), Offset(size.width, y), strokeWidth = stroke)
        }
    } else Modifier
    // Compact agenda rows use natural content height with a small, symmetric inset.
    // Keep the standard presentation available for callers that need a minimum height.
    val rowHeight = if (compact) Modifier else Modifier.heightIn(min = 48.dp)
    val rowPadding = if (compact) Modifier.padding(vertical = 0.5f.gridUnitsAsDp()) else Modifier
    Row(
        Modifier.fillMaxWidth().then(rowHeight)
            .then(divider)
            .lightClickable(onClickLabel = "Open workout details", onClick = onClick)
            .then(rowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActivityIcon(revision.activity, size = iconSize, muted = past)
            LightText(
                revision.title,
                if (compact) LightTextVariant.Paragraph else LightTextVariant.Copy,
                Modifier.weight(1f),
                lighten = past,
            )
        }
        SessionIndicator(session.status(today), past)
    }
}

@Composable
internal fun SessionIndicator(status: SessionStatus, past: Boolean, iconSize: androidx.compose.ui.unit.Dp = 20.dp) {
    val colors = LightThemeTokens.colors
    if (status == SessionStatus.UPCOMING) {
        Spacer(Modifier.size(iconSize))
        return
    }
    val color = if (past) colors.contentSecondary else colors.content
    Canvas(Modifier.size(iconSize).semantics {
        contentDescription = if (status == SessionStatus.COMPLETED) "Completed" else "Missed"
    }) {
        val width = size.width
        val stroke = 1.5.dp.toPx()
        drawCircle(color, radius = width / 2 - stroke / 2, style = Stroke(stroke))
        if (status == SessionStatus.COMPLETED) {
            drawLine(color, Offset(width * .26f, width * .51f), Offset(width * .44f, width * .69f), stroke, StrokeCap.Round)
            drawLine(color, Offset(width * .44f, width * .69f), Offset(width * .74f, width * .34f), stroke, StrokeCap.Round)
        } else {
            drawLine(color, Offset(width * .5f, width * .25f), Offset(width * .5f, width * .56f), stroke, StrokeCap.Round)
            drawCircle(color, radius = stroke / 2, center = Offset(width * .5f, width * .73f))
        }
    }
}
