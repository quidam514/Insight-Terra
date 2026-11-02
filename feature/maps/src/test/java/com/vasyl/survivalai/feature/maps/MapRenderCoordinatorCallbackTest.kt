package com.vasyl.survivalai.feature.maps

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class MapRenderCoordinatorCallbackTest {
    @Test
    fun failureCompletesAndClearsCurrentRequest() = runBlocking {
        supervisorScope {
            val owner = PendingMapRequest<Unit>()
            val request = async(start = CoroutineStart.UNDISPATCHED) {
                suspendCancellableCoroutine<Unit> { owner.begin(it) }
            }
            val continuation = owner.current()!!
            assertTrue(owner.clear(continuation))
            continuation.resumeWithException(IllegalStateException("style failed"))
            try {
                request.await()
                throw AssertionError("request unexpectedly succeeded")
            } catch (error: IllegalStateException) {
                assertEquals("style failed", error.message)
            }
            assertTrue(owner.current() == null)
        }
    }

    @Test
    fun supersededRequestCannotClearOrCompleteNewRequest() = runBlocking {
        val owner = PendingMapRequest<String>()
        val first = async(start = CoroutineStart.UNDISPATCHED) {
            suspendCancellableCoroutine<String> { owner.begin(it) }
        }
        val firstContinuation = owner.current()!!
        val second = async(start = CoroutineStart.UNDISPATCHED) {
            suspendCancellableCoroutine<String> { owner.begin(it) }
        }
        assertFalse(owner.clear(firstContinuation))
        first.cancel()
        val secondContinuation = owner.current()!!
        assertTrue(owner.clear(secondContinuation))
        secondContinuation.resume("ready")
        assertEquals("ready", second.await())
    }

    @Test
    fun cancellationClearsOwnerAndLateSuccessHasNoSideEffect(): Unit = runBlocking {
        val owner = PendingMapRequest<String>()
        val request = async(start = CoroutineStart.UNDISPATCHED) {
            suspendCancellableCoroutine<String> { owner.begin(it) }
        }
        val continuation = owner.current()!!
        owner.cancel()
        assertTrue(owner.current() == null)
        var sideEffects = 0
        if (owner.clear(continuation)) sideEffects++
        assertEquals(0, sideEffects)
        try {
            request.await()
        } catch (_: CancellationException) {
            // Expected cancellation.
        }
    }
}
