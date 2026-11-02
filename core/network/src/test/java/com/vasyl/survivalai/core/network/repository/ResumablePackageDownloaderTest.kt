package com.vasyl.survivalai.core.network.repository

import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@Suppress("MagicNumber") // HTTP status codes and byte offsets below are protocol test fixtures.
class ResumablePackageDownloaderTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()
    private lateinit var server: MockWebServer
    private lateinit var file: File
    private val client = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val payload = ByteArray(16) { it.toByte() }

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        file = File(temporaryFolder.root, "package.bin")
    }

    @After
    fun tearDown() {
        client.connectionPool.evictAll()
        client.dispatcher.executorService.shutdownNow()
        server.shutdown()
    }

    @Test
    fun disconnectResumesExactBytesWithCapturedValidator() {
        server.enqueue(disconnectedResponse())
        server.enqueue(partialResponse(8, 15, 16, payload.copyOfRange(8, 16)))
        runBlocking { download() }

        assertArrayEquals(payload, file.readBytes())
        assertNull(server.takeRequest().getHeader("Range"))
        val resumed = server.takeRequest()
        assertEquals("bytes=8-", resumed.getHeader("Range"))
        assertEquals("\"v1\"", resumed.getHeader("If-Range"))
    }

    @Test
    fun changedVersionReturning200ReplacesPartialWithoutMixing() {
        val replacement = ByteArray(16) { (it + 40).toByte() }
        server.enqueue(disconnectedResponse())
        server.enqueue(MockResponse().setHeader("ETag", "\"v2\"").setBody(Buffer().write(replacement)))
        runBlocking { download() }

        assertArrayEquals(replacement, file.readBytes())
        server.takeRequest()
        assertEquals("bytes=8-", server.takeRequest().getHeader("Range"))
    }

    @Test
    fun wrongResumeOffsetNeverAppendsBytes() {
        server.enqueue(disconnectedResponse())
        server.enqueue(partialResponse(4, 15, 16, payload.copyOfRange(4, 16)))

        assertThrows(IOException::class.java) { runBlocking { download(attempts = 2) } }
        assertArrayEquals(payload.copyOfRange(0, 8), file.readBytes())
    }

    @Test
    fun validInitialPartialContinuesUntilWholeFileIsPresent() {
        server.enqueue(partialResponse(0, 7, 16, payload.copyOfRange(0, 8)))
        server.enqueue(partialResponse(8, 15, 16, payload.copyOfRange(8, 16)))
        runBlocking { download() }

        assertArrayEquals(payload, file.readBytes())
        server.takeRequest()
        assertEquals("\"v1\"", server.takeRequest().getHeader("If-Range"))
    }

    @Test
    fun invalidInitialOffsetAndUnknownTotalsAreRejected() {
        server.enqueue(partialResponse(2, 15, 16, payload.copyOfRange(2, 16)))
        assertThrows(IOException::class.java) { runBlocking { download(attempts = 1) } }
        server.enqueue(
            MockResponse().setResponseCode(206).setHeader("Content-Range", "bytes 0-15/*")
                .setBody(Buffer().write(payload)),
        )
        assertThrows(IOException::class.java) { runBlocking { download(attempts = 1) } }
        assertEquals(0L, file.length())
    }

    @Test
    fun changedPartialValidatorRestartsBeforeAcceptingNewVersion() {
        val replacement = ByteArray(16) { (it + 40).toByte() }
        server.enqueue(disconnectedResponse())
        server.enqueue(
            partialResponse(8, 15, 16, replacement.copyOfRange(8, 16)).setHeader("ETag", "\"v2\""),
        )
        server.enqueue(MockResponse().setHeader("ETag", "\"v2\"").setBody(Buffer().write(replacement)))
        runBlocking { download() }

        assertArrayEquals(replacement, file.readBytes())
        server.takeRequest()
        server.takeRequest()
        val fresh = server.takeRequest()
        assertNull(fresh.getHeader("Range"))
        assertNull(fresh.getHeader("If-Range"))
    }

    @Test
    fun arbitraryOldPartialCannotBeAcceptedBy416() {
        file.writeBytes(payload)
        server.enqueue(MockResponse().setResponseCode(416).setHeader("Content-Range", "bytes */16"))
        assertThrows(IOException::class.java) { runBlocking { download(attempts = 1) } }
        assertEquals(0L, file.length())
    }

    @Test
    fun cancellationUnblocksNetworkCallWithoutWaitingForReadTimeout() {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        runBlocking {
            val request = async(Dispatchers.IO) { download() }
            assertNotNull(server.takeRequest(5, TimeUnit.SECONDS))
            withTimeout(5_000) { request.cancelAndJoin() }
            assertEquals(1, server.requestCount)
        }
    }

    private suspend fun download(attempts: Int = 5) {
        ResumablePackageDownloader(client, "test", attempts)
            .download(server.url("/file").toString(), file) { _, _ -> }
    }

    private fun disconnectedResponse(): MockResponse = MockResponse()
        .setHeader("ETag", "\"v1\"")
        .setBody(Buffer().write(payload))
        .setSocketPolicy(SocketPolicy.DISCONNECT_DURING_RESPONSE_BODY)

    private fun partialResponse(start: Int, end: Int, total: Int, bytes: ByteArray): MockResponse = MockResponse()
        .setResponseCode(206)
        .setHeader("ETag", "\"v1\"")
        .setHeader("Content-Range", "bytes $start-$end/$total")
        .setBody(Buffer().write(bytes))
}
