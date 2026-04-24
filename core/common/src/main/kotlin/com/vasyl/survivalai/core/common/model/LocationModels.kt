package com.vasyl.survivalai.core.common.model

data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val capturedAtEpochMillis: Long,
    val altitudeMeters: Double? = null,
)

data class GpsTelemetry(
    val permissionGranted: Boolean = false,
    val precisePermissionGranted: Boolean = false,
    val providerEnabled: Boolean = false,
    val trackingActive: Boolean = false,
    val satellitesInView: Int = 0,
    val satellitesUsed: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val speedMetersPerSecond: Float? = null,
    val bearingDegrees: Float? = null,
    val altitudeMeters: Double? = null,
    val lastFixEpochMillis: Long? = null,
    val statusLabel: String = "Location permission required",
)

data class SavedLocationSummary(
    val id: Long,
    val title: String,
    val note: String,
    val category: String = "",
    val latitude: Double,
    val longitude: Double,
    val capturedAtEpochMillis: Long,
)

data class RecentMapPlaceSummary(
    val id: Long? = null,
    val title: String,
    val subtitle: String = "",
    val note: String = "",
    val category: String = "",
    val latitude: Double,
    val longitude: Double,
    val source: String,
    val capturedAtEpochMillis: Long? = null,
    val recordedAtEpochMillis: Long = System.currentTimeMillis(),
)

data class SavedMapTrackSummary(
    val id: String,
    val title: String,
    val pointCount: Int,
    val distanceMeters: Double,
    val startedAtEpochMillis: Long? = null,
    val endedAtEpochMillis: Long? = null,
    val savedAtEpochMillis: Long = System.currentTimeMillis(),
    val sourceLabel: String = "",
)

data class SavedMapTrack(
    val summary: SavedMapTrackSummary,
    val points: List<LocationSnapshot>,
)

data class LocationContextBlock(
    val title: String,
    val content: String,
)

fun GpsTelemetry.toLocationSnapshotOrNull(): LocationSnapshot? {
    val latitudeValue = latitude ?: return null
    val longitudeValue = longitude ?: return null
    val capturedAt = lastFixEpochMillis ?: return null
    return LocationSnapshot(
        latitude = latitudeValue,
        longitude = longitudeValue,
        accuracyMeters = accuracyMeters,
        capturedAtEpochMillis = capturedAt,
        altitudeMeters = altitudeMeters,
    )
}
