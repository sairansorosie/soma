package com.sairansorosie.form.domain

import com.sairansorosie.form.domain.session.canCompleteSession
import com.sairansorosie.form.domain.session.sessionStatus
import com.sairansorosie.form.domain.session.SessionStatus
import java.time.LocalDate
import kotlin.test.*

class SessionCompletionTest {
    private val today = LocalDate.of(2026, 12, 12)

    @Test fun onlyIncompleteTodayOrPastCanComplete() {
        for (offset in -1L..1L) {
            val date = today.plusDays(offset)
            assertEquals(offset <= 0, canCompleteSession(date, null, today))
            assertFalse(canCompleteSession(date, 123L, today))
        }
    }

    @Test fun completionOverridesDateDerivedStatus() {
        for (offset in -1L..1L) {
            assertEquals(SessionStatus.COMPLETED, sessionStatus(today.plusDays(offset), 123L, today))
        }
    }
}
