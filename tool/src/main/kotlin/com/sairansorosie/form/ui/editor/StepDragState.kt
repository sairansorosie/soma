package com.sairansorosie.form.ui.editor

import androidx.compose.runtime.*

/** Keeps layout order stable during a gesture. Only the final drop changes the draft. */
internal class StepDragState {
    val heights = mutableMapOf<String, Float>()
    var activeId by mutableStateOf<String?>(null)
        private set
    var displacement by mutableFloatStateOf(0f)
    var settling by mutableStateOf(false)
    var generation by mutableIntStateOf(0)
        private set
    private var geometry: StepDragGeometry? = null
    private var pointerY = 0f
    var targetIndex by mutableIntStateOf(0)
        private set

    fun start(id: String, ids: List<String>, y: Float) {
        if (activeId != null || ids.any { (heights[it] ?: 0f) <= 0f }) return
        val from = ids.indexOf(id)
        if (from < 0) return
        geometry = StepDragGeometry(ids.map { heights.getValue(it) }, from)
        pointerY = y
        displacement = 0f
        targetIndex = from
        activeId = id
    }

    fun dragBy(delta: Float) {
        pointerY += delta
        addScroll(delta)
    }

    fun addScroll(delta: Float) {
        val g = geometry ?: return
        if (settling) return
        displacement += delta
        targetIndex = g.target(displacement)
    }

    fun offsetFor(index: Int): Float {
        val g = geometry ?: return 0f
        return g.neighborOffset(index, targetIndex)
    }

    fun destinationOffset(): Float = geometry?.destinationOffset(targetIndex) ?: 0f

    fun edgeSpeed(top: Float, bottom: Float, edge: Float, max: Float): Float {
        if (bottom <= top || edge <= 0f || settling) return 0f
        return when {
            pointerY < top + edge -> -max * ((top + edge - pointerY) / edge).coerceIn(0f, 1f)
            pointerY > bottom - edge -> max * ((pointerY - bottom + edge) / edge).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    fun clear() {
        activeId = null
        geometry = null
        displacement = 0f
        settling = false
        generation++
    }
}
