package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.MapTileSourceType
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

internal object OfflineArchiveTileProvider {
    const val HOST = "insight-offline.local"
    const val TILE_BASE_URL = "https://$HOST/tiles"

    private val registrations = ConcurrentHashMap<String, TileRegistration>()

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .addInterceptor(ArchiveTileInterceptor)
            .build()
    }

    fun register(runtime: MapPackRuntime?) {
        clear()
        val archivePath = runtime?.archivePath?.takeIf(String::isNotBlank) ?: return
        val template = runtime.archiveTileTemplate?.takeIf(String::isNotBlank) ?: return
        val key = archiveKeyFromTemplate(template) ?: runtime.packId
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

    internal fun archiveKeyFromTemplate(template: String): String? {
        val marker = "/tiles/"
        val start = template.indexOf(marker).takeIf { it >= 0 }?.plus(marker.length) ?: return null
        return template.substring(start)
            .substringBefore('/')
            .takeIf(String::isNotBlank)
    }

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
