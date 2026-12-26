package com.sairansorosie.form.domain

import com.sairansorosie.form.ui.editor.StepDragGeometry
import kotlin.test.*

class StepDragGeometryTest {
    @Test fun variableHeightRowsCrossAtCenters() {
        val g = StepDragGeometry(listOf(40f, 80f, 60f), 0)
        assertEquals(0, g.target(59f))
        assertEquals(1, g.target(60f))
        assertEquals(2, g.target(130f))
        assertEquals(-40f, g.neighborOffset(1, 2))
        assertEquals(-40f, g.neighborOffset(2, 2))
        assertEquals(140f, g.destinationOffset(2))
    }

    @Test fun upwardMovementAndBounds() {
        val g = StepDragGeometry(listOf(40f, 80f, 60f), 2)
        assertEquals(2, g.target(-69f))
        assertEquals(1, g.target(-70f))
        assertEquals(0, g.target(-1000f))
        assertEquals(2, g.target(1000f))
        assertEquals(60f, g.neighborOffset(0, 0))
        assertEquals(-120f, g.destinationOffset(0))
        assertEquals(0f, g.destinationOffset(2))
    }
}
