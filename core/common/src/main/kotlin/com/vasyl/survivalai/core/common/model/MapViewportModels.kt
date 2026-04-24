package com.vasyl.survivalai.core.common.model

data class GeoBounds(
    val north: Double,
    val south: Double,
    val east: Double,
    val west: Double,
) {
    fun contains(latitude: Double, longitude: Double): Boolean {
        if (latitude !in south..north) {
            return false
        }
        val normalizedLongitude = normalizeLongitude(longitude)
        val normalizedWest = normalizeLongitude(west)
        val normalizedEast = normalizeLongitude(east)
        return if (normalizedWest <= normalizedEast) {
            normalizedLongitude in normalizedWest..normalizedEast
        } else {
            normalizedLongitude >= normalizedWest || normalizedLongitude <= normalizedEast
        }
    }

    fun centerLatitude(): Double = (north + south) / 2.0

    fun centerLongitude(): Double {
        val normalizedWest = normalizeLongitude(west)
        val normalizedEast = normalizeLongitude(east)
        if (normalizedWest <= normalizedEast) {
            return (normalizedEast + normalizedWest) / 2.0
        }
        val wrappedEast = normalizedEast + 360.0
        var center = (normalizedWest + wrappedEast) / 2.0
        if (center > 180.0) {
            center -= 360.0
        }
        return center
    }
}

private fun normalizeLongitude(longitude: Double): Double {
    var normalized = longitude % 360.0
    if (normalized < -180.0) {
        normalized += 360.0
    }
    if (normalized > 180.0) {
        normalized -= 360.0
    }
    return normalized
}

data class SavedMapViewport(
    val centerLat: Double,
    val centerLon: Double,
    val zoom: Double,
    val bearing: Double,
    val pitch: Double,
    val packId: String?,
)
