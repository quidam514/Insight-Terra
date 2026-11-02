package com.vasyl.survivalai.app.runtime

import android.Manifest
import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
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
import com.vasyl.survivalai.core.llm.PromptRequest
import dagger.hilt.android.EntryPointAccessors
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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

        Log.i(
            TAG,
            "Using Android location ${deviceLocation.latitude},${deviceLocation.longitude} " +
                "from ${deviceLocation.provider}.",
        )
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

    @Test
    @Suppress("LongMethod")
    fun downloadsAndInstallsVisionSupportMultipartPack() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = runtimeEntryPoint(context.applicationContext)
        val pack = installDirectPack(
            entryPoint = entryPoint,
            packId = VISION_PACK_ID,
            modality = ModelModality.Vision,
        )

        assertTrue(
            "Expected installed vision payload at ${pack.localPath}.",
            File(pack.localPath).exists(),
        )
        assertTrue(
            "Expected installed vision GGUF payload to be non-empty.",
            File(pack.localPath).length() > 100_000_000L,
        )
        val packageRoot = File(pack.localPath).parentFile ?: error("Vision payload has no parent directory.")
        assertTrue(
            "Expected installed vision package to include its mmproj companion.",
            packageRoot.walkTopDown().any {
                it.name.startsWith("mmproj-", ignoreCase = true) && it.length() > 100_000_000L
            },
        )

        val projector = packageRoot.walkTopDown().firstOrNull {
            it.isFile && it.name.startsWith("mmproj-", ignoreCase = true)
        } ?: error("Installed vision package did not expose an mmproj projector file.")
        val image = createVisionSmokeImage(context)
        val runtime = EntryPointAccessors.fromApplication(
            context.applicationContext,
            RuntimePackageEntryPoint::class.java,
        )
        try {
            val prompt = runtime.promptTemplateLayer().compile(
                modelPath = pack.localPath,
                modelFileName = pack.fileName,
                agentName = "Vision runtime validator",
                systemSections = listOf("Inspect the supplied image and answer briefly."),
                userPrompt = "What simple color is most prominent in this image?",
            )
            val response = withTimeout(VISION_INFERENCE_TIMEOUT_MS) {
                runtime.llamaEngine().generate(
                    PromptRequest(
                        modelPath = pack.localPath,
                        prompt = prompt.userPrompt,
                        systemPrompt = prompt.systemPrompt,
                        imagePaths = listOf(image.absolutePath),
                        useNativeVision = true,
                        visionProjectorPath = projector.absolutePath,
                        runtimeSettings = LlmRuntimeSettings(
                            maxOutputTokens = 16,
                            contextSizeOverride = 2_048,
                        ),
                    ),
                ).toList().joinToString(separator = "")
            }
            assertTrue("Expected native vision inference to return output.", response.isNotBlank())
        } finally {
            runtime.llamaEngine().cancelGeneration()
            image.delete()
        }
    }

    private fun createVisionSmokeImage(context: Context): File {
        val image = File.createTempFile("vision-runtime-smoke-", ".png", context.cacheDir)
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.rgb(52, 104, 64))
        image.outputStream().use { output ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "Could not encode vision smoke image." }
        }
        bitmap.recycle()
        return image
    }

    @Test
    fun downloadsAndInstallsMedicineKnowledgeVaultPack() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = runtimeEntryPoint(context.applicationContext)
        val pack = installDirectPack(entryPoint, MEDICINE_PACK_ID)

        assertTrue("Expected installed medicine ZIM at ${pack.localPath}.", File(pack.localPath).exists())
        assertTrue(
            "Expected installed medicine ZIM to match the published size.",
            File(pack.localPath).length() >= MEDICINE_PACK_SIZE_BYTES,
        )
    }

    @Test
    fun validatesHugeWikipediaPackWithBoundedRangeOnly() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = runtimeEntryPoint(context.applicationContext)
        val pack = entryPoint.packageStoreRepository().fetchCatalog().firstOrNull { it.id == WIKIPEDIA_PACK_ID }
            ?: error("Wikipedia mini pack is missing from Package Store catalog.")
        check(pack.sizeBytes > BOUNDED_WIKIPEDIA_SIZE_THRESHOLD_BYTES) {
            "Expected Wikipedia mini fixture to remain a large archive, got ${pack.sizeBytes} bytes."
        }

        val downloadUrl = URL(pack.downloadUrl.ifBlank { pack.sourceUrl })
        val connection = (downloadUrl.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Range", "bytes=0-$ZIM_HEADER_RANGE_END")
            connectTimeout = 30_000
            readTimeout = 60_000
        }
        try {
            assertTrue(
                "Expected bounded Wikipedia request to return partial content.",
                connection.responseCode == HttpURLConnection.HTTP_PARTIAL,
            )
            val header = ByteArray(ZIM_HEADER_BYTES)
            connection.inputStream.use { input ->
                var offset = 0
                while (offset < header.size) {
                    val read = input.read(header, offset, header.size - offset)
                    if (read < 0) break
                    offset += read
                }
                assertTrue("Expected a complete ZIM header prefix.", offset == header.size)
            }
            assertTrue(
                "Expected Wikipedia archive to start with ZIM magic.",
                header.copyOfRange(0, 3).contentEquals(byteArrayOf(0x5A.toByte(), 0x49.toByte(), 0x4D.toByte())),
            )
            val contentRangeTotal = connection.getHeaderField("Content-Range")
                ?.substringAfter('/', "")
                ?.toLongOrNull()
            val advertisedTotal = contentRangeTotal ?: connection.contentLengthLong
            assertTrue(
                "Expected Wikipedia response to advertise its total archive size.",
                advertisedTotal >= pack.sizeBytes,
            )
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun installDirectPack(
        entryPoint: RuntimePackageEntryPoint,
        packId: String,
        modality: ModelModality? = null,
    ): com.vasyl.survivalai.core.common.model.PackSummary {
        val packageStoreRepository = entryPoint.packageStoreRepository()
        val pack = packageStoreRepository.fetchCatalog().firstOrNull { it.id == packId }
            ?: error("Package Store item $packId is missing from catalog.")
        val existing = entryPoint.packsRepository().observePacks().first().firstOrNull { installed ->
            installed.id == pack.id &&
                isInstalledPayloadValid(installed, pack)
        }
        if (existing != null) {
            Log.i(TAG, "Reusing verified installed ${pack.title} at ${existing.localPath}.")
            return existing
        }

        val downloadedFile = packageStoreRepository.downloadToCache(pack, progressLogger(pack.title))
        try {
            val install = entryPoint.packsRepository().installPackageStorePack(
                pack = pack,
                downloadedFile = downloadedFile,
                source = PackSource.PackageStore,
                modality = modality,
                recommendationReason = "Opt-in real-device Package Store download/install validation.",
            )
            assertTrue("${pack.title} install failed: ${install.errorMessage}", install.isSuccess)
        } finally {
            downloadedFile.deleteDownloadedPayload()
        }
        return entryPoint.packsRepository().observePacks().first().firstOrNull { it.id == pack.id }
            ?: error("${pack.title} did not appear in the installed package catalog.")
    }

    @Suppress("ReturnCount")
    private fun isInstalledPayloadValid(
        installed: com.vasyl.survivalai.core.common.model.PackSummary,
        pack: PackStoreSummary,
    ): Boolean {
        val payload = installed.localPath.takeIf(String::isNotBlank)?.let(::File) ?: return false
        if (!payload.exists()) return false
        if (pack.downloadParts.isEmpty()) {
            return payload.isFile && payload.length() >= pack.sizeBytes
        }
        val packageRoot = payload.parentFile ?: return false
        return payload.isFile &&
            pack.downloadParts.all { part ->
                File(packageRoot, part.fileName).isFile &&
                    File(packageRoot, part.fileName).length() >= part.sizeBytes
            }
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

    @Suppress("ReturnCount")
    @SuppressLint("MissingPermission")
    private fun readLastKnownDeviceLocation(context: Context): DeviceLocation? {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val arguments = InstrumentationRegistry.getArguments()
        val fixtureLatitude = arguments.getString("mapTestLatitude")?.toDoubleOrNull()
        val fixtureLongitude = arguments.getString("mapTestLongitude")?.toDoubleOrNull()
        check((fixtureLatitude == null) == (fixtureLongitude == null)) {
            "mapTestLatitude and mapTestLongitude must be supplied together."
        }
        if (fixtureLatitude != null && fixtureLongitude != null) {
            require(fixtureLatitude.isFinite() && fixtureLatitude in -90.0..90.0) {
                "mapTestLatitude must be finite and between -90 and 90."
            }
            require(fixtureLongitude.isFinite() && fixtureLongitude in -180.0..180.0) {
                "mapTestLongitude must be finite and between -180 and 180."
            }
            Log.i(TAG, "Using instrumentation map coordinate fixture $fixtureLatitude,$fixtureLongitude.")
            return DeviceLocation(
                provider = "instrumentation-fixture",
                latitude = fixtureLatitude,
                longitude = fixtureLongitude,
                accuracyMeters = 0f,
                elapsedRealtimeNanos = 0L,
            )
        }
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
        const val VISION_PACK_ID = "agent-smolvlm-vision-support"
        const val MEDICINE_PACK_ID = "vault-wikipedia-medicine-mini-2026-10"
        const val WIKIPEDIA_PACK_ID = "vault-wikipedia-mini-2026-09"
        const val MEDICINE_PACK_SIZE_BYTES = 174_350_854L
        const val BOUNDED_WIKIPEDIA_SIZE_THRESHOLD_BYTES = 1_000_000_000L
        const val ZIM_HEADER_BYTES = 4
        const val ZIM_HEADER_RANGE_END = 4095
        const val VISION_INFERENCE_TIMEOUT_MS = 5 * 60 * 1_000L
        const val REAL_DEVICE_AGENT_PROMPT_TIMEOUT_MS = 10 * 60 * 1_000L
    }
}
