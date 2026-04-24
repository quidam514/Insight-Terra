package com.vasyl.survivalai.core.common.model

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class NavigationVector(
    val distanceMeters: Double,
    val bearingDegrees: Double,
)

fun haversineDistanceMeters(
    latitudeA: Double,
    longitudeA: Double,
    latitudeB: Double,
    longitudeB: Double,
): Double {
    val earthRadiusMeters = 6_371_000.0
    val latitudeDelta = Math.toRadians(latitudeB - latitudeA)
    val longitudeDelta = Math.toRadians(longitudeB - longitudeA)
    val originLatitude = Math.toRadians(latitudeA)
    val targetLatitude = Math.toRadians(latitudeB)

    val a = sin(latitudeDelta / 2) * sin(latitudeDelta / 2) +
        cos(originLatitude) * cos(targetLatitude) *
        sin(longitudeDelta / 2) * sin(longitudeDelta / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusMeters * c
}

fun initialBearingDegrees(
    latitudeA: Double,
    longitudeA: Double,
    latitudeB: Double,
    longitudeB: Double,
): Double {
    val originLatitude = Math.toRadians(latitudeA)
    val targetLatitude = Math.toRadians(latitudeB)
    val longitudeDelta = Math.toRadians(longitudeB - longitudeA)
    val y = sin(longitudeDelta) * cos(targetLatitude)
    val x = cos(originLatitude) * sin(targetLatitude) -
        sin(originLatitude) * cos(targetLatitude) * cos(longitudeDelta)
    val bearing = Math.toDegrees(atan2(y, x))
    return (bearing + 360.0) % 360.0
}

fun calculateNavigationVector(
    latitudeA: Double,
    longitudeA: Double,
    latitudeB: Double,
    longitudeB: Double,
): NavigationVector = NavigationVector(
    distanceMeters = haversineDistanceMeters(latitudeA, longitudeA, latitudeB, longitudeB),
    bearingDegrees = initialBearingDegrees(latitudeA, longitudeA, latitudeB, longitudeB),
)

fun totalTrailDistanceMeters(points: List<LocationSnapshot>): Double {
    if (points.size < 2) return 0.0
    return points.zipWithNext { first, second ->
        haversineDistanceMeters(
            latitudeA = first.latitude,
            longitudeA = first.longitude,
            latitudeB = second.latitude,
            longitudeB = second.longitude,
        )
    }.sum()
}
