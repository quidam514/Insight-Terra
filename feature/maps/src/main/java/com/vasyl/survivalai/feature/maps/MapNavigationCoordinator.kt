package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.GpsTelemetry
import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import com.vasyl.survivalai.core.common.model.haversineDistanceMeters
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

internal data class RuntimeRouteSnapshot(
    val routeLine: FeatureCollection = emptyRouteFeatureCollection(),
    val alternativeRouteLines: FeatureCollection = emptyRouteFeatureCollection(),
    val maneuverArrow: FeatureCollection = emptyRouteFeatureCollection(),
    val routePoints: List<Point> = emptyList(),
    val guidance: NativeRouteGuidanceUi? = null,
    val snappedLocation: Point? = null,
)

internal fun buildRuntimeRouteSnapshot(
    telemetry: GpsTelemetry,
    target: MapPlaceSelection?,
    routeMode: MapRouteMode,
    navigationOrigin: LocationSnapshot? = null,
    waypoints: List<MapPlaceSelection> = emptyList(),
    selectedAlternativeIndex: Int = 0,
): RuntimeRouteSnapshot {
    val destination = target ?: return RuntimeRouteSnapshot()
    val liveFix = telemetry.toRuntimeLocationSnapshot()
    val originSnapshot = navigationOrigin ?: liveFix
    if (originSnapshot == null) {
        return RuntimeRouteSnapshot(
            guidance = NativeRouteGuidanceUi(
                headline = "MapLibre route unavailable",
                detail = "Acquire a live GPS fix to build an offline route preview.",
                isError = true,
            ),
        )
    }

    val resolvedWaypoints = waypoints.filterNot { stop ->
        stop.id != null && stop.id == destination.id ||
            (abs(stop.latitude - destination.latitude) < 0.000001 &&
                abs(stop.longitude - destination.longitude) < 0.000001)
    }
    val fallbackLivePoint = Point.fromLngLat(originSnapshot.longitude, originSnapshot.latitude)
    val livePoint = liveFix?.let { snapshot ->
        Point.fromLngLat(snapshot.longitude, snapshot.latitude)
    } ?: fallbackLivePoint
    val originPoint = Point.fromLngLat(originSnapshot.longitude, originSnapshot.latitude)
    val baseCandidates = buildRouteCandidates(
        origin = originPoint,
        waypoints = resolvedWaypoints,
        destination = destination,
        routeMode = routeMode,
    )
    if (baseCandidates.isEmpty()) {
        return RuntimeRouteSnapshot()
    }
    val resolvedAlternativeIndex = selectedAlternativeIndex.coerceIn(0, baseCandidates.lastIndex)
    val baseSelectedCandidate = baseCandidates[resolvedAlternativeIndex]
    val baseProjection = projectPointOntoRoute(livePoint, baseSelectedCandidate.points)
    val offRouteThresholdMeters = offRouteThresholdMeters(routeMode)
    val isOffRoute = navigationOrigin != null &&
        baseProjection != null &&
        baseProjection.distanceMeters > offRouteThresholdMeters

    val renderedCandidates = if (isOffRoute) {
        buildRouteCandidates(
            origin = livePoint,
            waypoints = resolvedWaypoints,
            destination = destination,
            routeMode = routeMode,
        )
    } else {
        baseCandidates
    }
    val selectedCandidate = renderedCandidates[resolvedAlternativeIndex.coerceIn(0, renderedCandidates.lastIndex)]
    val projection = projectPointOntoRoute(livePoint, selectedCandidate.points)
    val snappedPoint = projection?.point?.takeIf { candidate ->
        haversineDistanceMeters(
            latitudeA = livePoint.latitude(),
            longitudeA = livePoint.longitude(),
            latitudeB = candidate.latitude(),
            longitudeB = candidate.longitude(),
        ) <= snapThresholdMeters(routeMode)
    }
    val progressPoint = snappedPoint ?: livePoint
    val nextCheckpoint = resolvedWaypoints.firstOrNull() ?: destination
    val headingVector = calculateNavigationVector(
        latitudeA = progressPoint.latitude(),
        longitudeA = progressPoint.longitude(),
        latitudeB = nextCheckpoint.latitude,
        longitudeB = nextCheckpoint.longitude,
    )
    val destinationVector = calculateNavigationVector(
        latitudeA = progressPoint.latitude(),
        longitudeA = progressPoint.longitude(),
        latitudeB = destination.latitude,
        longitudeB = destination.longitude,
    )
    val etaMinutes = max(1, (selectedCandidate.distanceMeters / routeMode.averageSpeedMetersPerSecond / 60.0).toInt())
    val maneuvers = buildRouteManeuvers(
        progressPoint = progressPoint,
        waypoints = resolvedWaypoints,
        destination = destination,
    )
    return RuntimeRouteSnapshot(
        routeLine = routeFeatureCollection(selectedCandidate.points),
        alternativeRouteLines = alternativeRouteFeatureCollection(renderedCandidates, resolvedAlternativeIndex),
        maneuverArrow = buildManeuverArrow(selectedCandidate.points),
        routePoints = selectedCandidate.points,
        snappedLocation = snappedPoint,
        guidance = NativeRouteGuidanceUi(
            headline = buildRouteHeadline(
                routeMode = routeMode,
                distanceMeters = selectedCandidate.distanceMeters,
                etaMinutes = etaMinutes,
                isOffRoute = isOffRoute,
            ),
            detail = buildRouteDetail(
                isOffRoute = isOffRoute,
                maneuvers = maneuvers,
                nextCheckpoint = nextCheckpoint,
                headingDegrees = headingVector.bearingDegrees,
            ),
            secondaryDetail = buildRouteSecondaryDetail(
                destination = destination,
                waypoints = resolvedWaypoints,
                snappedPoint = snappedPoint,
                offRouteDistanceMeters = baseProjection?.distanceMeters,
                destinationDistanceMeters = destinationVector.distanceMeters,
                maneuvers = maneuvers,
            ),
            facts = buildRouteFacts(
                telemetry = telemetry,
                routeMode = routeMode,
                snappedPoint = snappedPoint,
                isOffRoute = isOffRoute,
                offRouteDistanceMeters = baseProjection?.distanceMeters,
                remainingDistanceMeters = destinationVector.distanceMeters,
                routeDistanceMeters = selectedCandidate.distanceMeters,
                headingDegrees = headingVector.bearingDegrees,
            ),
            maneuvers = maneuvers,
            alternatives = renderedCandidates.mapIndexed { index, candidate ->
                NativeRouteAlternativeUi(
                    index = index,
                    label = candidate.label,
                    detail = "${formatDistanceLabel(candidate.distanceMeters)} | ${candidate.etaMinutes(routeMode)} min",
                    isSelected = index == resolvedAlternativeIndex,
                )
            },
            isError = false,
        ),
    )
}

