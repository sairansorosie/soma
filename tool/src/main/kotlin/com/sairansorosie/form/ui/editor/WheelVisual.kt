package com.sairansorosie.form.ui.editor

internal data class WheelVisual(val alpha: Float, val scaleX: Float, val scaleY: Float)

internal fun wheelVisual(distance: Float, halfViewportRows: Float = 2.25f): WheelVisual {
    val edge = halfViewportRows.coerceAtLeast(0.5f)
    val d = kotlin.math.abs(distance)
    // Keep five resting values readable in the standard viewport, then fade to zero at its edge.
    val outer = edge * (2f / 2.25f)
    val inner = outer / 2f
    val alpha = when {
        d <= inner -> 1f - 0.42f * (d / inner)
        d <= outer -> 0.58f - 0.36f * ((d - inner) / (outer - inner))
        d < edge -> 0.22f * (edge - d) / (edge - outer)
        else -> 0f
    }.coerceIn(0f, 1f)
    val t = (d / edge).coerceIn(0f, 1f)
    return WheelVisual(alpha, scaleX = 1.12f - 0.22f * t, scaleY = 1.12f - 0.52f * t)
}
