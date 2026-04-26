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
    if (!isValidLatitude(latitudeValue) || !isValidLongitude(longitudeValue)) return null
    if (capturedAt <= 0L) return null
    if (accuracyMeters != null && (!accuracyMeters.isFinite() || accuracyMeters < 0f)) return null
    if (altitudeMeters != null && !altitudeMeters.isFinite()) return null
    return LocationSnapshot(
        latitude = latitudeValue,
        longitude = longitudeValue,
        accuracyMeters = accuracyMeters,
        capturedAtEpochMillis = capturedAt,
        altitudeMeters = altitudeMeters,
    )
}

fun isValidLatitude(latitude: Double): Boolean = latitude.isFinite() && latitude in -90.0..90.0

fun isValidLongitude(longitude: Double): Boolean = longitude.isFinite() && longitude in -180.0..180.0

fun LocationSnapshot.isValidLocationSnapshot(): Boolean =
    isValidLatitude(latitude) &&
        isValidLongitude(longitude) &&
        capturedAtEpochMillis > 0L &&
        accuracyMeters?.let { it.isFinite() && it >= 0f } != false &&
        altitudeMeters?.isFinite() != false
