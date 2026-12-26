package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.settings.DataAction
import kotlin.test.*

class DataActionTest {
    @Test fun confirmationRequiresCorrectWord() {
        for (action in DataAction.entries) {
            assertTrue(action.matches(action.word))
            assertTrue(action.matches("  " + action.word.lowercase() + "  "))
            assertFalse(action.matches(""))
            assertFalse(action.matches(action.word + "x"))
            assertFalse(action.matches(if (action.word == "RESET") "DELETE" else "RESET"))
        }
    }
}
