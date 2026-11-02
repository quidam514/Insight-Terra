package com.vasyl.survivalai.core.network.repository

import com.vasyl.survivalai.core.network.model.KnowledgeVaultSourceOptionDto
import com.vasyl.survivalai.core.network.model.MapSourceOptionDto
import com.vasyl.survivalai.core.network.model.PackDownloadPartDto
import com.vasyl.survivalai.core.network.model.PackManifestDto

internal const val embeddedWikipediaCatalogUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/"
private const val embeddedMapsSourcePackId = "maps-geofabrik-regional-extracts"
private const val embeddedBoundaryOverlayWarning =
    "Renderable offline boundary overlay derived from geoBoundaries. It shows administrative boundaries on the basic map, not a full road-by-road basemap."

internal fun embeddedPackManifestDtos(): List<PackManifestDto> = listOf(
    PackManifestDto(
        id = "agent-insight-survival-companion-q4",
        title = "INSIGHT TERRA Companion Q4",
        fileName = "Qwen2.5-0.5B-Instruct.Q4_K_M.gguf",
        category = "llm",
        sizeBytes = 397_808_160,
        description = "Primary lightweight offline instruct model for everyday guidance, planning, and answers grounded in your knowledge packs.",
        formatSpec = "GGUF Q4",
        hardwareFit = "4 GB+ RAM",
        tags = listOf("Agent", "Chat", "Default"),
        deliveryMode = "direct_download",
        providerLabel = "Hugging Face",
        sourceUrl = "https://huggingface.co/MaziyarPanahi/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct.Q4_K_M.gguf?download=true",
        sha256 = "990c47dc42044eaf1fe28a1e97074de9fcad67bdc4ee37b82544c706e71b208e",
    ),
    PackManifestDto(
        id = "agent-smolvlm-vision-support",
        title = "SmolVLM-500M Vision Support",
        fileName = "SmolVLM-500M-Instruct-Q8_0.gguf",
        category = "llm",
        sizeBytes = 636_275_712,
        description = "Shared vision support model used behind the active instruct agent for image grounding.",
        formatSpec = "GGUF + mmproj",
        hardwareFit = "6 GB+ RAM",
        tags = listOf("Vision", "Support", "Shared"),
        deliveryMode = "direct_download",
        providerLabel = "Hugging Face",
        sourceUrl = "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/SmolVLM-500M-Instruct-Q8_0.gguf?download=true",
        sha256 = "",
        downloadParts = listOf(
            PackDownloadPartDto(
                fileName = "SmolVLM-500M-Instruct-Q8_0.gguf",
                downloadUrl = "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/SmolVLM-500M-Instruct-Q8_0.gguf?download=true",
                sizeBytes = 436_806_912,
                sha256 = "9d4612de6a42214499e301494a3ecc2be0abdd9de44e663bda63f1152fad1bf4",
            ),
            PackDownloadPartDto(
                fileName = "mmproj-SmolVLM-500M-Instruct-f16.gguf",
                downloadUrl = "https://huggingface.co/ggml-org/SmolVLM-500M-Instruct-GGUF/resolve/main/mmproj-SmolVLM-500M-Instruct-f16.gguf?download=true",
                sizeBytes = 199_468_800,
                sha256 = "4b2fca922e549e9b9608f4ba56f93565dd5220e935ba5570a2a864a0fcc988a6",
            ),
        ),
    ),
    PackManifestDto(
        id = embeddedMapsSourcePackId,
        title = "Country / Province / State Boundary Overlays",
        fileName = "geofabrik-country-index",
        category = "maps",
        sizeBytes = 0,
        description = "Renderable GeoJSON boundary overlay catalog for Canada and United States full-country plus province/state downloads, with the rest of the world published as country-level overlays.",
        formatSpec = "GeoJSON overlay catalog",
        hardwareFit = "Storage bound",
        tags = listOf("Maps", "GeoJSON", "Boundary", "Overlay", "North America"),
        deliveryMode = "external_catalog",
        providerLabel = "geoBoundaries",
        sourceUrl = "https://www.geoboundaries.org/",
        sha256 = "",
    ),
    PackManifestDto(
        id = "vault-wikipedia-mini-2026-09",
        title = "Wikipedia Mini 2026-09",
        fileName = "wikipedia_en_all_mini_2026-09.zim",
        category = "knowledge_vault",
        sizeBytes = 14_386_799_064,
        description = "ZIM archive storage and metadata only; article browsing/search needs a separate ZIM reader.",
        formatSpec = "ZIM",
        hardwareFit = "Storage bound",
        tags = listOf("Knowledge Vault", "Wikipedia"),
        deliveryMode = "direct_download",
        providerLabel = "Wikimedia / Kiwix",
        sourceUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_all_mini_2026-09.zim",
        sha256 = "",
    ),
    PackManifestDto(
        id = "vault-wikipedia-catalog",
        title = "Wikipedia Catalog",
        fileName = "wikipedia-kiwix-catalog",
        category = "knowledge_vault",
        sizeBytes = 0,
        description = "Browse current English Wikipedia Kiwix `.zim` archives published via Wikimedia dumps, then download the selected package directly into the local Knowledge Vault.",
        formatSpec = "ZIM catalog",
        hardwareFit = "Storage bound",
        tags = listOf("Knowledge Vault", "Wikipedia", "Catalog"),
        deliveryMode = "external_catalog",
        providerLabel = "Wikimedia / Kiwix",
        sourceUrl = embeddedWikipediaCatalogUrl,
        sha256 = "",
    ),
    PackManifestDto(
        id = "vault-wikipedia-medicine-mini-2026-10",
        title = "Wikipedia Medicine Mini 2026-10",
        fileName = "wikipedia_en_medicine_mini_2026-10.zim",
        category = "knowledge_vault",
        sizeBytes = 174_350_854,
        description = "ZIM archive storage and metadata only; article browsing/search needs a separate ZIM reader.",
        formatSpec = "ZIM",
        hardwareFit = "Storage bound",
        tags = listOf("Knowledge Vault", "Wikipedia", "Medicine"),
        deliveryMode = "direct_download",
        providerLabel = "Wikimedia / Kiwix",
        sourceUrl = "https://dumps.wikimedia.org/kiwix/zim/wikipedia/wikipedia_en_medicine_mini_2026-10.zim",
        sha256 = "",
    ),
)

