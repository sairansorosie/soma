package com.sairansorosie.form.ui.settings

import com.sairansorosie.form.domain.session.WeekStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.*

class WeekStartObserverTest {
    @Test fun initialFailureKeepsSundayAndRetryReceivesMonday() = runBlocking {
        var value = WeekStart.SUNDAY
        var attempts = 0
        val observer = WeekStartObserver(flow {
            if (++attempts == 1) error("Preference read failed")
            emit(WeekStart.MONDAY)
        }) { value = it }

        observer.ensureStarted(this).join()
        assertEquals(WeekStart.SUNDAY, value)
        observer.ensureStarted(this).join()
        assertEquals(WeekStart.MONDAY, value)
        assertEquals(2, attempts)
    }

    @Test fun failureAfterMondayRetainsItUntilSuccessfulReload() = runBlocking {
        val values = mutableListOf<WeekStart>()
        var first = true
        val observer = WeekStartObserver(flow {
            if (first) {
                first = false
                emit(WeekStart.MONDAY)
                error("Preference read failed")
            }
            emit(WeekStart.SUNDAY)
        }) { values.add(it) }

        observer.ensureStarted(this).join()
        assertEquals(listOf(WeekStart.MONDAY), values)
        observer.ensureStarted(this).join()
        assertEquals(listOf(WeekStart.MONDAY, WeekStart.SUNDAY), values)
    }

    @Test fun reloadReusesLiveSubscription() = runBlocking {
        var subscriptions = 0
        val observer = WeekStartObserver(flow {
            subscriptions++
            awaitCancellation()
        }) {}
        val job = observer.ensureStarted(this)
        try {
            yield()
            assertSame(job, observer.ensureStarted(this))
            assertEquals(1, subscriptions)
        } finally {
            job.cancelAndJoin()
        }
    }

    @Test fun cancellationIsNotTreatedAsReadFailure() = runBlocking {
        val observer = WeekStartObserver(flow { throw CancellationException() }) {}
        val job = observer.ensureStarted(this)
        job.join()
        assertTrue(job.isCancelled)
    }
}
