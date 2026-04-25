package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.DraftChatAttachment
import com.vasyl.survivalai.core.common.model.LlmRuntimeSettings
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.common.model.PackSource
import com.vasyl.survivalai.core.common.model.PackStatus
import com.vasyl.survivalai.core.data.db.dao.AgentsDao
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.AgentEntity
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import com.vasyl.survivalai.core.data.preferences.AppPreferences
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AgentRepositoryLegacyMigrationTest {
    @Test
    fun `seedDefaultAgent migrates legacy preference identity into the first active agent`() {
        runBlocking {
            val modelFile = File.createTempFile("agent-migration", ".gguf")
            val preferencesRepository = LegacyMigrationFakeAppPreferencesRepository(
                AppPreferences(
                    agentName = "Field Scout",
                    agentPersona = "Map-backed planning with concise field guidance.",
                    agentCustomInstructions = "Keep replies short and tactical.",
                ),
            )
            val agentsDao = LegacyMigrationFakeAgentsDao()
            val packsDao = LegacyMigrationFakePacksDao().apply {
                upsert(defaultChatPack(modelFile.absolutePath))
            }
            val repository = AgentRepository(agentsDao, packsDao, preferencesRepository)

            repository.seedDefaultAgent()

            val activeAgent = repository.observeActiveAgent().first()
            assertNotNull(activeAgent)
            assertEquals("Field Scout", activeAgent?.name)
            assertEquals(
                "Map-backed planning with concise field guidance.",
                activeAgent?.personaDetails,
            )
            assertEquals("Keep replies short and tactical.", activeAgent?.customInstructions)
            assertEquals(AgentPersonaPreset.Survivalist, activeAgent?.personaPreset)
            modelFile.delete()
        }
    }

    @Test
    fun `seedDefaultAgent keeps bundled defaults when no legacy preference identity exists`() {
        runBlocking {
            val modelFile = File.createTempFile("agent-default", ".gguf")
            val repository = AgentRepository(
                agentsDao = LegacyMigrationFakeAgentsDao(),
                packsDao = LegacyMigrationFakePacksDao().apply { upsert(defaultChatPack(modelFile.absolutePath)) },
                preferencesRepository = LegacyMigrationFakeAppPreferencesRepository(AppPreferences()),
            )

            repository.seedDefaultAgent()

            val activeAgent = repository.observeActiveAgent().first()
            assertNotNull(activeAgent)
            assertEquals("INSIGHT TERRA Companion", activeAgent?.name)
            assertEquals(AgentPersonaPreset.Survivalist.summary, activeAgent?.personaDetails)
            assertEquals("", activeAgent?.customInstructions)
            modelFile.delete()
        }
    }

    @Test
    fun `observeAgents falls back when persisted persona preset is unknown`() {
        runBlocking {
            val modelFile = File.createTempFile("agent-invalid-persona", ".gguf")
            val agentsDao = LegacyMigrationFakeAgentsDao()
            val packsDao = LegacyMigrationFakePacksDao().apply {
                upsert(defaultChatPack(modelFile.absolutePath))
            }
            agentsDao.upsert(
                AgentEntity(
                    id = "agent-1",
                    name = "Legacy Agent",
                    packId = "chat-pack",
                    personaPreset = "DeletedPreset",
                    personaDetails = "Legacy persisted details.",
                    customInstructions = "",
                    isActive = true,
                    createdAt = 1L,
                ),
            )
            val repository = AgentRepository(
                agentsDao = agentsDao,
                packsDao = packsDao,
                preferencesRepository = LegacyMigrationFakeAppPreferencesRepository(AppPreferences()),
            )

            val activeAgent = repository.observeActiveAgent().first()

            assertNotNull(activeAgent)
            assertEquals(AgentPersonaPreset.Survivalist, activeAgent?.personaPreset)
            assertEquals("Legacy persisted details.", activeAgent?.personaDetails)
            modelFile.delete()
        }
    }

    private fun defaultChatPack(localPath: String): PackEntity = PackEntity(
        id = "chat-pack",
        title = "Insight Terra Companion",
        fileName = "Insight_Terra_Companion_Q4.gguf",
        category = PackCategory.Llm.name,
        status = PackStatus.Installed.name,
        sizeBytes = 4_096L,
        source = PackSource.PackageStore.name,
        description = "Default chat pack",
        formatSpec = "GGUF",
        hardwareFit = "Android",
        tags = "Chat",
        localPath = localPath,
    )
}

