package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.LocationSnapshot
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class MeshMapContact(
    val peerId: String,
    val username: String,
    val color: String,
    val latitude: Double,
    val longitude: Double,
    val lastLocationAtMs: Long,
    val lastSeenAtMs: Long,
    val isNearby: Boolean,
    val signalQuality: String,
)

data class MeshMapPath(
    val peerId: String,
    val username: String,
    val color: String,
    val points: List<LocationSnapshot>,
    val isLocalUser: Boolean,
)

data class MeshMapOverlayState(
    val contacts: List<MeshMapContact> = emptyList(),
    val paths: List<MeshMapPath> = emptyList(),
)

@Singleton
class MeshMapRepository @Inject constructor(
    private val peerDao: MeshPeerDao,
    private val pathPointDao: MeshPathPointDao,
    private val preferencesRepository: AppPreferencesRepository,
) {
    fun observeOverlayState(): Flow<MeshMapOverlayState> = combine(
        preferencesRepository.observePreferences(),
        peerDao.observeContacts(),
        pathPointDao.observeAll(),
    ) { preferences, peers, points ->
        val ownSharingEnabled = preferences.meshLocationSharingEnabled
        val ownPathEnabled = preferences.meshPathTrackingEnabled
        val localPeerId = preferences.meshLocalPeerId
        val visibleContacts = if (ownSharingEnabled) {
            peers.filter { peer ->
                peer.contactState == "CONTACT" &&
                    peer.locationSharingEnabled &&
                    peer.lastLatitude != null &&
                    peer.lastLongitude != null &&
                    peer.lastLocationAtMs != null
            }
        } else {
            emptyList()
        }
        val contactById = visibleContacts.associateBy { it.peerId }
        val contactPaths = if (ownPathEnabled) {
            points
                .filter { point -> point.peerId in contactById && contactById.getValue(point.peerId).pathTrackingEnabled }
                .groupBy { it.peerId }
                .mapNotNull { (peerId, peerPoints) ->
                    val peer = contactById[peerId] ?: return@mapNotNull null
                    MeshMapPath(
                        peerId = peer.peerId,
                        username = peer.alias ?: peer.displayName,
                        color = peer.contactColor ?: meshContactColor(peer.peerId),
                        points = peerPoints.map { point ->
                            LocationSnapshot(
                                latitude = point.latitude,
                                longitude = point.longitude,
                                accuracyMeters = point.accuracyMeters,
                                capturedAtEpochMillis = point.capturedAtMs,
                                altitudeMeters = point.altitudeMeters,
                            )
                        },
                        isLocalUser = false,
                    )
                }
        } else {
            emptyList()
        }
        val localPath = if (ownPathEnabled && localPeerId.isNotBlank()) {
            points.filter { it.peerId == localPeerId && it.isLocalUser }
                .takeIf { it.isNotEmpty() }
                ?.let { localPoints ->
                    MeshMapPath(
                        peerId = localPeerId,
                        username = preferences.meshDisplayName,
                        color = "#7EE0BE",
                        points = localPoints.map { point ->
                            LocationSnapshot(
                                latitude = point.latitude,
                                longitude = point.longitude,
                                accuracyMeters = point.accuracyMeters,
                                capturedAtEpochMillis = point.capturedAtMs,
                                altitudeMeters = point.altitudeMeters,
                            )
                        },
                        isLocalUser = true,
                    )
                }
        } else {
            null
        }
        MeshMapOverlayState(
            contacts = visibleContacts.map { peer ->
                MeshMapContact(
                    peerId = peer.peerId,
                    username = peer.alias ?: peer.displayName,
                    color = peer.contactColor ?: meshContactColor(peer.peerId),
                    latitude = checkNotNull(peer.lastLatitude),
                    longitude = checkNotNull(peer.lastLongitude),
                    lastLocationAtMs = checkNotNull(peer.lastLocationAtMs),
                    lastSeenAtMs = peer.lastSeenAtMs,
                    isNearby = peer.isNearby,
                    signalQuality = peer.signalQuality,
                )
            },
            paths = listOfNotNull(localPath) + contactPaths,
        )
    }
}

fun meshContactColor(peerId: String): String {
    val palette = listOf("#7CD6D1", "#E4A45A", "#D97F3D", "#9BCB6B", "#C792EA", "#61C79C", "#F17C8B")
    val index = Math.floorMod(peerId.hashCode(), palette.size)
    return palette[index]
}
