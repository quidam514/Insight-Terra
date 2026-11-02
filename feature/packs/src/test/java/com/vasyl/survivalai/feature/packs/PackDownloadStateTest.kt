package com.vasyl.survivalai.feature.packs

import kotlinx.coroutines.Job
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackDownloadStateTest {
    @Test
    fun activeDownloadBlocksDuplicateAndCancellationKeepsOwnershipUntilCompletion() = runBlocking {
        val firstJob = Job()
        val cleanupGate = CompletableDeferred<Unit>()
        launch(firstJob, start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                withContext(NonCancellable) { cleanupGate.await() }
            }
        }

        try {
            assertFalse(canStartPackDownload(firstJob))
            firstJob.cancel()
            yield()
            // Cancellation has started, but the old request still owns its staging files.
            assertFalse(canStartPackDownload(firstJob))
            cleanupGate.complete(Unit)
            firstJob.join()
            assertTrue(canStartPackDownload(firstJob))
        } finally {
            cleanupGate.complete(Unit)
            firstJob.cancelAndJoin()
        }
    }
}
