package com.vasyl.survivalai.core.common.model

enum class AgentPersonaPreset(val label: String, val summary: String) {
    Survivalist("General", "Balanced guidance with practical, grounded advice."),
    Scout("Explorer", "Fast navigation and observation-focused responses."),
    Medic("Medical", "Safety-first health and first-aid guidance."),
    Engineer("Navigator", "Structured troubleshooting, repair, and route planning guidance."),
    Strategist("Researcher", "Planning-oriented analysis with evidence-focused explanations."),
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
