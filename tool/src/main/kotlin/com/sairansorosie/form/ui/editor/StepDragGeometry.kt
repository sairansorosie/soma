package com.sairansorosie.form.ui.editor

/** Pixel geometry independent of Compose, including variable-height rows. */
internal class StepDragGeometry(private val heights: List<Float>, private val from: Int) {
    private val tops = heights.runningFold(0f) { top, height -> top + height }
    private val center = tops[from] + heights[from] / 2f

    fun target(displacement: Float): Int {
        val movedCenter = center + displacement
        var result = from
        if (displacement > 0f) {
            for (index in from + 1 until heights.size) {
                if (movedCenter >= tops[index] + heights[index] / 2f) result = index else break
            }
        } else {
            for (index in from - 1 downTo 0) {
                if (movedCenter <= tops[index] + heights[index] / 2f) result = index else break
            }
        }
        return result
    }

    fun neighborOffset(index: Int, target: Int): Float = when {
        target > from && index in from + 1..target -> -heights[from]
        target < from && index in target until from -> heights[from]
        else -> 0f
    }

    fun destinationOffset(target: Int): Float = when {
        target > from -> tops[target + 1] - tops[from + 1]
        target < from -> tops[target] - tops[from]
        else -> 0f
    }
}