private class LegacyMigrationFakeAgentsDao : AgentsDao {
    private val agents = MutableStateFlow<List<AgentEntity>>(emptyList())

    override suspend fun upsert(agent: AgentEntity) {
        agents.value = agents.value.filterNot { it.id == agent.id } + agent
    }

    override fun observeAll(): Flow<List<AgentEntity>> = agents.map { current ->
        current.sortedBy(AgentEntity::createdAt)
    }

    override fun observeActive(): Flow<AgentEntity?> = agents.map { current ->
        current.firstOrNull(AgentEntity::isActive)
    }

    override suspend fun getById(id: String): AgentEntity? = agents.value.firstOrNull { it.id == id }

    override suspend fun count(): Int = agents.value.size

    override suspend fun deleteById(id: String) {
        agents.value = agents.value.filterNot { it.id == id }
    }

    override suspend fun deleteByPackId(packId: String) {
        agents.value = agents.value.filterNot { it.packId == packId }
    }

    override suspend fun clearActive() {
        agents.value = agents.value.map { it.copy(isActive = false) }
    }
}

private class LegacyMigrationFakePacksDao : PacksDao {
    private val packs = MutableStateFlow<List<PackEntity>>(emptyList())

    override suspend fun upsertAll(packs: List<PackEntity>) {
        this.packs.value = packs
    }

    override suspend fun upsert(pack: PackEntity) {
        packs.value = packs.value.filterNot { it.id == pack.id } + pack
    }

    override fun observeAll(): Flow<List<PackEntity>> = packs.map { current ->
        current.sortedBy(PackEntity::title)
    }

    override fun observeByCategory(category: String): Flow<List<PackEntity>> = packs.map { current ->
        current.filter { it.category == category }.sortedBy(PackEntity::title)
    }

    override suspend fun count(): Int = packs.value.size

    override suspend fun getById(id: String): PackEntity? = packs.value.firstOrNull { it.id == id }

    override suspend fun getByCategory(category: String): List<PackEntity> =
        packs.value.filter { it.category == category }.sortedBy(PackEntity::title)

    override suspend fun deleteById(id: String) {
        packs.value = packs.value.filterNot { it.id == id }
    }
}

private class LegacyMigrationFakeAppPreferencesRepository(
    initial: AppPreferences,
) : AppPreferencesRepository {
    private val preferences = MutableStateFlow(initial)

    override fun observePreferences(): Flow<AppPreferences> = preferences

    override suspend fun setOnboardingComplete(complete: Boolean) = Unit

    override suspend fun setLastChatMode(mode: String) = Unit

    override suspend fun setLocationContextEnabled(enabled: Boolean) = Unit

    override suspend fun setRetrievalContextEnabled(enabled: Boolean) = Unit

    override suspend fun consumeLegacyAgentConfiguration(): LegacyAgentConfiguration? {
        val current = preferences.value
        val defaults = AppPreferences()
        val hasLegacyConfiguration = current.agentName != defaults.agentName ||
            current.agentPersona != defaults.agentPersona ||
            current.agentCustomInstructions != defaults.agentCustomInstructions
        if (!hasLegacyConfiguration) {
            return null
        }
        preferences.value = current.copy(
            agentName = defaults.agentName,
            agentPersona = defaults.agentPersona,
            agentCustomInstructions = defaults.agentCustomInstructions,
        )
        return LegacyAgentConfiguration(
            name = current.agentName,
            persona = current.agentPersona,
            customInstructions = current.agentCustomInstructions,
        )
    }

    override suspend fun setSelectedVisionSupportPackId(packId: String) = Unit

    override suspend fun setSelectedMapPackId(packId: String) = Unit

    override suspend fun setPlantIdEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdToolEnabled(enabled: Boolean) = Unit

    override suspend fun setPlantIdAssetState(
        installState: com.vasyl.survivalai.core.common.model.PlantAssetInstallState,
        assetVersion: String,
        checksum: String,
        sourceChannel: String,
        installedAt: Long?,
        lastVerifiedAt: Long?,
    ) = Unit

    override suspend fun clearPlantIdAssetState() = Unit

    override suspend fun setActiveNavigationTargetId(locationId: Long?) = Unit

    override suspend fun setBacktrackEnabled(enabled: Boolean) = Unit

    override suspend fun setSavedMapViewport(viewport: com.vasyl.survivalai.core.common.model.SavedMapViewport?) = Unit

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
