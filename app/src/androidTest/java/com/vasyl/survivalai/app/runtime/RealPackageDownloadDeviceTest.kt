package com.vasyl.survivalai.app.runtime

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.app.di.RuntimePackageEntryPoint
import com.vasyl.survivalai.app.testing.prepareConnectedDeviceForUiTest
import com.vasyl.survivalai.app.testing.RealDownloadTest
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.MapSourceOptionSummary
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RealDownloadTest
@RunWith(AndroidJUnit4::class)
class RealPackageDownloadDeviceTest {

    @Before
    fun prepareDevice() {
        prepareConnectedDeviceForUiTest()
    }

    @Test
    fun downloadsLocationMapAndAgentModelThenPromptsRuntime() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = runtimeEntryPoint(context.applicationContext)
        val deviceLocation = readLastKnownDeviceLocation(context)
            ?: error("Android did not expose a last-known location for map selection.")

        Log.i(TAG, "Using Android location ${deviceLocation.latitude},${deviceLocation.longitude} from ${deviceLocation.provider}.")
        val installedMapTitle = downloadAndInstallLocationMap(entryPoint, deviceLocation)
        val agentPack = downloadAndInstallAgentModel(entryPoint)
        activateRealAgent(entryPoint, agentPack.id)

        val activeAgent = entryPoint.agentRepository().observeActiveAgent().first()
        assertNotNull("Expected a real downloaded Agent to be active before prompting.", activeAgent)
        val smokeResult = entryPoint.modelSmokeTestService().run(
            agent = activeAgent!!,
            runtimeSettings = LlmRuntimeSettings(
                maxOutputTokens = 24,
                contextSizeOverride = 1024,
            ),
            timeoutMillis = REAL_DEVICE_AGENT_PROMPT_TIMEOUT_MS,
        )