internal fun routeBounds(routePoints: List<Point>): LatLngBounds? {
    if (routePoints.isEmpty()) return null
    val latitudes = routePoints.map(Point::latitude)
    val longitudes = routePoints.map(Point::longitude)
    return LatLngBounds.Builder()
        .include(org.maplibre.android.geometry.LatLng(latitudes.max(), longitudes.max()))
        .include(org.maplibre.android.geometry.LatLng(latitudes.min(), longitudes.min()))
        .build()
}

private data class RouteCandidate(
    val label: String,
    val points: List<Point>,
    val distanceMeters: Double,
) {
    fun etaMinutes(routeMode: MapRouteMode): Int = max(
        1,
        (distanceMeters / routeMode.averageSpeedMetersPerSecond / 60.0).toInt(),
    )
}

private data class RouteProjection(
    val point: Point,
    val distanceMeters: Double,
)

private fun buildRouteCandidates(
    origin: Point,
    waypoints: List<MapPlaceSelection>,
    destination: MapPlaceSelection,
    routeMode: MapRouteMode,
): List<RouteCandidate> {
    val checkpoints = waypoints + destination
    if (checkpoints.isEmpty()) return emptyList()
    val variants = listOf(
        RouteVariant(label = "Primary", curvatureFactor = 0.07),
        RouteVariant(label = "Alt A", curvatureFactor = 0.13),
        RouteVariant(label = "Alt B", curvatureFactor = -0.11),
    )
    return variants.map { variant ->
        val points = mutableListOf(origin)
        var segmentOrigin = origin
        checkpoints.forEachIndexed { index, checkpoint ->
            val segmentVector = calculateNavigationVector(
                latitudeA = segmentOrigin.latitude(),
                longitudeA = segmentOrigin.longitude(),
                latitudeB = checkpoint.latitude,
                longitudeB = checkpoint.longitude,
            )
            val curvatureMeters = routeCurvatureMeters(
                distanceMeters = segmentVector.distanceMeters,
                curvatureFactor = variant.curvatureFactor,
                segmentIndex = index,
                routeMode = routeMode,
            )
            val segmentPoints = buildRoutePoints(
                startLatitude = segmentOrigin.latitude(),
                startLongitude = segmentOrigin.longitude(),
                endLatitude = checkpoint.latitude,
                endLongitude = checkpoint.longitude,
                curvatureMeters = curvatureMeters,
            )
            points += segmentPoints.drop(1)
            segmentOrigin = Point.fromLngLat(checkpoint.longitude, checkpoint.latitude)
        }
        RouteCandidate(
            label = variant.label,
            points = points,
            distanceMeters = measureRouteDistance(points),
        )
    }
}