private data class EmbeddedRegionSpec(
    val id: String,
    val generatedPackId: String,
    val title: String,
    val regionLabel: String,
    val groupLabel: String,
    val fileName: String,
    val description: String,
    val sourceUrl: String,
    val tags: List<String>,
)

private data class EmbeddedSubdivisionSpec(
    val slug: String,
    val title: String,
)

internal fun embeddedMapSourceOptions(packId: String): List<MapSourceOptionDto> {
    if (packId != embeddedMapsSourcePackId) return emptyList()
    return embeddedMapSourceCatalog
}

private fun embeddedGeoBoundariesMetadataUrl(isoA3: String, level: String): String =
    "https://www.geoboundaries.org/api/current/gbOpen/$isoA3/$level/"

private fun embeddedMapSourceEntry(spec: EmbeddedRegionSpec): MapSourceOptionDto = MapSourceOptionDto(
    id = spec.id,
    generatedPackId = spec.generatedPackId,
    sourcePackId = embeddedMapsSourcePackId,
    title = spec.title,
    regionLabel = spec.regionLabel,
    groupLabel = spec.groupLabel,
    fileName = spec.fileName,
    sizeBytes = 0,
    description = spec.description,
    formatSpec = "GeoJSON boundary overlay",
    providerLabel = "geoBoundaries",
    downloadUrl = spec.sourceUrl,
    sourceUrl = spec.sourceUrl,
    tags = spec.tags,
    warning = embeddedBoundaryOverlayWarning,
    sha256 = "",
)

private fun embeddedCountryEntry(
    id: String,
    generatedPackId: String,
    title: String,
    groupLabel: String,
    continentLabel: String,
    slug: String,
    boundaryIsoA3: String,
): MapSourceOptionDto = embeddedMapSourceEntry(
    EmbeddedRegionSpec(
        id = id,
        generatedPackId = generatedPackId,
        title = title,
        regionLabel = "Full Country",
        groupLabel = groupLabel,
        fileName = "$slug-boundary-overlay.geojson",
        description = "Renderable offline GeoJSON boundary overlay for $title.",
        sourceUrl = embeddedGeoBoundariesMetadataUrl(boundaryIsoA3, "ADM0"),
        tags = listOf("Maps", "GeoJSON", "Boundary", "Overlay", continentLabel, "Country"),
    ),
)

private fun embeddedNorthAmericaSubdivisionEntry(
    countryLabel: String,
    countryIsoA3: String,
    subdivisionType: String,
    subdivision: EmbeddedSubdivisionSpec,
): MapSourceOptionDto = embeddedMapSourceEntry(
    EmbeddedRegionSpec(
        id = "geofabrik-${subdivision.slug}",
        generatedPackId = "maps-boundary-overlay-${subdivision.slug}",
        title = subdivision.title,
        regionLabel = subdivisionType,
        groupLabel = countryLabel,
        fileName = "${subdivision.slug}-boundary-overlay.geojson",
        description = "Renderable offline GeoJSON boundary overlay for ${subdivision.title}, $countryLabel.",
        sourceUrl = embeddedGeoBoundariesMetadataUrl(countryIsoA3, "ADM1"),
        tags = listOf("Maps", "GeoJSON", "Boundary", "Overlay", "North America", subdivisionType),
    ),
)

