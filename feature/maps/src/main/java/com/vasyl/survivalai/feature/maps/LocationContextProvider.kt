package com.vasyl.survivalai.feature.maps

import com.vasyl.survivalai.core.common.model.calculateNavigationVector
import com.vasyl.survivalai.core.common.model.LocationContextBlock
import com.vasyl.survivalai.core.common.model.RecentMapPlaceSummary
import com.vasyl.survivalai.core.common.model.totalTrailDistanceMeters
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.MapsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

interface LocationContextProvider {
    suspend fun buildLocationBlock(): LocationContextBlock?
}

@Singleton
class DefaultLocationContextProvider @Inject constructor(
    private val mapsRepository: MapsRepository,
    private val gpsTracker: OfflineGpsTracker,
    private val preferencesRepository: AppPreferencesRepository,
) : LocationContextProvider {
    override suspend fun buildLocationBlock(): LocationContextBlock? {
        val preferences = preferencesRepository.observePreferences().first()
        if (!preferences.locationContextEnabled) {
            return null
        }
        val telemetry = gpsTracker.telemetry.value
        val current = gpsTracker.currentSnapshotOrLastKnown()
        val savedLocations = mapsRepository.observeSavedLocations().first()
        val backtrackTrail = mapsRepository.observeBacktrackTrail().value
        val navigationOverride = mapsRepository.observeNavigationOverride().value
        val savedTracks = mapsRepository.observeSavedTracks().first()
        val nearest = if (current == null) {
            savedLocations.firstOrNull()
        } else {
            savedLocations.minByOrNull { saved ->
                calculateNavigationVector(
                    latitudeA = current.latitude,
                    longitudeA = current.longitude,
                    latitudeB = saved.latitude,
                    longitudeB = saved.longitude,
                ).distanceMeters
            }
        }
        val activeTarget = savedLocations.firstOrNull { it.id == preferences.activeNavigationTargetId }
        val activeTargetContext = activeTarget?.let { savedTarget ->
            NavigationContextTarget(
                title = savedTarget.title,
                latitude = savedTarget.latitude,
                longitude = savedTarget.longitude,
            )
        } ?: navigationOverride?.toNavigationContextTarget()

        if (current == null && nearest == null && activeTargetContext == null && backtrackTrail.isEmpty() && savedTracks.isEmpty()) {
            return null
        }

        return LocationContextBlock(
            title = "Location",
            content = buildString {
                appendLine("Status: ${telemetry.statusLabel}")
                current?.let {
                    appendLine("Current fix:")
                    appendLine("lat=${it.latitude}, lon=${it.longitude}")
                    appendLine("accuracy=${it.accuracyMeters ?: 0f}m")
                    appendLine("capturedAt=${it.capturedAtEpochMillis}")
                    appendLine("satellites=${telemetry.satellitesUsed}/${telemetry.satellitesInView}")
                } ?: appendLine("Current fix unavailable.")
                nearest?.let {
                    appendLine("Nearest saved note:")
                    appendLine("${it.title}: ${it.note}")
                }
                activeTargetContext?.let { target ->
                    appendLine("Active navigation target:")
                    appendLine("${target.title} @ ${target.latitude}, ${target.longitude}")
                    if (current != null) {
                        val vector = calculateNavigationVector(
                            latitudeA = current.latitude,
                            longitudeA = current.longitude,
                            latitudeB = target.latitude,
                            longitudeB = target.longitude,
                        )
                        appendLine("targetDistanceMeters=${vector.distanceMeters.toInt()}")
                        appendLine("targetBearingDegrees=${vector.bearingDegrees.toInt()}")
                    }
                }
                if (backtrackTrail.isNotEmpty()) {
                    appendLine("Backtrack trail:")
                    appendLine("enabled=${preferences.backtrackEnabled}")
                    appendLine("points=${backtrackTrail.size}")
                    appendLine("trailLengthMeters=${totalTrailDistanceMeters(backtrackTrail).toInt()}")
                }
                if (savedTracks.isNotEmpty()) {
                    appendLine("Saved tracks:")
                    appendLine("count=${savedTracks.size}")
                    appendLine("latest=${savedTracks.first().title}")
                }
            }.trim(),
        )
    }
}

private data class NavigationContextTarget(
    val title: String,
    val latitude: Double,
    val longitude: Double,
)

private fun RecentMapPlaceSummary.toNavigationContextTarget(): NavigationContextTarget = NavigationContextTarget(
    title = title,
    latitude = latitude,
    longitude = longitude,
)