        assertTrue(
            "Expected downloaded Agent model to answer prompt. " +
                "Map=$installedMapTitle, model=${agentPack.fileName}, smoke=${smokeResult.summary}, " +
                "preview=${smokeResult.responsePreview}",
            smokeResult.success,
        )
        assertTrue(
            "Expected smoke prompt to return a visible model response.",
            smokeResult.responsePreview.isNotBlank(),
        )
    }

    private suspend fun downloadAndInstallLocationMap(
        entryPoint: RuntimePackageEntryPoint,
        location: DeviceLocation,
    ): String {
        val regionalCatalogRepository = entryPoint.mapsRegionalCatalogRepository()
        val sourcePack = regionalCatalogRepository.fetchCatalog().sourcePacks.firstOrNull { pack ->
            pack.category == PackCategory.Maps &&
                pack.deliveryMode == PackStoreDeliveryMode.ExternalCatalog
        } ?: error("No regional map source pack is available in Package Store catalog.")
        val options = regionalCatalogRepository.fetchOptions(sourcePack.id)
        val selectedOption = selectMapOptionForLocation(options, location)
            ?: error("No map source option matched Android location ${location.latitude},${location.longitude}.")
        val existingMap = entryPoint.packsRepository().observeMapPacks().first().firstOrNull { pack ->
            pack.id == selectedOption.generatedPackId && pack.localPath.isNotBlank() && File(pack.localPath).exists()
        }
        if (existingMap != null) {
            Log.i(TAG, "Reusing installed ${selectedOption.title} map overlay at ${existingMap.localPath}.")
            return selectedOption.title
        }

        Log.i(TAG, "Selected ${selectedOption.title} map overlay for Android location.")
        val result = regionalCatalogRepository.installOption(selectedOption) { progress ->
            progress?.let { Log.i(TAG, "Map download ${(it * 100f).toInt()}% for ${selectedOption.title}.") }
        }
        assertTrue("Map download/install failed: ${result.message}", result.success)

        val catalogState = entryPoint.mapPackLifecycleManager().observeCatalogState().first()
        val installedPack = catalogState.packs.firstOrNull { it.pack.id == selectedOption.generatedPackId }
        assertNotNull("Expected ${selectedOption.title} map pack to be registered after install.", installedPack)
        assertTrue(
            "Expected ${selectedOption.title} map pack to be renderable. " +
                "Errors=${installedPack!!.descriptor.validationErrors}",
            installedPack.descriptor.isRenderable,
        )
        return selectedOption.title
    }

    private suspend fun downloadAndInstallAgentModel(entryPoint: RuntimePackageEntryPoint): PackStoreSummary {
        val packageStoreRepository = entryPoint.packageStoreRepository()
        val agentPack = packageStoreRepository.fetchCatalog().firstOrNull { pack ->
            pack.id == DEFAULT_AGENT_PACK_ID
        } ?: error("Default Agent model pack is missing from Package Store catalog.")
        val existingAgentPack = entryPoint.packsRepository().observePacks().first().firstOrNull { pack ->
            pack.id == agentPack.id && pack.localPath.isNotBlank() && File(pack.localPath).exists()
        }
        if (existingAgentPack != null) {
            Log.i(TAG, "Reusing installed Agent model at ${existingAgentPack.localPath}.")
            return agentPack
        }

        val downloadedFile = packageStoreRepository.downloadToCache(agentPack, progressLogger("Agent model"))
        try {
            val install = entryPoint.packsRepository().installPackageStorePack(
                pack = agentPack,
                downloadedFile = downloadedFile,
                source = PackSource.PackageStore,
                modality = ModelModality.Text,
                modelFamily = "Qwen2.5",
                quantization = "Q4_K_M",
                recommendationReason = "Real-device Package Store runtime validation.",
            )
            assertTrue("Agent model install failed: ${install.errorMessage}", install.isSuccess)
            return agentPack
        } finally {
            downloadedFile.deleteDownloadedPayload()
        }
    }

    private suspend fun activateRealAgent(entryPoint: RuntimePackageEntryPoint, packId: String) {
        val agentRepository = entryPoint.agentRepository()
        val agentId = agentRepository.createAgent(
            packId = packId,
            name = "Real Device Agent",
            personaPreset = AgentPersonaPreset.Survivalist,
            personaDetails = AgentPersonaPreset.Survivalist.summary,
            customInstructions = "Keep responses short during device smoke tests.",
        )
        agentRepository.setActiveAgent(agentId)
        val activeAgent = agentRepository.observeActiveAgent().first()
        assertNotNull("Expected active Agent after model activation.", activeAgent)
        val report = entryPoint.modelPreflightService().inspect(
            modelPath = activeAgent!!.packLocalPath,
            modelFileName = activeAgent.packFileName,
        )
        assertTrue("Expected downloaded model preflight readiness but got: ${report.summary}", report.ready)
    }

    private fun selectMapOptionForLocation(
        options: List<MapSourceOptionSummary>,
        location: DeviceLocation,
    ): MapSourceOptionSummary? {
        val preferredTitles = preferredMapTitlesFor(location)
        return preferredTitles.firstNotNullOfOrNull { title ->
            options.firstOrNull { option -> option.title.equals(title, ignoreCase = true) }
        } ?: options.firstOrNull { option -> option.title.equals("Canada", ignoreCase = true) }
    }

    private fun preferredMapTitlesFor(location: DeviceLocation): List<String> = when {
        location.latitude in 44.0..63.0 && location.longitude in -80.5..-57.0 -> listOf("Quebec", "Canada")
        location.latitude in 41.0..57.0 && location.longitude in -95.5..-74.0 -> listOf("Ontario", "Canada")
        location.latitude in 24.0..50.0 && location.longitude in -125.0..-66.0 -> listOf("United States")
        location.latitude in 41.0..84.0 && location.longitude in -142.0..-52.0 -> listOf("Canada")
        else -> listOf("Canada", "United States")
    }

    @SuppressLint("MissingPermission")
    private fun readLastKnownDeviceLocation(context: Context): DeviceLocation? {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        instrumentation.uiAutomation.adoptShellPermissionIdentity(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        return try {
            locationManager.getProviders(true)
                .mapNotNull { provider ->
                    runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
                        ?.let { location ->
                            DeviceLocation(
                                provider = provider,
                                latitude = location.latitude,
                                longitude = location.longitude,
                                accuracyMeters = location.accuracy,
                                elapsedRealtimeNanos = location.elapsedRealtimeNanos,
                            )
                        }
                }
                .sortedWith(
                    compareByDescending<DeviceLocation> { it.elapsedRealtimeNanos }
                        .thenBy { it.accuracyMeters },
                )
                .firstOrNull()
        } finally {
            instrumentation.uiAutomation.dropShellPermissionIdentity()
        }
    }

    private fun runtimeEntryPoint(appContext: Context): RuntimePackageEntryPoint =
        EntryPointAccessors.fromApplication(appContext, RuntimePackageEntryPoint::class.java)

    private fun progressLogger(label: String): (Long, Long?) -> Unit {
        var lastBucket = -1
        return logger@ { downloadedBytes, totalBytes ->
            val total = totalBytes?.takeIf { it > 0L } ?: return@logger
            val bucket = ((downloadedBytes * 100L) / total).toInt() / 10
            if (bucket != lastBucket) {
                lastBucket = bucket
                Log.i(TAG, "$label download ${bucket * 10}% ($downloadedBytes/$total bytes).")
            }
        }
    }

    private fun File.deleteDownloadedPayload() {
        if (!exists()) return
        if (isDirectory) {
            deleteRecursively()
        } else {
            delete()
        }
    }

    private data class DeviceLocation(
        val provider: String,
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float,
        val elapsedRealtimeNanos: Long,
    )

    private companion object {
        const val TAG = "RealPackageDownloadDeviceTest"
        const val DEFAULT_AGENT_PACK_ID = "agent-insight-survival-companion-q4"
        const val REAL_DEVICE_AGENT_PROMPT_TIMEOUT_MS = 10 * 60 * 1_000L
    }
}
