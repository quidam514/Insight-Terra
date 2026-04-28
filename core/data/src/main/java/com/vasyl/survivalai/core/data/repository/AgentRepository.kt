package com.vasyl.survivalai.core.data.repository

import com.vasyl.survivalai.core.common.model.AgentPersonaPreset
import com.vasyl.survivalai.core.common.model.AgentSummary
import com.vasyl.survivalai.core.common.model.PackCategory
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.LegacyAgentConfiguration
import com.vasyl.survivalai.core.data.db.dao.AgentsDao
import com.vasyl.survivalai.core.data.db.dao.PacksDao
import com.vasyl.survivalai.core.data.db.entity.AgentEntity
import com.vasyl.survivalai.core.data.db.entity.PackEntity
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Singleton
class AgentRepository @Inject constructor(
    private val agentsDao: AgentsDao,
    private val packsDao: PacksDao,
    private val preferencesRepository: AppPreferencesRepository,
) {
    fun observeAgents(): Flow<List<AgentSummary>> = combine(
        agentsDao.observeAll(),
        packsDao.observeAll(),
        preferencesRepository.observePreferences(),
    ) { agents, packs, preferences ->
        val packsById = packs.associateBy { it.id }
        val configuredVisionOverridePack = packs.firstOrNull { pack ->
            pack.id == preferences.selectedVisionSupportPackId &&
                isVisionCapablePack(pack) &&
                hasLocalPayload(pack)
        }
        agents.mapNotNull { agent ->
            val pack = packsById[agent.packId] ?: return@mapNotNull null
            val nativeVisionAvailable = isVisionCapablePack(pack)
            AgentSummary(
                id = agent.id,
                name = agent.name,
                packId = agent.packId,
                packName = pack.title,
                packFileName = pack.fileName,
                packLocalPath = pack.localPath,
                supportModelPackId = configuredVisionOverridePack?.id,
                supportModelName = configuredVisionOverridePack?.title.orEmpty(),
                supportModelFileName = configuredVisionOverridePack?.fileName.orEmpty(),
                supportModelLocalPath = configuredVisionOverridePack?.localPath.orEmpty(),
                nativeVisionSupport = nativeVisionAvailable,
                supportsVision = nativeVisionAvailable || configuredVisionOverridePack != null,
                personaPreset = parsePersonaPreset(agent.personaPreset),
                personaDetails = agent.personaDetails,
                customInstructions = agent.customInstructions,
                isActive = agent.isActive,
            )
        }
    }

    fun observeActiveAgent(): Flow<AgentSummary?> = observeAgents().map { agents ->
        agents.firstOrNull { it.isActive }
    }

    suspend fun seedDefaultAgent() {
        val packs = packsDao.observeAll().first()
        val validChatPacks = packs.filter(::isUsableChatPack)
        val fallbackPack = validChatPacks.firstOrNull(::isBundledDefaultChatPack)
            ?: validChatPacks.firstOrNull()
        val existingAgents = agentsDao.observeAll().first()
        val validPackIds = validChatPacks.map(PackEntity::id).toSet()
        val validAgents = existingAgents.filter { agent -> agent.packId in validPackIds }

        existingAgents
            .filterNot { agent -> agent.packId in validPackIds }
            .forEach { agent ->
                agentsDao.deleteById(agent.id)
            }

        if (validAgents.isEmpty()) {
            val pack = fallbackPack ?: return
            val legacyConfiguration = preferencesRepository.consumeLegacyAgentConfiguration()
            agentsDao.upsert(
                AgentEntity(
                    id = UUID.randomUUID().toString(),
                    name = resolveSeedAgentName(legacyConfiguration),
                    packId = pack.id,
                    personaPreset = AgentPersonaPreset.Survivalist.name,
                    personaDetails = resolveSeedPersonaDetails(legacyConfiguration),
                    customInstructions = legacyConfiguration?.customInstructions?.trim().orEmpty(),
                    isActive = true,
                    createdAt = System.currentTimeMillis(),
                ),
            )
            return
        }

        validAgents
            .filter { agent ->
                fallbackPack != null &&
                    agent.packId == fallbackPack.id && (
                    agent.name == LEGACY_DEFAULT_AGENT_NAME ||
                        agent.name == LEGACY_DEFAULT_AGENT_DISPLAY_NAME
                    )
            }
            .forEach { agent ->
                agentsDao.upsert(agent.copy(name = DEFAULT_AGENT_NAME))
            }

        ensureSingleActiveAgent(validAgents)
    }

    suspend fun createAgent(
        packId: String,
        name: String,
        personaPreset: AgentPersonaPreset,
        personaDetails: String,
        customInstructions: String,
    ): String {
        val agentId = UUID.randomUUID().toString()
        agentsDao.clearActive()
        agentsDao.upsert(
            AgentEntity(
                id = agentId,
                name = name,
                packId = packId,
                personaPreset = personaPreset.name,
                personaDetails = personaDetails,
                customInstructions = customInstructions,
                isActive = true,
                createdAt = System.currentTimeMillis(),
            ),
        )
        return agentId
    }

    suspend fun updateAgent(
        agentId: String,
        name: String,
        personaPreset: AgentPersonaPreset,
        personaDetails: String,
        customInstructions: String,
    ) {
        val existing = agentsDao.getById(agentId) ?: return
        agentsDao.upsert(
            existing.copy(
                name = name,
                personaPreset = personaPreset.name,
                personaDetails = personaDetails,
                customInstructions = customInstructions,
            ),
        )
    }

    suspend fun updateAgentPack(
        agentId: String,
        packId: String,
    ) {
        val existing = agentsDao.getById(agentId) ?: return
        agentsDao.upsert(existing.copy(packId = packId))
    }

    suspend fun setActiveAgent(agentId: String) {
        val existing = agentsDao.getById(agentId) ?: return
        agentsDao.clearActive()
        agentsDao.upsert(existing.copy(isActive = true))
    }

    suspend fun removeAgent(agentId: String) {
        val existingAgents = agentsDao.observeAll().first()
        if (existingAgents.none { it.id == agentId }) {
            return
        }
        agentsDao.deleteById(agentId)
        ensureSingleActiveAgent(existingAgents.filterNot { it.id == agentId })
    }

    suspend fun onPackRemoved(packId: String): Int {
        val existingAgents = agentsDao.observeAll().first()
        val removedAgents = existingAgents.filter { it.packId == packId }
        if (removedAgents.isEmpty()) {
            return 0
        }

        agentsDao.deleteByPackId(packId)
        val remainingAgents = existingAgents.filterNot { it.packId == packId }
        if (remainingAgents.isEmpty()) {
            seedDefaultAgent()
        } else {
            ensureSingleActiveAgent(remainingAgents)
        }
        return removedAgents.size
    }

    suspend fun buildActiveAgentPromptBlock(): String {
        val activeAgent = observeActiveAgent().first() ?: return ""
        return buildString {
            append("Agent name: ").append(activeAgent.name).append('\n')
            append("Base GGUF: ").append(activeAgent.packFileName).append('\n')
            append("Persona preset: ").append(activeAgent.personaPreset.label).append('\n')
            append("Persona details: ").append(activeAgent.personaDetails)
            val configuredOverride = activeAgent.supportModelFileName.ifBlank { activeAgent.supportModelName }
            if (configuredOverride.isNotBlank()) {
                append('\n')
                append("Vision replacement model: ")
                    .append(configuredOverride)
                    .append(" is configured in Settings for image-analysis replacement.")
            } else if (activeAgent.nativeVisionSupport) {
                append('\n')
                append("Native vision: ")
                    .append(activeAgent.packFileName)
                    .append(" can process attached images directly.")
            }
            if (activeAgent.customInstructions.isNotBlank()) {
                append('\n')
                append("Custom instructions: ").append(activeAgent.customInstructions)
            }
        }
    }

    private fun isBundledDefaultChatPack(pack: PackEntity): Boolean =
        pack.category == PackCategory.Llm.name && (
            pack.fileName.equals(DEFAULT_CHAT_FILE_NAME, ignoreCase = true) ||
                pack.fileName.equals(LEGACY_BRANDED_CHAT_FILE_NAME, ignoreCase = true) ||
                pack.fileName.equals(LEGACY_DEFAULT_CHAT_FILE_NAME, ignoreCase = true)
            ) && !isDedicatedVisionSupportPack(pack)

    private fun isUsableChatPack(pack: PackEntity): Boolean =
        pack.category == PackCategory.Llm.name &&
            !isDedicatedVisionSupportPack(pack) &&
            hasLocalPayload(pack)

    private fun hasLocalPayload(pack: PackEntity): Boolean =
        pack.localPath.isNotBlank() && File(pack.localPath).exists()

    private fun isDedicatedVisionSupportPack(pack: PackEntity): Boolean {
        if (!isVisionCapablePack(pack)) return false
        val normalized = buildString {
            append(pack.fileName)
            append(' ')
            append(pack.title)
            append(' ')
            append(pack.tags)
            append(' ')
            append(pack.id)
        }.lowercase()
        return VisionSupportKeywords.any(normalized::contains)
    }

    private fun isVisionCapablePack(pack: PackEntity): Boolean {
        if (pack.category != PackCategory.Llm.name) return false
        if (visionModalityRegex.containsMatchIn(pack.metadataJson)) {
            return true
        }
        val normalized = buildString {
            append(pack.fileName)
            append(' ')
            append(pack.title)
            append(' ')
            append(pack.tags)
        }.lowercase()
        return VisionCapabilityKeywords.any(normalized::contains)
    }

    private suspend fun ensureSingleActiveAgent(agents: List<AgentEntity>) {
        if (agents.isEmpty()) {
            return
        }

        val activeAgents = agents.filter { it.isActive }
        if (activeAgents.size == 1) {
            return
        }

        val activeAgent = activeAgents.firstOrNull() ?: agents.first()
        agentsDao.clearActive()
        agentsDao.upsert(activeAgent.copy(isActive = true))
    }

    private fun resolveSeedAgentName(legacyConfiguration: LegacyAgentConfiguration?): String {
        val normalized = legacyConfiguration?.name?.trim().orEmpty()
        return when {
            normalized.isBlank() -> DEFAULT_AGENT_NAME
            normalized.equals(LEGACY_PREFERENCES_DEFAULT_AGENT_NAME, ignoreCase = true) -> DEFAULT_AGENT_NAME
            normalized.equals(LEGACY_DEFAULT_AGENT_NAME, ignoreCase = true) -> DEFAULT_AGENT_NAME
            normalized.equals(LEGACY_DEFAULT_AGENT_DISPLAY_NAME, ignoreCase = true) -> DEFAULT_AGENT_NAME
            else -> normalized
        }
    }

    private fun resolveSeedPersonaDetails(legacyConfiguration: LegacyAgentConfiguration?): String {
        val normalized = legacyConfiguration?.persona?.trim().orEmpty()
        return when {
            normalized.isBlank() -> AgentPersonaPreset.Survivalist.summary
            normalized.equals(LEGACY_PREFERENCES_DEFAULT_AGENT_PERSONA, ignoreCase = true) ->
                AgentPersonaPreset.Survivalist.summary
            else -> normalized
        }
    }

    private fun parsePersonaPreset(value: String): AgentPersonaPreset = runCatching {
        AgentPersonaPreset.valueOf(value)
    }.getOrDefault(AgentPersonaPreset.Survivalist)

    private companion object {
        const val DEFAULT_AGENT_NAME = "INSIGHT TERRA Companion"
        const val LEGACY_PREFERENCES_DEFAULT_AGENT_NAME = "INSIGHT TERRA"
        const val LEGACY_PREFERENCES_DEFAULT_AGENT_PERSONA =
            "Field-ready offline survival intelligence agent focused on grounded, practical guidance."
        const val LEGACY_DEFAULT_AGENT_NAME = "Insight Survival AI"
        const val LEGACY_DEFAULT_AGENT_DISPLAY_NAME = "Insight Survival Companion Q4"
        const val DEFAULT_CHAT_FILE_NAME = "Insight_Terra_Companion_Q4.gguf"
        const val LEGACY_BRANDED_CHAT_FILE_NAME = "Insight_Survival_Companion_Q4.gguf"
        const val LEGACY_DEFAULT_CHAT_FILE_NAME = "survival_safe_Q4.gguf"
        val visionModalityRegex = Regex("\"modality\"\\s*:\\s*\"Vision\"", RegexOption.IGNORE_CASE)
        val VisionCapabilityKeywords = listOf(
            "vision",
            "vlm",
            "multimodal",
            "mmproj",
            "smolvlm",
            "llava",
            "qwen2.5-vl",
        )
        val VisionSupportKeywords = listOf(
            "smolvlm",
            "support",
            "shared vision",
            "vision-support",
            "vision_support",
            "default-vision",
        )
    }
}
