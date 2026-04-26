package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.data.db.dao.MeshPathPointDao
import com.vasyl.survivalai.core.data.db.dao.MeshPeerDao
import com.vasyl.survivalai.core.data.db.entity.MeshPathPointEntity
import com.vasyl.survivalai.core.data.db.entity.MeshPeerEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshMapRepositoryTest {
    @Test
    fun `contact path is hidden until local path tracking is also enabled`() = runBlocking {
        val repository = meshMapRepository(
            preferences = AppPreferences(
                meshLocalPeerId = "local",
                meshDisplayName = "Local",
                meshLocationSharingEnabled = true,
                meshPathTrackingEnabled = false,
            ),
            peers = listOf(contactPeer(pathTrackingEnabled = true)),
            points = contactPathPoints(),
        )

        val overlay = repository.observeOverlayState().first()

        assertEquals(listOf("peer"), overlay.contacts.map { it.peerId })
        assertTrue(overlay.paths.none { path -> path.peerId == "peer" })
    }

    @Test
    fun `contact path is rendered when both sides enable location and path tracking`() = runBlocking {
        val repository = meshMapRepository(
            preferences = AppPreferences(
                meshLocalPeerId = "local",
                meshDisplayName = "Local",
                meshLocationSharingEnabled = true,
                meshPathTrackingEnabled = true,
            ),
            peers = listOf(contactPeer(pathTrackingEnabled = true)),
            points = contactPathPoints(),
        )

        val overlay = repository.observeOverlayState().first()

        assertEquals(listOf("peer"), overlay.contacts.map { it.peerId })
        assertEquals(listOf("peer"), overlay.paths.map { it.peerId })
        assertEquals(2, overlay.paths.single().points.size)
    }

    @Test
    fun `local path is rendered when local path tracking is enabled`() = runBlocking {
        val repository = meshMapRepository(
            preferences = AppPreferences(
                meshLocalPeerId = "local",
                meshDisplayName = "Local",
                meshPathTrackingEnabled = true,
            ),
            peers = emptyList(),
            points = listOf(
                pathPoint(peerId = "local", latitude = 43.0, longitude = -79.0, capturedAtMs = 1_000L, isLocalUser = true),
                pathPoint(peerId = "local", latitude = 43.1, longitude = -79.1, capturedAtMs = 2_000L, isLocalUser = true),
            ),
        )

        val overlay = repository.observeOverlayState().first()

        assertEquals(listOf("local"), overlay.paths.map { it.peerId })
        assertTrue(overlay.paths.single().isLocalUser)
    }

    private fun meshMapRepository(
        preferences: AppPreferences,
        peers: List<MeshPeerEntity>,
        points: List<MeshPathPointEntity>,
    ) = MeshMapRepository(
        peerDao = FakeMeshPeerDao(peers),
        pathPointDao = FakeMeshPathPointDao(points),
        preferencesRepository = FakeMeshPreferencesRepository(preferences),
    )

    private fun contactPeer(pathTrackingEnabled: Boolean) = MeshPeerEntity(
        peerId = "peer",
        displayName = "Ranger",
        alias = null,
        transportType = "BLE",
        publicKeyBytes = null,
        firstSeenAtMs = 500L,
        lastSeenAtMs = 2_000L,
        trustState = "TRUSTED",
        isNearby = true,
        capabilities = null,
        contactState = "CONTACT",
        contactColor = "#7CD6D1",
        signalQuality = "Strong",
        locationSharingEnabled = true,
        pathTrackingEnabled = pathTrackingEnabled,
        lastLatitude = 43.2,
        lastLongitude = -79.2,
        lastLocationAtMs = 2_000L,
    )

    private fun contactPathPoints() = listOf(
        pathPoint(peerId = "peer", latitude = 43.0, longitude = -79.0, capturedAtMs = 1_000L),
        pathPoint(peerId = "peer", latitude = 43.2, longitude = -79.2, capturedAtMs = 2_000L),
    )

    private fun pathPoint(
        peerId: String,
        latitude: Double,
        longitude: Double,
        capturedAtMs: Long,
        isLocalUser: Boolean = false,
    ) = MeshPathPointEntity(
        peerId = peerId,
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = null,
        altitudeMeters = null,
        capturedAtMs = capturedAtMs,
        receivedAtMs = capturedAtMs,
        isLocalUser = isLocalUser,
    )
}

