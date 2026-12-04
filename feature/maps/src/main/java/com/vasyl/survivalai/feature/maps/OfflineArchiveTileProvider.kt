package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import com.vasyl.survivalai.core.common.model.OfflineArchiveTiles
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.maplibre.android.module.http.HttpRequestUtil

object OfflineArchiveTileProvider {
    const val HOST = OfflineArchiveTiles.HOST
    const val TILE_BASE_URL = "https://$HOST/tiles"

    private val registrations = ConcurrentHashMap<String, TileRegistration>()

    private const val HTTP_CONNECT_TIMEOUT_SECONDS = 15L
    private const val HTTP_IO_TIMEOUT_SECONDS = 20L

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(HTTP_CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(HTTP_IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(HTTP_IO_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(ArchiveTileInterceptor)
            .build()
    }

    /**
     * Routes every MapLibre HTTP request through the archive-aware OkHttp client,
     * so tile URLs pointing at the reserved offline host are answered locally.
     * Must run once before the first style load, e.g. from the Application class.
     */
    fun installHttpClient() {
        HttpRequestUtil.setOkHttpClient(client)
    }

    fun register(runtime: MapPackRuntime?) {
        clear()
        val archivePath = runtime?.archivePath?.takeIf(String::isNotBlank) ?: return
        val template = runtime.archiveTileTemplate?.takeIf(String::isNotBlank) ?: return
        val key = OfflineArchiveTiles.archiveKeyFromTemplate(template) ?: runtime.packId
        val archive = File(archivePath)
        if (!archive.isFile) return
        registrations[key] = TileRegistration(
            reader = createOfflineTileReader(
                archivePath = archive.absolutePath,
                tileSourceType = runtime.tileSourceType,
            ),
        )
    }

    fun clear() {
        registrations.values.forEach(TileRegistration::close)
        registrations.clear()
    }

    internal fun archiveKeyFromTemplate(template: String): String? =
        OfflineArchiveTiles.archiveKeyFromTemplate(template)

    private object ArchiveTileInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val url = request.url
            if (url.host != HOST) {
                return chain.proceed(request)
            }
            val segments = url.pathSegments
            if (segments.size < 5 || segments[0] != "tiles") {
                return notFound(chain, "Offline tile path is invalid.")
            }
            val key = segments[1]
            val z = segments[2].toIntOrNull()
            val x = segments[3].toIntOrNull()
            val y = segments[4].substringBefore('.').toIntOrNull()
            if (z == null || x == null || y == null) {
                return notFound(chain, "Offline tile coordinates are invalid.")
            }
            val registration = registrations[key] ?: return notFound(chain, "Offline tile archive is not registered.")
            val tile = registration.tile(z, x, y) ?: return notFound(chain, "Offline tile is not available.")
            val body = tile.bytes.toResponseBody(tile.mediaType.toMediaType())
            return Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .header("Content-Type", tile.mediaType)
                .apply {
                    tile.contentEncoding?.let { encoding -> header("Content-Encoding", encoding) }
                }
                .body(body)
                .build()
        }

        private fun notFound(
            chain: Interceptor.Chain,
            message: String,
        ): Response = Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(404)
            .message("Not Found")
            .body(message.toResponseBody("text/plain".toMediaType()))
            .build()
    }

    private class TileRegistration(
        private val reader: OfflineTileReader,
    ) : AutoCloseable {
        @Synchronized
        fun tile(z: Int, x: Int, y: Int): OfflineTile? = reader.tile(z, x, y)

        override fun close() {
            reader.close()
        }
    }
}
