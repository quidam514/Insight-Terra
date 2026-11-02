package com.vasyl.survivalai.core.network.repository

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Request
import okhttp3.Response

/** Resumes only within this operation, while the response validator is still known. */
internal class ResumablePackageDownloader(
    private val callFactory: Call.Factory,
    private val userAgent: String,
    private val maxAttempts: Int = 5,
) {
    suspend fun download(
        url: String,
        destination: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit,
    ) = withContext(Dispatchers.IO) {
        require(maxAttempts > 0)
        // An arbitrary old partial has no persisted validator and must not be spliced in.
        if (destination.exists()) FileOutputStream(destination).use { }
        val state = TransferState()
        val activeCall = AtomicReference<Call?>()
        val watcher = CoroutineScope(currentCoroutineContext()).launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                awaitCancellation()
            } finally {
                activeCall.get()?.cancel()
            }
        }
        try {
            var failures = 0
            var complete = false
            while (!complete) {
                currentCoroutineContext().ensureActive()
                try {
                    complete = attempt(url, destination, state, activeCall, onProgress)
                    failures = 0
                } catch (failure: IOException) {
                    currentCoroutineContext().ensureActive()
                    failures++
                    if (failures >= maxAttempts) {
                        throw IOException("Package download failed after $maxAttempts attempts.", failure)
                    }
                    delay(RETRY_DELAY_MILLIS * failures)
                }
            }
        } finally {
            watcher.cancel()
            activeCall.getAndSet(null)?.cancel()
        }
    }

    private suspend fun attempt(
        url: String,
        destination: File,
        state: TransferState,
        activeCall: AtomicReference<Call?>,
        onProgress: (Long, Long?) -> Unit,
    ): Boolean {
        // Without a validator, interrupted bytes cannot safely belong to a new response.
        if (destination.length() > 0L && state.validator == null) {
            FileOutputStream(destination).use { }
            state.total = null
        }
        val offset = destination.length()
        val call = callFactory.newCall(request(url, offset, state.validator))
        activeCall.set(call)
        try {
            currentCoroutineContext().ensureActive()
            return call.execute().use { response ->
                if (response.code == RANGE_NOT_SATISFIABLE) {
                    validateCompletedRange(response, offset, state)
                    onProgress(offset, state.total)
                    true
                } else {
                    val plan = responsePlan(response, offset, state, destination)
                    // Publish headers before reading: disconnects must retain the validator.
                    state.validator = responseValidator(response) ?: state.validator
                    state.total = plan.total
                    val downloaded = copyBody(response, destination, plan, onProgress)
                    plan.total == null || downloaded == plan.total
                }
            }
        } finally {
            activeCall.compareAndSet(call, null)
            call.cancel()
        }
    }

    private fun request(url: String, offset: Long, validator: String?): Request = Request.Builder()
        .url(url)
        .header("Accept", "application/octet-stream")
        .header("Accept-Encoding", "identity")
        .header("User-Agent", userAgent)
        .apply {
            if (offset > 0L) {
                header("Range", "bytes=$offset-")
                validator?.let { header("If-Range", it) }
            }
        }
        .build()

    private suspend fun copyBody(
        response: Response,
        destination: File,
        plan: ResponsePlan,
        onProgress: (Long, Long?) -> Unit,
    ): Long {
        val body = response.body ?: throw IOException("Package download returned an empty body.")
        onProgress(plan.offset, plan.total)
        val written = body.byteStream().use { input ->
            FileOutputStream(destination, plan.offset > 0L).use { output ->
                copyBytes(input, output, plan, onProgress)
            }
        }
        requireResponse(plan.length == null || written == plan.length, "Package download ended early.")
        return plan.offset + written
    }

    private suspend fun copyBytes(
        input: InputStream,
        output: OutputStream,
        plan: ResponsePlan,
        onProgress: (Long, Long?) -> Unit,
    ): Long {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var written = 0L
        var count = input.read(buffer)
        while (count >= 0) {
            currentCoroutineContext().ensureActive()
            if (count > 0) {
                requireResponse(
                    plan.length == null || count <= plan.length - written,
                    "Package download exceeded its declared response length.",
                )
                output.write(buffer, 0, count)
                written += count
                onProgress(plan.offset + written, plan.total)
            }
            count = input.read(buffer)
        }
        return written
    }

    private companion object {
        const val RETRY_DELAY_MILLIS = 250L
        const val RANGE_NOT_SATISFIABLE = 416
    }
}