private val embeddedCanadianProvincesAndTerritories = listOf(
    EmbeddedSubdivisionSpec("alberta", "Alberta"),
    EmbeddedSubdivisionSpec("british-columbia", "British Columbia"),
    EmbeddedSubdivisionSpec("manitoba", "Manitoba"),
    EmbeddedSubdivisionSpec("new-brunswick", "New Brunswick"),
    EmbeddedSubdivisionSpec("newfoundland-and-labrador", "Newfoundland and Labrador"),
    EmbeddedSubdivisionSpec("northwest-territories", "Northwest Territories"),
    EmbeddedSubdivisionSpec("nova-scotia", "Nova Scotia"),
    EmbeddedSubdivisionSpec("nunavut", "Nunavut"),
    EmbeddedSubdivisionSpec("ontario", "Ontario"),
    EmbeddedSubdivisionSpec("prince-edward-island", "Prince Edward Island"),
    EmbeddedSubdivisionSpec("quebec", "Quebec"),
    EmbeddedSubdivisionSpec("saskatchewan", "Saskatchewan"),
    EmbeddedSubdivisionSpec("yukon", "Yukon"),
)

private val embeddedUnitedStates = listOf(
    "alabama" to "Alabama",
    "alaska" to "Alaska",
    "arizona" to "Arizona",
    "arkansas" to "Arkansas",
    "california" to "California",
    "colorado" to "Colorado",
    "connecticut" to "Connecticut",
    "delaware" to "Delaware",
    "florida" to "Florida",
    "georgia" to "Georgia",
    "hawaii" to "Hawaii",
    "idaho" to "Idaho",
    "illinois" to "Illinois",
    "indiana" to "Indiana",
    "iowa" to "Iowa",
    "kansas" to "Kansas",
    "kentucky" to "Kentucky",
    "louisiana" to "Louisiana",
    "maine" to "Maine",
    "maryland" to "Maryland",
    "massachusetts" to "Massachusetts",
    "michigan" to "Michigan",
    "minnesota" to "Minnesota",
    "mississippi" to "Mississippi",
    "missouri" to "Missouri",
    "montana" to "Montana",
    "nebraska" to "Nebraska",
    "nevada" to "Nevada",
    "new-hampshire" to "New Hampshire",
    "new-jersey" to "New Jersey",
    "new-mexico" to "New Mexico",
    "new-york" to "New York",
    "north-carolina" to "North Carolina",
    "north-dakota" to "North Dakota",
    "ohio" to "Ohio",
    "oklahoma" to "Oklahoma",
    "oregon" to "Oregon",
    "pennsylvania" to "Pennsylvania",
    "rhode-island" to "Rhode Island",
    "south-carolina" to "South Carolina",
    "south-dakota" to "South Dakota",
    "tennessee" to "Tennessee",
    "texas" to "Texas",
    "utah" to "Utah",
    "vermont" to "Vermont",
    "virginia" to "Virginia",
    "washington" to "Washington",
    "west-virginia" to "West Virginia",
    "wisconsin" to "Wisconsin",
    "wyoming" to "Wyoming",
).map { EmbeddedSubdivisionSpec(it.first, it.second) }

