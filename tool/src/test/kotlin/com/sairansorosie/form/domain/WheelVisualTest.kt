package com.sairansorosie.form.domain

import com.sairansorosie.form.ui.editor.wheelVisual
import kotlin.test.*

class WheelVisualTest {
    @Test fun progressiveFadeAndCompression() {
        val center = wheelVisual(0f)
        val near = wheelVisual(1f)
        val far = wheelVisual(2f)
        assertEquals(1f, center.alpha)
        assertTrue(center.alpha > near.alpha && near.alpha > far.alpha)
        assertTrue(center.scaleY > near.scaleY && near.scaleY > far.scaleY)
        assertEquals(0f, wheelVisual(2.25f).alpha)
        assertEquals(0f, wheelVisual(10f).alpha)
    }
    @Test fun opacityDependsOnDistanceAndViewport() {
        assertEquals(1f, wheelVisual(0f, 2.25f).alpha)
        assertEquals(0f, wheelVisual(2.25f, 2.25f).alpha)
        assertEquals(0f, wheelVisual(1.5f, 1.5f).alpha)
        assertEquals(0f, wheelVisual(Float.POSITIVE_INFINITY).alpha)
    }
    @Test fun fiveRestingValuesRemainReadable() {
        assertEquals(0.58f, wheelVisual(1f).alpha, 0.001f)
        assertEquals(0.22f, wheelVisual(2f).alpha, 0.001f)
        assertEquals(wheelVisual(2f), wheelVisual(-2f))
        assertTrue(wheelVisual(2.1f).alpha < wheelVisual(2f).alpha)
        assertEquals(0f, wheelVisual(2.25f).alpha)
    }
}