private fun routeFeatureCollection(routePoints: List<Point>): FeatureCollection = FeatureCollection.fromFeatures(
    routePoints.takeIf { it.size >= 2 }?.let { points ->
        listOf(Feature.fromGeometry(LineString.fromLngLats(points)))
    } ?: emptyList(),
)

private fun alternativeRouteFeatureCollection(
    candidates: List<RouteCandidate>,
    selectedIndex: Int,
): FeatureCollection = FeatureCollection.fromFeatures(
    candidates.mapIndexedNotNull { index, candidate ->
        if (index == selectedIndex || candidate.points.size < 2) {
            null
        } else {
            Feature.fromGeometry(LineString.fromLngLats(candidate.points)).apply {
                addNumberProperty("alternativeIndex", index)
            }
        }
    },
)

private fun buildRouteHeadline(
    routeMode: MapRouteMode,
    distanceMeters: Double,
    etaMinutes: Int,
    isOffRoute: Boolean,
): String {
    val prefix = if (isOffRoute) "Rerouted" else routeMode.label
    return "$prefix route | ${formatDistanceLabel(distanceMeters)} | $etaMinutes min ETA"
}

private fun buildRouteDetail(
    isOffRoute: Boolean,
    maneuvers: List<NativeRouteManeuverUi>,
    nextCheckpoint: MapPlaceSelection,
    headingDegrees: Double,
): String {
    val upcoming = maneuvers.firstOrNull()
    if (upcoming != null) {
        val prefix = upcoming.distanceLabel.takeIf(String::isNotBlank)?.let { "In $it, " }.orEmpty()
        val instruction = upcoming.instruction.replaceFirstChar { character ->
            if (character.isLowerCase()) character.titlecase() else character.toString()
        }
        return if (isOffRoute) {
            "Rerouted. $prefix$instruction"
        } else {
            "$prefix$instruction"
        }
    }
    val heading = cardinalDirection(headingDegrees)
    return if (isOffRoute) {
        "Off route detected. Rebuilding toward ${nextCheckpoint.title} via $heading."
    } else {
        "Head $heading toward ${nextCheckpoint.title}"
    }
}

private fun buildRouteSecondaryDetail(
    destination: MapPlaceSelection,
    waypoints: List<MapPlaceSelection>,
    snappedPoint: Point?,
    offRouteDistanceMeters: Double?,
    destinationDistanceMeters: Double,
    maneuvers: List<NativeRouteManeuverUi>,
): String = buildString {
    val nextInstruction = maneuvers.drop(1).firstOrNull()
    when {
        nextInstruction != null -> {
            append("Then ")
            nextInstruction.distanceLabel.takeIf(String::isNotBlank)?.let { append("$it to ") }
            append(nextInstruction.instruction)
        }

        waypoints.isNotEmpty() -> {
            append("Via ")
            append(waypoints.joinToString(", ") { it.title })
            append(" before arriving at ")
            append(destination.title)
        }

        else -> append("Continue for ${formatDistanceLabel(destinationDistanceMeters)} and arrive at ${destination.title}")
    }
    snappedPoint?.let {
        append(" | Snapped to route")
    }
    if (offRouteDistanceMeters != null && offRouteDistanceMeters > 1.0) {
        append(" | Deviation ${formatDistanceLabel(offRouteDistanceMeters)}")
    }
}

