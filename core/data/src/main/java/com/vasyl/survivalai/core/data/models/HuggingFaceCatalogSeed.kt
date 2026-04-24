package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.ModelModality

data class HuggingFaceCatalogSeed(
    val repoId: String,
    val modality: ModelModality,
    val usageNotes: String,
)

internal val curatedHuggingFaceCatalogSeeds = listOf(
    HuggingFaceCatalogSeed(
        repoId = "Qwen/Qwen2.5-0.5B-Instruct-GGUF",
        modality = ModelModality.Text,
        usageNotes = "Fastest lightweight text option for field devices and first-run provisioning.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
        modality = ModelModality.Text,
        usageNotes = "Balanced local text assistant with stronger instruction following and moderate storage impact.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "Qwen/Qwen2.5-3B-Instruct-GGUF",
        modality = ModelModality.Text,
        usageNotes = "Heavier text reasoning tier for expedition-class devices.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "Qwen/Qwen2.5-7B-Instruct-GGUF",
        modality = ModelModality.Text,
        usageNotes = "Command-tier text model with the highest local reasoning depth in the curated catalog.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "ggml-org/SmolVLM-500M-Instruct-GGUF",
        modality = ModelModality.Vision,
        usageNotes = "Lowest-overhead vision-language stack in the curated catalog for image-grounded field analysis.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "lmstudio-community/Qwen2.5-VL-3B-Instruct-GGUF",
        modality = ModelModality.Vision,
        usageNotes = "Best balanced vision fit when a stronger multimodal stack is needed locally.",
    ),
    HuggingFaceCatalogSeed(
        repoId = "lmstudio-community/Qwen2.5-VL-7B-Instruct-GGUF",
        modality = ModelModality.Vision,
        usageNotes = "High-capacity multimodal option for command-tier hardware with strong storage margin.",
    ),
)
