package com.bookmyturf.app.ui

import com.bookmyturf.app.data.ServerRejected
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RestoreRetryTest {
    @Test fun connectionFailureIsRetriedUntilItWorks() = runTest {
        var calls = 0
        val result = retryWhileOffline({ }) { if (++calls < 3) throw IllegalStateException("offline"); "ok" }
        assertEquals("ok", result.getOrNull())
        assertEquals(3, calls)
    }

    @Test fun serverRefusalIsNotRetried() = runTest {
        var calls = 0
        val result = retryWhileOffline<String>({ }) { calls++; throw ServerRejected("no") }
        assertTrue(result.isFailure)
        assertEquals(1, calls)
    }
}