private fun buildRouteFacts(
    telemetry: GpsTelemetry,
    routeMode: MapRouteMode,
    snappedPoint: Point?,
    isOffRoute: Boolean,
    offRouteDistanceMeters: Double?,
    remainingDistanceMeters: Double,
    routeDistanceMeters: Double,
    headingDegrees: Double,
): List<NativeRouteFactUi> = buildList {
    add(NativeRouteFactUi(label = "Bearing", value = "${headingDegrees.toInt()}° ${cardinalDirection(headingDegrees)}"))
    if (routeDistanceMeters > 1.0) {
        val progressPercent = ((1.0 - (remainingDistanceMeters / routeDistanceMeters)) * 100.0)
            .coerceIn(0.0, 100.0)
            .toInt()
        add(NativeRouteFactUi(label = "Progress", value = "$progressPercent%"))
    }
    add(NativeRouteFactUi(label = "Mode", value = routeMode.label))
    add(NativeRouteFactUi(label = "Remain", value = formatDistanceLabel(remainingDistanceMeters)))
    add(
        NativeRouteFactUi(
            label = "Track",
            value = when {
                isOffRoute -> "Off route"
                snappedPoint != null -> "Snapped"
                else -> "Raw GPS"
            },
        ),
    )
    if (isOffRoute && offRouteDistanceMeters != null) {
        add(NativeRouteFactUi(label = "Offset", value = formatDistanceLabel(offRouteDistanceMeters)))
    }
    telemetry.speedMetersPerSecond?.let { speed ->
        add(NativeRouteFactUi(label = "Speed", value = "${max(1, (speed * 3.6f).toInt())} km/h"))
    }
    telemetry.altitudeMeters?.let { altitude ->
        add(NativeRouteFactUi(label = "Altitude", value = "${altitude.toInt()} m"))
    }
}

private fun buildRouteManeuvers(
    progressPoint: Point,
    waypoints: List<MapPlaceSelection>,
    destination: MapPlaceSelection,
): List<NativeRouteManeuverUi> {
    val checkpoints = waypoints + destination
    if (checkpoints.isEmpty()) return emptyList()
    val maneuvers = mutableListOf<NativeRouteManeuverUi>()
    var legOrigin = progressPoint
    checkpoints.dropLast(1).forEachIndexed { index, checkpoint ->
        val vector = calculateNavigationVector(
            latitudeA = legOrigin.latitude(),
            longitudeA = legOrigin.longitude(),
            latitudeB = checkpoint.latitude,
            longitudeB = checkpoint.longitude,
        )
        maneuvers += NativeRouteManeuverUi(
            distanceLabel = formatDistanceLabel(vector.distanceMeters),
            instruction = if (index == 0) "Proceed to ${checkpoint.title}" else "Continue to ${checkpoint.title}",
            laneGuidance = "Stay on route toward ${checkpoint.title}",
        )
        legOrigin = Point.fromLngLat(checkpoint.longitude, checkpoint.latitude)
    }
    val arrivalVector = calculateNavigationVector(
        latitudeA = legOrigin.latitude(),
        longitudeA = legOrigin.longitude(),
        latitudeB = destination.latitude,
        longitudeB = destination.longitude,
    )
    if (waypoints.isEmpty()) {
        maneuvers += NativeRouteManeuverUi(
            distanceLabel = formatDistanceLabel(arrivalVector.distanceMeters),
            instruction = "Proceed to ${destination.title}",
            laneGuidance = "Stay on route toward ${destination.title}",
        )
    }
    maneuvers += NativeRouteManeuverUi(
        distanceLabel = if (waypoints.isEmpty()) "" else formatDistanceLabel(arrivalVector.distanceMeters),
        instruction = "Arrive at ${destination.title}",
        laneGuidance = if (waypoints.isEmpty()) "" else "Final approach",
    )
    return maneuvers
}

private data class RouteVariant(
    val label: String,
    val curvatureFactor: Double,
)

private fun routeCurvatureMeters(
    distanceMeters: Double,
    curvatureFactor: Double,
    segmentIndex: Int,
    routeMode: MapRouteMode,
): Double {
    val amplitude = when (routeMode) {
        MapRouteMode.Drive -> 1.0
        MapRouteMode.Cycle -> 0.85
        MapRouteMode.Hike -> 0.65
        MapRouteMode.Walk -> 0.55
    }
    val segmentScale = if (segmentIndex % 2 == 0) 1.0 else 0.62
    return min(max(distanceMeters * curvatureFactor * amplitude * segmentScale, -420.0), 420.0)
        .let { curvature ->
            if (abs(curvature) < 18.0 && distanceMeters > 80.0) {
                18.0 * curvature.sign()
            } else {
                curvature
            }
        }
}