private class FakeMeshPeerDao(
    private val peers: List<MeshPeerEntity>,
) : MeshPeerDao {
    override fun observeNearbyPeers(): Flow<List<MeshPeerEntity>> = MutableStateFlow(peers.filter { it.isNearby })
    override fun observeAllPeers(): Flow<List<MeshPeerEntity>> = MutableStateFlow(peers)
    override fun observeContacts(): Flow<List<MeshPeerEntity>> =
        MutableStateFlow(peers.filter { it.contactState in setOf("CONTACT", "PENDING") })

    override suspend fun getPeerById(peerId: String): MeshPeerEntity? = peers.firstOrNull { it.peerId == peerId }
    override suspend fun getNearbyPeers(): List<MeshPeerEntity> = peers.filter { it.isNearby }
    override suspend fun getContacts(): List<MeshPeerEntity> = peers.filter { it.contactState == "CONTACT" }
    override suspend fun getPeersByDisplayName(displayName: String): List<MeshPeerEntity> =
        peers.filter { it.displayName.equals(displayName, ignoreCase = true) }

    override suspend fun getPendingByDisplayName(displayName: String): MeshPeerEntity? =
        peers.firstOrNull { it.contactState == "PENDING" && it.displayName.equals(displayName, ignoreCase = true) }

    override suspend fun upsertPeer(peer: MeshPeerEntity) = Unit
    override suspend fun markAllPeersUnavailable() = Unit
    override suspend fun deletePeer(peerId: String) = Unit
    override suspend fun clearAll() = Unit
}

private class FakeMeshPathPointDao(
    private val points: List<MeshPathPointEntity>,
) : MeshPathPointDao {
    override fun observeAll(): Flow<List<MeshPathPointEntity>> = MutableStateFlow(points)
    override fun observeForPeer(peerId: String): Flow<List<MeshPathPointEntity>> =
        MutableStateFlow(points.filter { it.peerId == peerId })

    override suspend fun getForPeer(peerId: String): List<MeshPathPointEntity> = points.filter { it.peerId == peerId }
    override suspend fun insert(point: MeshPathPointEntity): Long = 0L
    override suspend fun clearPeer(peerId: String) = Unit
    override suspend fun clearAll() = Unit
    override suspend fun trimPeer(peerId: String, maxPoints: Int) = Unit
}

private class FakeMeshPreferencesRepository(
    private val preferences: AppPreferences,
) : AppPreferencesRepository {
    override fun observePreferences(): Flow<AppPreferences> = MutableStateFlow(preferences)
    override suspend fun setOnboardingComplete(complete: Boolean) = Unit
    override suspend fun setLastChatMode(mode: String) = Unit
    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit
    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit
    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? = null
    override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit
    override suspend fun setSelectedMapPackId(packId: String) = Unit
    override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit
    override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit
    override suspend fun setPlantIdAssetState(
        installState: PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) = Unit

    override suspend fun clearPlantIdAssetState() = Unit
    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit
    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit
    override suspend fun setSavedMapViewport(viewport: SavedMapViewport?) = Unit
    override suspend fun setFollowGpsOnMaps(enabled: Boolean) = Unit
    override suspend fun setHeadingUpOnMaps(enabled: Boolean) = Unit
    override suspend fun setShowGridOnMaps(enabled: Boolean) = Unit
    override suspend fun setMapLabelLocaleCode(code: String) = Unit
    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) = Unit
    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) = Unit
}
