package com.vasyl.survivalai.app.runtime

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.vasyl.survivalai.app.di.RuntimePackageEntryPoint
import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.ModelModality
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStoreDeliveryMode
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import dagger.hilt.android.EntryPointAccessors
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PackageProvisioningFlowTest {

    @Test
    fun installsDownloadedPacksAndValidatesChatMapsAndRagReadiness() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val entryPoint = runtimeEntryPoint(context.applicationContext)
        val fixtures = resolveFixtures(File(context.cacheDir, "package-debug"))
        val ggufPack = installGgufFixture(entryPoint, fixtures.ggufFile)
        val mapPack = installMapFixture(entryPoint, fixtures.mapOverlayFile)
        installZimFixture(entryPoint, fixtures.zimFile)

        activateDebugAgent(entryPoint, ggufPack.id)
        assertActiveAgentPreflightReady(entryPoint)
        assertMapCatalogContains(entryPoint, mapPack.id)
        assertMedicineRagContextAvailable(entryPoint)
    }

    private fun runtimeEntryPoint(appContext: android.content.Context): RuntimePackageEntryPoint =
        EntryPointAccessors.fromApplication(appContext, RuntimePackageEntryPoint::class.java)

    private fun resolveFixtures(cacheDir: File): DebugPackageFixtures {
        val stagedDir = File("/data/local/tmp")
        return DebugPackageFixtures(
            ggufFile = resolveFixtureFile(
                cacheDir = cacheDir,
                stagedDir = stagedDir,
                fileName = "Qwen2.5-0.5B-Instruct.Q4_K_M.gguf",
                writeFallback = ::writeMinimalGguf,
            ),
            mapOverlayFile = resolveFixtureFile(
                cacheDir = cacheDir,
                stagedDir = stagedDir,
                fileName = "ontario-boundary-overlay.geojson",
                writeFallback = ::writeRenderableGeoJsonOverlay,
            ),
            zimFile = resolveFixtureFile(
                cacheDir = cacheDir,
                stagedDir = stagedDir,
                fileName = "wikipedia_en_medicine_mini_2026-01.zim",
                writeFallback = ::writeMinimalZim,
            ),
        )
    }

    private suspend fun installGgufFixture(entryPoint: RuntimePackageEntryPoint, file: File): PackStoreSummary {
        val pack = debugPack(DebugPackSpec(
            id = "agent-insight-survival-companion-q4-debug",
            title = "INSIGHT TERRA Companion Q4 (Debug)",
            file = file,
            category = PackCategory.Llm,
            description = "Debug-installed GGUF chat model.",
            formatSpec = "GGUF Q4",
            tags = listOf("Agent", "Chat", "Debug"),
        ))
        val install = entryPoint.packsRepository().installPackageStorePack(
            pack = pack,
            downloadedFile = file,
            source = PackSource.PackageStore,
            modality = ModelModality.Text,
        )
        assertTrue("GGUF install failed: ${install.errorMessage}", install.isSuccess)
        return pack
    }

    private suspend fun installMapFixture(entryPoint: RuntimePackageEntryPoint, file: File): PackStoreSummary {
        val pack = debugPack(DebugPackSpec(
            id = "maps-ontario-overlay-debug",
            title = "Ontario Boundary Overlay (Debug)",
            file = file,
            category = PackCategory.Maps,
            description = "Renderable Ontario boundary overlay for debug validation.",
            formatSpec = "GeoJSON overlay",
            tags = listOf("Maps", "Overlay", "Debug"),
        ))
        val install = entryPoint.packsRepository().installPackageStorePack(pack = pack, downloadedFile = file)
        assertTrue("Map overlay install failed: ${install.errorMessage}", install.isSuccess)
        return pack
    }

    private suspend fun installZimFixture(entryPoint: RuntimePackageEntryPoint, file: File) {
        val pack = debugPack(DebugPackSpec(
            id = "vault-wikipedia-medicine-mini-2026-01-debug",
            title = "Wikipedia Medicine Mini 2026-01 (Debug)",
            file = file,
            category = PackCategory.KnowledgeVault,
            description = "Debug-installed medicine reference ZIM package.",
            formatSpec = "ZIM",
            tags = listOf("Knowledge Vault", "Wikipedia", "Medicine", "Debug"),
        ))
        val install = entryPoint.packsRepository().installPackageStorePack(pack = pack, downloadedFile = file)
        assertTrue("ZIM install failed: ${install.errorMessage}", install.isSuccess)
    }

    private suspend fun activateDebugAgent(entryPoint: RuntimePackageEntryPoint, packId: String) {
        val agentRepository = entryPoint.agentRepository()
        val agentId = agentRepository.createAgent(
            packId = packId,
            name = "Debug Provisioned Agent",
            personaPreset = AgentPersonaPreset.Survivalist,
            personaDetails = AgentPersonaPreset.Survivalist.summary,
            customInstructions = "",
        )
        agentRepository.setActiveAgent(agentId)
    }

    private suspend fun assertActiveAgentPreflightReady(entryPoint: RuntimePackageEntryPoint) {
        val activeAgent = entryPoint.agentRepository().observeActiveAgent().first()
        assertNotNull("Expected an active agent after GGUF install.", activeAgent)
        val report = entryPoint.modelPreflightService().inspect(
            modelPath = activeAgent!!.packLocalPath,
            modelFileName = activeAgent.packFileName,
        )
        assertTrue("Expected GGUF preflight readiness but got: ${report.summary}", report.ready)
    }

    private suspend fun assertMapCatalogContains(entryPoint: RuntimePackageEntryPoint, packId: String) {
        val mapCatalogState = entryPoint.mapPackLifecycleManager().observeCatalogState().first()
        assertTrue(
            "Expected installed map overlay pack to appear in map catalog state.",
            mapCatalogState.packs.any { it.pack.id == packId },
        )
    }

    private suspend fun assertMedicineRagContextAvailable(entryPoint: RuntimePackageEntryPoint) {
        val ragContext = entryPoint.vaultRepository().buildRagContext(query = "first aid water treatment")
        assertTrue(
            "Expected RAG context to include installed medicine ZIM package name.",
            ragContext.contains("wikipedia_en_medicine_mini_2026-01.zim"),
        )
    }

    private fun debugPack(spec: DebugPackSpec) = PackStoreSummary(
        id = spec.id,
        title = spec.title,
        fileName = spec.file.name,
        category = spec.category,
        sizeBytes = spec.file.length(),
        description = spec.description,
        formatSpec = spec.formatSpec,
        hardwareFit = "Storage bound",
        tags = spec.tags,
        deliveryMode = PackStoreDeliveryMode.DirectDownload,
        providerLabel = "Local Debug",
        sourceUrl = "file://local",
        downloadUrl = "file://local",
    )

    private fun resolveFixtureFile(
        cacheDir: File,
        stagedDir: File,
        fileName: String,
        writeFallback: (File) -> Unit,
    ): File {
        val cachedFile = File(cacheDir, fileName)
        val stagedFile = File(stagedDir, fileName)
        val file = when {
            cachedFile.exists() -> cachedFile
            stagedFile.exists() -> stagedFile
            else -> cachedFile.apply {
                parentFile?.mkdirs()
                writeFallback(this)
            }
        }
        assertTrue("Expected debug fixture payload at ${file.absolutePath}", file.exists())
        return file
    }

    private fun writeMinimalGguf(file: File) {
        DataOutputStream(file.outputStream()).use { output ->
            output.write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
            output.writeInt(Integer.reverseBytes(3))
            output.writeLong(java.lang.Long.reverseBytes(0L))
            output.writeLong(java.lang.Long.reverseBytes(0L))
        }
    }

    private fun writeRenderableGeoJsonOverlay(file: File) {
        file.writeText(
            """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "properties": {
                    "name": "Ontario Debug Overlay"
                  },
                  "geometry": {
                    "type": "Polygon",
                    "coordinates": [
                      [
                        [-95.0, 41.6],
                        [-74.3, 41.6],
                        [-74.3, 56.9],
                        [-95.0, 56.9],
                        [-95.0, 41.6]
                      ]
                    ]
                  }
                }
              ]
            }
            """.trimIndent(),
        )
    }

    private fun writeMinimalZim(file: File) {
        val bytes = ByteArray(MinimalZimLength)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.putInt(0, ZimMagicNumber)
        buffer.putShort(4, SupportedZimMajorVersion.toShort())
        buffer.putShort(6, 1)
        buffer.putInt(24, 1)
        buffer.putLong(72, MinimalZimLength.toLong() - ZimChecksumLength.toLong())
        file.writeBytes(bytes)
    }

    private companion object {
        const val MinimalZimLength = 96
        const val ZimChecksumLength = 16
        const val ZimMagicNumber = 72_173_914
        const val SupportedZimMajorVersion = 6
    }
}

private data class DebugPackageFixtures(
    val ggufFile: File,
    val mapOverlayFile: File,
    val zimFile: File,
)

private data class DebugPackSpec(
    val id: String,
    val title: String,
    val file: File,
    val category: PackCategory,
    val description: String,
    val formatSpec: String,
    val tags: List<String>,
)
