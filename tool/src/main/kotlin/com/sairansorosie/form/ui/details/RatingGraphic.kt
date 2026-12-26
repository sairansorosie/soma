package com.sairansorosie.form.ui.details

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.sairansorosie.form.domain.session.ResultField
import com.thelightphone.sdk.ui.LightThemeTokens

/** Decorative graphic shared by results, editable summaries and selection rows.
 * The accompanying text conveys the accessible value, including an unset rating.
 */
@Composable
internal fun RatingGraphic(field: ResultField, value: Int?, modifier: Modifier) {
    val effort = field == ResultField.EFFORT
    val color = LightThemeTokens.colors.content
    val secondary = LightThemeTokens.colors.contentSecondary
    Canvas(modifier) {
        val slot = size.width / 5f
        if (effort) {
            repeat(5) { index ->
                val height = size.height * (index + 1) / 5f
                drawRect(
                    color = if (index < (value ?: 0)) color else secondary.copy(alpha = 0.4f),
                    topLeft = Offset(index * slot + slot * 0.1f, size.height - height),
                    size = Size(slot * 0.75f, height),
                )
            }
        } else {
            val y = size.height * 0.75f
            drawLine(secondary.copy(alpha = 0.6f), Offset(slot / 2f, y),
                Offset(size.width - slot / 2f, y), strokeWidth = 1.dp.toPx())
            repeat(5) { index ->
                val selected = index + 1 == value
                drawCircle(
                    color = if (selected) color else secondary,
                    radius = minOf(slot * (if (selected) 0.34f else 0.18f), size.height * 0.23f),
                    center = Offset((index + 0.5f) * slot, y),
                )
            }
        }
    }
}
