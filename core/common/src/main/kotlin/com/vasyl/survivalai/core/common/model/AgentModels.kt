package com.vasyl.survivalai.core.common.model

enum class AgentPersonaPreset(val label: String, val summary: String) {
    Survivalist("Survivalist", "Balanced field guidance with practical, grounded advice."),
    Scout("Scout", "Fast reconnaissance, navigation, and observation-focused responses."),
    Medic("Medic", "Safety-first triage, health, and stabilization framing."),
    Engineer("Engineer", "Structured troubleshooting, systems thinking, and repair guidance."),
    Strategist("Strategist", "Planning-oriented analysis with risk tradeoff awareness."),
}

data class AgentSummary(
    val id: String,
    val name: String,
    val packId: String,
    val packName: String,
    val packFileName: String,
    val packLocalPath: String,
    val supportModelPackId: String?,
    val supportModelName: String,
    val supportModelFileName: String,
    val supportModelLocalPath: String,
    val nativeVisionSupport: Boolean = false,
    val supportsVision: Boolean,
    val personaPreset: AgentPersonaPreset,
    val personaDetails: String,
    val customInstructions: String,
    val isActive: Boolean,
)
