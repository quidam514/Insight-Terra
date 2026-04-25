package com.vasyl.survivalai.feature.meshchat.transport.ble

import android.bluetooth.le.AdvertiseCallback
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PlantAssetInstallState
import com.vasyl.survivalai.core.common.model.SavedMapViewport
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportAvailability
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BleMeshTransportManagerTest {
    @Test
    fun `advertising failure does not make scanner availability fail`() {
        val context = RuntimeEnvironment.getApplication()
        val manager = BleMeshTransportManager(
            context = context,
            identityManager = FakeMeshIdentityManager,
            permissionManager = BleMeshPermissionManager(context),
            preferencesRepository = FakePreferencesRepository,
        )
        manager.forceAvailability(MeshTransportAvailability.Ready(isScanning = true))

        manager.advertiseCallbackForTest().onStartFailure(AdvertiseCallback.ADVERTISE_FAILED_FEATURE_UNSUPPORTED)

        assertTrue(manager.availability.value is MeshTransportAvailability.Ready)
    }
}

private fun BleMeshTransportManager.forceAvailability(availability: MeshTransportAvailability) {
    val field = javaClass.getDeclaredField("_availability")
    field.isAccessible = true
    @Suppress("UNCHECKED_CAST")
    (field.get(this) as MutableStateFlow<MeshTransportAvailability>).value = availability
}

private fun BleMeshTransportManager.advertiseCallbackForTest(): AdvertiseCallback {
    val field = javaClass.getDeclaredField("advertiseCallback")
    field.isAccessible = true
    return field.get(this) as AdvertiseCallback
}

private object FakeMeshIdentityManager : MeshIdentityManager {
    override val localPeerId: String = "local-peer"
    override val displayName: String = "Local Peer"
    override val publicKey: ByteArray = byteArrayOf()
    override fun sign(payload: ByteArray): ByteArray = payload
    override fun verify(payload: ByteArray, signature: ByteArray?, publicKey: ByteArray?): Boolean = true
}

private object FakePreferencesRepository : AppPreferencesRepository {
    override fun observePreferences() = flowOf(AppPreferences())
    override suspend fun setOnboardingComplete(complete: Boolean) = Unit
    override suspend fun setLastChatMode(mode: String) = Unit
    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit
    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit
    override suspend fun consumeLegacyAgentConfiguration() = null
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
    override suspend fun setMeshProfile(
        localPeerId: String?,
        displayName: String?,
        scanningEnabled: Boolean?,
        discoverableEnabled: Boolean?,
        locationSharingEnabled: Boolean?,
        pathTrackingEnabled: Boolean?,
        retentionDays: Int?,
    ) = Unit
    override suspend fun setLlmRuntimeSettings(settings: LlmRuntimeSettings) = Unit
    override suspend fun setChatDraftState(
        activeSessionId: Long?,
        draftInput: String,
        draftAttachments: List<DraftChatAttachment>,
    ) = Unit
}
