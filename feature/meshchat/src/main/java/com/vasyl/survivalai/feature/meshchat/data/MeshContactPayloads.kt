package com.vasyl.survivalai.feature.meshchat.data

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.vasyl.survivalai.core.data.preferences.normalizeMeshUsername

data class MeshQrContact(
    val username: String,
    val peerId: String?,
)

data class MeshProfilePayload(
    val username: String,
    val locationSharingEnabled: Boolean,
    val pathTrackingEnabled: Boolean,
)

data class MeshLocationPayload(
    val username: String,
    val locationSharingEnabled: Boolean,
    val pathTrackingEnabled: Boolean,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val altitudeMeters: Double?,
    val capturedAtMs: Long,
)

private data class MeshQrPayload(
    val marker: String,
    val version: Int,
    val username: String,
    val peerId: String?,
)

private const val meshQrMarker = "insight-terra.mesh.contact"
private const val meshQrVersion = 1
private val gson = Gson()

fun buildMeshContactQrPayload(username: String, peerId: String?): String {
    val normalizedUsername = normalizeMeshUsername(username).getOrThrow()
    return gson.toJson(
        MeshQrPayload(
            marker = meshQrMarker,
            version = meshQrVersion,
            username = normalizedUsername,
            peerId = peerId?.takeIf(String::isNotBlank),
        ),
    )
}

fun parseMeshContactQrPayload(payload: String): Result<MeshQrContact> = runCatching {
    val json = JsonParser.parseString(payload).asJsonObject
    require(json.get("marker")?.asString == meshQrMarker) { "Not an Insight Mesh contact QR." }
    require((json.get("version")?.asInt ?: 0) in 1..meshQrVersion) { "Unsupported Insight Mesh QR version." }
    val username = normalizeMeshUsername(json.get("username")?.asString.orEmpty()).getOrThrow()
    MeshQrContact(
        username = username,
        peerId = json.get("peerId")?.takeUnless { it.isJsonNull }?.asString?.takeIf(String::isNotBlank),
    )
}

fun signalQualityLabel(rssi: Int?): String = when {
    rssi == null -> "Unknown"
    rssi >= -60 -> "Strong"
    rssi >= -80 -> "Medium"
    else -> "Weak"
}

fun buildMeshProfilePayload(
    username: String,
    locationSharingEnabled: Boolean,
    pathTrackingEnabled: Boolean,
): ByteArray = gson.toJson(
    mapOf(
        "marker" to "insight-terra.mesh.profile",
        "version" to 1,
        "username" to normalizeMeshUsername(username).getOrThrow(),
        "locationSharingEnabled" to locationSharingEnabled,
        "pathTrackingEnabled" to pathTrackingEnabled,
    ),
).encodeToByteArray()

fun parseMeshProfilePayload(payload: ByteArray): Result<MeshProfilePayload> = runCatching {
    val json = JsonParser.parseString(payload.decodeToString()).asJsonObject
    require(json.get("marker")?.asString == "insight-terra.mesh.profile") { "Not an Insight Mesh profile payload." }
    MeshProfilePayload(
        username = normalizeMeshUsername(json.get("username")?.asString.orEmpty()).getOrThrow(),
        locationSharingEnabled = json.get("locationSharingEnabled")?.asBoolean ?: false,
        pathTrackingEnabled = json.get("pathTrackingEnabled")?.asBoolean ?: false,
    )
}

fun buildMeshLocationPayload(location: MeshLocationPayload): ByteArray = gson.toJson(
    mapOf(
        "marker" to "insight-terra.mesh.location",
        "version" to 1,
        "username" to normalizeMeshUsername(location.username).getOrThrow(),
        "locationSharingEnabled" to location.locationSharingEnabled,
        "pathTrackingEnabled" to location.pathTrackingEnabled,
        "latitude" to location.latitude,
        "longitude" to location.longitude,
        "accuracyMeters" to location.accuracyMeters,
        "altitudeMeters" to location.altitudeMeters,
        "capturedAtMs" to location.capturedAtMs,
    ),
).encodeToByteArray()

fun parseMeshLocationPayload(payload: ByteArray): Result<MeshLocationPayload> = runCatching {
    val json = JsonParser.parseString(payload.decodeToString()).asJsonObject
    require(json.get("marker")?.asString == "insight-terra.mesh.location") { "Not an Insight Mesh location payload." }
    MeshLocationPayload(
        username = normalizeMeshUsername(json.get("username")?.asString.orEmpty()).getOrThrow(),
        locationSharingEnabled = json.get("locationSharingEnabled")?.asBoolean ?: false,
        pathTrackingEnabled = json.get("pathTrackingEnabled")?.asBoolean ?: false,
        latitude = json.get("latitude").asDouble,
        longitude = json.get("longitude").asDouble,
        accuracyMeters = json.get("accuracyMeters")?.takeUnless { it.isJsonNull }?.asFloat,
        altitudeMeters = json.get("altitudeMeters")?.takeUnless { it.isJsonNull }?.asDouble,
        capturedAtMs = json.get("capturedAtMs")?.asLong ?: System.currentTimeMillis(),
    )
}