private fun Double.sign(): Double = when {
    this < 0.0 -> -1.0
    this > 0.0 -> 1.0
    else -> 0.0
}

private fun buildRoutePoints(
    startLatitude: Double,
    startLongitude: Double,
    endLatitude: Double,
    endLongitude: Double,
    curvatureMeters: Double,
): List<Point> {
    val deltaLatitude = endLatitude - startLatitude
    val deltaLongitude = endLongitude - startLongitude
    if (abs(deltaLatitude) < 0.0002 && abs(deltaLongitude) < 0.0002) {
        return listOf(
            Point.fromLngLat(startLongitude, startLatitude),
            Point.fromLngLat(endLongitude, endLatitude),
        )
    }

    val midLatitude = (startLatitude + endLatitude) / 2.0
    val midLongitude = (startLongitude + endLongitude) / 2.0
    val directionRadians = atan2(deltaLatitude, deltaLongitude)
    val offsetRadians = directionRadians + Math.PI / 2.0
    val metersPerDegreeLatitude = 111_320.0
    val metersPerDegreeLongitude = metersPerDegreeLatitude * cos(Math.toRadians(midLatitude)).coerceAtLeast(0.15)
    val offsetLatitude = sin(offsetRadians) * curvatureMeters / metersPerDegreeLatitude
    val offsetLongitude = cos(offsetRadians) * curvatureMeters / metersPerDegreeLongitude

    return listOf(
        Point.fromLngLat(startLongitude, startLatitude),
        Point.fromLngLat(
            startLongitude + (deltaLongitude * 0.30) + (offsetLongitude * 0.55),
            startLatitude + (deltaLatitude * 0.30) + (offsetLatitude * 0.55),
        ),
        Point.fromLngLat(
            midLongitude + offsetLongitude,
            midLatitude + offsetLatitude,
        ),
        Point.fromLngLat(
            startLongitude + (deltaLongitude * 0.72) + (offsetLongitude * 0.30),
            startLatitude + (deltaLatitude * 0.72) + (offsetLatitude * 0.30),
        ),
        Point.fromLngLat(endLongitude, endLatitude),
    )
}

private fun buildManeuverArrow(routePoints: List<Point>): FeatureCollection {
    if (routePoints.size < 3) return emptyRouteFeatureCollection()
    val tip = routePoints[2]
    val previous = routePoints[1]
    val directionRadians = atan2(tip.latitude() - previous.latitude(), tip.longitude() - previous.longitude())
    val arrowLength = 16.0
    val left = offsetPoint(tip, directionRadians + Math.toRadians(155.0), arrowLength)
    val right = offsetPoint(tip, directionRadians - Math.toRadians(155.0), arrowLength)
    return FeatureCollection.fromFeatures(
        listOf(
            Feature.fromGeometry(
                LineString.fromLngLats(
                    listOf(left, tip, right),
                ),
            ),
        ),
    )
}

private fun emptyRouteFeatureCollection(): FeatureCollection = FeatureCollection.fromFeatures(emptyList<Feature>())

private fun offsetPoint(
    origin: Point,
    bearingRadians: Double,
    meters: Double,
): Point {
    val metersPerDegreeLatitude = 111_320.0
    val metersPerDegreeLongitude = metersPerDegreeLatitude * cos(Math.toRadians(origin.latitude())).coerceAtLeast(0.15)
    val latitude = origin.latitude() + (sin(bearingRadians) * meters / metersPerDegreeLatitude)
    val longitude = origin.longitude() + (cos(bearingRadians) * meters / metersPerDegreeLongitude)
    return Point.fromLngLat(longitude, latitude)
}

private fun projectPointOntoRoute(
    point: Point,
    routePoints: List<Point>,
): RouteProjection? {
    if (routePoints.size < 2) return null
    var bestProjection: RouteProjection? = null
    routePoints.zipWithNext().forEach { (segmentStart, segmentEnd) ->
        val candidate = projectPointOntoSegment(point, segmentStart, segmentEnd)
        if (bestProjection == null || candidate.distanceMeters < checkNotNull(bestProjection).distanceMeters) {
            bestProjection = candidate
        }
    }
    return bestProjection
}

