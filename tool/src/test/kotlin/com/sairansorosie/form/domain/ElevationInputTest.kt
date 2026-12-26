package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.session.elevationMillimeters
import kotlin.test.*

class ElevationInputTest {
    @Test fun convertsBothUnitsAndPreservesZero() {
        assertEquals(30480L, elevationMillimeters(100, true))
        assertEquals(100000L, elevationMillimeters(100, false))
        assertEquals(305L, elevationMillimeters(1, true))
        assertEquals(0L, elevationMillimeters(0, true))
        assertEquals(0L, elevationMillimeters(0, false))
        assertFailsWith<IllegalArgumentException> { elevationMillimeters(-1, true) }
        assertFailsWith<IllegalArgumentException> { elevationMillimeters(100000, false) }
    }
}