private data class TransferState(var validator: String? = null, var total: Long? = null)
private data class ResponsePlan(val offset: Long, val length: Long?, val total: Long?)
private data class DownloadRange(val start: Long, val end: Long, val total: Long)
private const val HTTP_OK = 200
private const val HTTP_PARTIAL_CONTENT = 206

private fun responsePlan(
    response: Response,
    offset: Long,
    state: TransferState,
    destination: File,
): ResponsePlan = when (response.code) {
    HTTP_OK -> {
        // Ignored Range or changed If-Range: replace the file, even if its version changed.
        state.validator = null
        state.total = null
        val length = response.body?.contentLength()?.takeIf { it >= 0L }
        ResponsePlan(0L, length, length)
    }
    HTTP_PARTIAL_CONTENT -> partialResponsePlan(response, offset, state, destination)
    else -> throw IOException("Package download failed with HTTP ${response.code}.")
}

private fun partialResponsePlan(
    response: Response,
    offset: Long,
    state: TransferState,
    destination: File,
): ResponsePlan {
    val range = parseDownloadRange(response.header("Content-Range"))
    requireResponse(range.start == offset, "Package download resumed at an unexpected byte offset.")
    val validator = responseValidator(response)
    val changed = state.total?.let { it != range.total } == true ||
        (state.validator != null && validator != null && state.validator != validator)
    if (changed) {
        FileOutputStream(destination).use { }
        state.validator = null
        state.total = null
        throw IOException("Package download changed while resuming; restarting safely.")
    }
    val length = range.end - range.start + 1L
    requireResponse(
        range.end == range.total - 1L || validator != null || state.validator != null,
        "Partial package responses require a validator before continuing.",
    )
    val bodyLength = response.body?.contentLength()?.takeIf { it >= 0L }
    requireResponse(bodyLength == null || bodyLength == length, "Content-Range and body length disagree.")
    return ResponsePlan(offset, length, range.total)
}

private fun parseDownloadRange(value: String?): DownloadRange {
    val match = Regex("bytes (\\d+)-(\\d+)/(\\d+)").matchEntire(value.orEmpty())
        ?: throw IOException("Package download has a malformed Content-Range.")
    val numbers = match.groupValues.drop(1).map { it.toLongOrNull() }
    requireResponse(numbers.all { it != null }, "Package download range exceeds supported file sizes.")
    val (start, end, total) = numbers.map { checkNotNull(it) }
    requireResponse(start <= end && end < total, "Package download has invalid Content-Range bounds.")
    return DownloadRange(start, end, total)
}

private fun validateCompletedRange(response: Response, offset: Long, state: TransferState) {
    val total = Regex("bytes \\*/(\\d+)").matchEntire(response.header("Content-Range").orEmpty())
        ?.groupValues?.get(1)?.toLongOrNull()
    val validator = responseValidator(response)
    requireResponse(
        state.validator != null && state.total != null && total == state.total && offset == total &&
            (validator == null || validator == state.validator),
        "Package download resume offset was rejected by the server.",
    )
}

private fun responseValidator(response: Response): String? = response.header("ETag")
    ?.takeUnless { it.startsWith("W/", ignoreCase = true) }
    ?: response.header("Last-Modified")

private fun requireResponse(condition: Boolean, message: String) {
    if (!condition) throw IOException(message)
}