private fun projectPointOntoSegment(
    point: Point,
    segmentStart: Point,
    segmentEnd: Point,
): RouteProjection {
    val referenceLatitude = (segmentStart.latitude() + segmentEnd.latitude()) / 2.0
    val metersPerDegreeLatitude = 111_320.0
    val metersPerDegreeLongitude = metersPerDegreeLatitude * cos(Math.toRadians(referenceLatitude)).coerceAtLeast(0.15)

    val startX = segmentStart.longitude() * metersPerDegreeLongitude
    val startY = segmentStart.latitude() * metersPerDegreeLatitude
    val endX = segmentEnd.longitude() * metersPerDegreeLongitude
    val endY = segmentEnd.latitude() * metersPerDegreeLatitude
    val pointX = point.longitude() * metersPerDegreeLongitude
    val pointY = point.latitude() * metersPerDegreeLatitude
    val deltaX = endX - startX
    val deltaY = endY - startY
    val segmentLengthSquared = (deltaX * deltaX) + (deltaY * deltaY)
    if (segmentLengthSquared <= 0.0001) {
        return RouteProjection(
            point = segmentStart,
            distanceMeters = haversineDistanceMeters(
                latitudeA = point.latitude(),
                longitudeA = point.longitude(),
                latitudeB = segmentStart.latitude(),
                longitudeB = segmentStart.longitude(),
            ),
        )
    }
    val projectionRatio = (((pointX - startX) * deltaX) + ((pointY - startY) * deltaY)) / segmentLengthSquared
    val clampedRatio = projectionRatio.coerceIn(0.0, 1.0)
    val projectedX = startX + (deltaX * clampedRatio)
    val projectedY = startY + (deltaY * clampedRatio)
    val projectedPoint = Point.fromLngLat(
        projectedX / metersPerDegreeLongitude,
        projectedY / metersPerDegreeLatitude,
    )
    return RouteProjection(
        point = projectedPoint,
        distanceMeters = haversineDistanceMeters(
            latitudeA = point.latitude(),
            longitudeA = point.longitude(),
            latitudeB = projectedPoint.latitude(),
            longitudeB = projectedPoint.longitude(),
        ),
    )
}

private fun measureRouteDistance(points: List<Point>): Double = points.zipWithNext().sumOf { (start, end) ->
    haversineDistanceMeters(
        latitudeA = start.latitude(),
        longitudeA = start.longitude(),
        latitudeB = end.latitude(),
        longitudeB = end.longitude(),
    )
}

private fun cardinalDirection(bearingDegrees: Double): String {
    val normalized = ((bearingDegrees % 360.0) + 360.0) % 360.0
    return when (normalized) {
        in 22.5..67.49 -> "northeast"
        in 67.5..112.49 -> "east"
        in 112.5..157.49 -> "southeast"
        in 157.5..202.49 -> "south"
        in 202.5..247.49 -> "southwest"
        in 247.5..292.49 -> "west"
        in 292.5..337.49 -> "northwest"
        else -> "north"
    }
}

private fun offRouteThresholdMeters(routeMode: MapRouteMode): Double = when (routeMode) {
    MapRouteMode.Drive -> 36.0
    MapRouteMode.Cycle -> 26.0
    MapRouteMode.Hike -> 20.0
    MapRouteMode.Walk -> 18.0
}

private fun snapThresholdMeters(routeMode: MapRouteMode): Double = when (routeMode) {
    MapRouteMode.Drive -> 28.0
    MapRouteMode.Cycle -> 20.0
    MapRouteMode.Hike -> 16.0
    MapRouteMode.Walk -> 14.0
}

private fun formatDistanceLabel(distanceMeters: Double): String = when {
    distanceMeters >= 1_000.0 -> String.format(java.util.Locale.US, "%.1f km", distanceMeters / 1_000.0)
    else -> "${distanceMeters.toInt().coerceAtLeast(1)} m"
}

private fun GpsTelemetry.toRuntimeLocationSnapshot(): LocationSnapshot? {
    val latitude = latitude ?: return null
    val longitude = longitude ?: return null
    return LocationSnapshot(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracyMeters,
        capturedAtEpochMillis = lastFixEpochMillis ?: System.currentTimeMillis(),
        altitudeMeters = altitudeMeters,
    )
}