private val embeddedMapSourceCatalog: List<MapSourceOptionDto> = buildList {
    add(
        embeddedCountryEntry(
            id = "geofabrik-canada",
            generatedPackId = "maps-boundary-overlay-canada",
            title = "Canada",
            groupLabel = "Canada",
            continentLabel = "North America",
            slug = "canada",
            boundaryIsoA3 = "CAN",
        ),
    )
    embeddedCanadianProvincesAndTerritories.forEach { subdivision ->
        add(
            embeddedNorthAmericaSubdivisionEntry(
                countryLabel = "Canada",
                countryIsoA3 = "CAN",
                subdivisionType = "Province",
                subdivision = subdivision,
            ),
        )
    }
    add(
        embeddedCountryEntry(
            id = "geofabrik-us",
            generatedPackId = "maps-boundary-overlay-united-states",
            title = "United States",
            groupLabel = "United States",
            continentLabel = "North America",
            slug = "united-states",
            boundaryIsoA3 = "USA",
        ),
    )
    embeddedUnitedStates.forEach { subdivision ->
        add(
            embeddedNorthAmericaSubdivisionEntry(
                countryLabel = "United States",
                countryIsoA3 = "USA",
                subdivisionType = "State",
                subdivision = subdivision,
            ),
        )
    }
    add(
        embeddedCountryEntry(
            id = "geofabrik-germany",
            generatedPackId = "maps-boundary-overlay-germany",
            title = "Germany",
            groupLabel = "Germany",
            continentLabel = "Europe",
            slug = "germany",
            boundaryIsoA3 = "DEU",
        ),
    )
    add(
        embeddedCountryEntry(
            id = "geofabrik-france",
            generatedPackId = "maps-boundary-overlay-france",
            title = "France",
            groupLabel = "France",
            continentLabel = "Europe",
            slug = "france",
            boundaryIsoA3 = "FRA",
        ),
    )
    add(
        embeddedCountryEntry(
            id = "geofabrik-ukraine",
            generatedPackId = "maps-boundary-overlay-ukraine",
            title = "Ukraine",
            groupLabel = "Ukraine",
            continentLabel = "Europe",
            slug = "ukraine",
            boundaryIsoA3 = "UKR",
        ),
    )
    add(
        embeddedCountryEntry(
            id = "geofabrik-japan",
            generatedPackId = "maps-boundary-overlay-japan",
            title = "Japan",
            groupLabel = "Japan",
            continentLabel = "Asia",
            slug = "japan",
            boundaryIsoA3 = "JPN",
        ),
    )
}

internal data class EmbeddedWikipediaCatalogEntry(
    val snapshot: String,
    val baseKey: String,
    val primaryFileName: String,
    val sizeBytes: Long,
    val downloadParts: List<PackDownloadPartDto>,
)

private val embeddedWikipediaCatalogLinePattern = Regex(
    """href="(wikipedia_en_[^"]+?\.zim(?:[a-z]{2})?)">[^<]+</a>\s+\d{2}-[A-Za-z]{3}-\d{4}\s+\d{2}:\d{2}\s+(\d+)""",
)
internal val embeddedWikipediaFileNamePattern = Regex(
    """^(wikipedia_en_.+)_((?:19|20)\d{2}-\d{2})\.(zim(?:[a-z]{2})?)$""",
)

internal fun embeddedWikipediaCatalogEntryFromManifest(
    dto: PackManifestDto,
): EmbeddedWikipediaCatalogEntry? {
    val match = embeddedWikipediaFileNamePattern.matchEntire(dto.fileName) ?: return null
    return EmbeddedWikipediaCatalogEntry(
        snapshot = match.groupValues[2],
        baseKey = match.groupValues[1],
        primaryFileName = dto.fileName,
        sizeBytes = dto.sizeBytes,
        downloadParts = dto.downloadParts.orEmpty(),
    )
}
private const val embeddedWikipediaArchiveWarning =
    "ZIM knowledge-vault archive from Wikimedia dumps. The current Android client installs it into local vault storage and treats it as a packaged knowledge source."

internal fun collectLatestWikipediaEntriesFromHtml(
    html: String,
): List<EmbeddedWikipediaCatalogEntry> {
    val entriesBySnapshotKey = linkedMapOf<String, MutableList<PackDownloadPartDto>>()
    val baseKeyBySnapshotKey = mutableMapOf<String, Pair<String, String>>()

    embeddedWikipediaCatalogLinePattern.findAll(html).forEach { match ->
        val fileName = match.groupValues[1]
        val sizeBytes = match.groupValues[2].toLongOrNull()?.takeIf { it > 0L } ?: return@forEach
        val fileNameMatch = embeddedWikipediaFileNamePattern.matchEntire(fileName) ?: return@forEach
        val baseKey = fileNameMatch.groupValues[1]
        val snapshot = fileNameMatch.groupValues[2]
        val snapshotKey = "$baseKey::$snapshot"
        baseKeyBySnapshotKey[snapshotKey] = baseKey to snapshot
        entriesBySnapshotKey.getOrPut(snapshotKey) { mutableListOf() }.add(
            PackDownloadPartDto(
                fileName = fileName,
                downloadUrl = "$embeddedWikipediaCatalogUrl$fileName",
                sizeBytes = sizeBytes,
                sha256 = "",
            ),
        )
    }

    val latestByBaseKey = linkedMapOf<String, EmbeddedWikipediaCatalogEntry>()
    entriesBySnapshotKey.forEach { (snapshotKey, parts) ->
        val (baseKey, snapshot) = baseKeyBySnapshotKey.getValue(snapshotKey)
        val sortedParts = parts.sortedBy(PackDownloadPartDto::fileName)
        val primaryPart = sortedParts.firstOrNull() ?: return@forEach
        val normalizedEntry = EmbeddedWikipediaCatalogEntry(
            snapshot = snapshot,
            baseKey = baseKey,
            primaryFileName = primaryPart.fileName,
            sizeBytes = sortedParts.sumOf(PackDownloadPartDto::sizeBytes),
            downloadParts = if (sortedParts.size > 1) sortedParts else emptyList(),
        )
        val previous = latestByBaseKey[baseKey]
        if (previous == null || normalizedEntry.snapshot > previous.snapshot) {
            latestByBaseKey[baseKey] = normalizedEntry
        }
    }

    return latestByBaseKey.values.toList()
}

internal fun embeddedKnowledgeVaultSourceOptionsFromHtml(
    html: String,
): List<KnowledgeVaultSourceOptionDto> = collectLatestWikipediaEntriesFromHtml(html)
    .map(::toEmbeddedKnowledgeVaultSourceOption)
    .sortedWith(compareBy(KnowledgeVaultSourceOptionDto::groupLabel, KnowledgeVaultSourceOptionDto::title))

internal fun toEmbeddedKnowledgeVaultSourceOption(
    entry: EmbeddedWikipediaCatalogEntry,
): KnowledgeVaultSourceOptionDto {
    val metadata = describeEmbeddedWikipediaArchive(entry.baseKey, entry.snapshot)
    return KnowledgeVaultSourceOptionDto(
        id = entry.baseKey.removePrefix("wikipedia_en_").replace("_", "-"),
        generatedPackId = "vault-${entry.baseKey.replace("_", "-")}-${entry.snapshot}",
        sourcePackId = "vault-wikipedia-catalog",
        title = metadata.title,
        languageLabel = "English",
        groupLabel = metadata.groupLabel,
        variantLabel = metadata.variantLabel,
        fileName = entry.primaryFileName,
        sizeBytes = entry.sizeBytes,
        description = metadata.description,
        formatSpec = "ZIM",
        providerLabel = "Wikimedia / Kiwix",
        downloadUrl = "$embeddedWikipediaCatalogUrl${entry.primaryFileName}",
        sourceUrl = embeddedWikipediaCatalogUrl,
        tags = metadata.tags,
        warning = embeddedWikipediaArchiveWarning,
        sha256 = "",
        downloadParts = entry.downloadParts,
    )
}

private data class EmbeddedWikipediaArchiveMetadata(
    val title: String,
    val groupLabel: String,
    val variantLabel: String,
    val description: String,
    val tags: List<String>,
)

private fun describeEmbeddedWikipediaArchive(
    baseKey: String,
    snapshot: String,
): EmbeddedWikipediaArchiveMetadata {
    val rawTopic = baseKey.removePrefix("wikipedia_en_")
    val parts = rawTopic.split("_")
    val variantToken = parts.lastOrNull().orEmpty()
    val variantLabel = when (variantToken) {
        "maxi" -> "Maxi"
        "mini" -> "Mini"
        "nopic" -> "No Pictures"
        else -> "Standard"
    }
    val topicParts = if (variantLabel == "Standard") parts else parts.dropLast(1)
    val topicSlug = topicParts.joinToString(" ").replace("-", " ").trim()

    val (groupLabel, subjectLabel) = when {
        topicSlug == "all" -> "Full Encyclopedias" to "English Wikipedia All Articles"
        topicSlug == "100" -> "Highlights" to "English Wikipedia 100 Articles"
        topicSlug.startsWith("top ") -> "Top Collections" to "English Wikipedia ${topicSlug.toTitleCase()}"
        topicSlug == "for schools" -> "Education" to "English Wikipedia For Schools"
        else -> "Topic Packs" to "English Wikipedia ${topicSlug.ifBlank { "Wikipedia" }.toTitleCase()}"
    }
    val title = if (variantLabel == "Standard") subjectLabel else "$subjectLabel ($variantLabel)"
    return EmbeddedWikipediaArchiveMetadata(
        title = title,
        groupLabel = groupLabel,
        variantLabel = variantLabel,
        description = "$title packaged as a Kiwix ZIM archive from the $snapshot Wikimedia dump.",
        tags = listOf("Knowledge Vault", "Wikipedia", "English", "Kiwix", "ZIM", variantLabel),
    )
}

private fun String.toTitleCase(): String = split(Regex("\\s+"))
    .filter(String::isNotBlank)
    .joinToString(" ") { part ->
        part.replaceFirstChar { char ->
            if (char.isLowerCase()) char.titlecase() else char.toString()
        }
    }
