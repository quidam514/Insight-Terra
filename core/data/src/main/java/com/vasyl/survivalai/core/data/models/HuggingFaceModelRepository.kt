package com.vasyl.survivalai.core.data.models

import com.vasyl.survivalai.core.common.model.CompatibleModelSummary
import com.vasyl.survivalai.core.common.model.HardwareProfile
import com.vasyl.survivalai.core.network.huggingface.HuggingFaceApiService
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class HuggingFaceModelRepository @Inject constructor(
    private val apiService: HuggingFaceApiService,
    private val modelMapper: HuggingFaceModelMapper,
    private val compatibilityEngine: HuggingFaceCompatibilityEngine,
    private val recommendationEngine: HuggingFaceRecommendationEngine,
) {
    private val cacheMutex = Mutex()
    private var cachedCatalog: List<CompatibilityPrunedModel> = emptyList()
    private val searchCache = mutableMapOf<String, List<CompatibilityPrunedModel>>()

    suspend fun fetchCompatibleCatalog(
        hardwareProfile: HardwareProfile,
        forceRefresh: Boolean = false,
    ): List<CompatibleModelSummary> {
        val compatibleModels = cacheMutex.withLock {
            if (forceRefresh || cachedCatalog.isEmpty()) {
                cachedCatalog = loadCuratedCatalog()
            }
            cachedCatalog
        }
        return compatibleModels.mapNotNull { model ->
            recommendationEngine.applyRecommendation(
                candidate = model,
                hardwareProfile = hardwareProfile,
            )
        }.sortedWith(
            compareByDescending<CompatibleModelSummary> { it.recommendationScore }
                .thenBy { it.estimatedStorageGb }
                .thenByDescending { it.downloads },
        )
    }

    suspend fun searchCompatibleCatalog(
        hardwareProfile: HardwareProfile,
        query: String,
        forceRefresh: Boolean = false,
    ): List<CompatibleModelSummary> {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isBlank()) {
            return fetchCompatibleCatalog(hardwareProfile = hardwareProfile, forceRefresh = forceRefresh)
        }
        val compatibleModels = cacheMutex.withLock {
            if (forceRefresh || searchCache[normalizedQuery] == null) {
                searchCache[normalizedQuery] = loadSearchCatalog(normalizedQuery)
            }
            searchCache[normalizedQuery].orEmpty()
        }
        return compatibleModels.mapNotNull { model ->
            recommendationEngine.applyRecommendation(
                candidate = model,
                hardwareProfile = hardwareProfile,
            )
        }.sortedWith(
            compareByDescending<CompatibleModelSummary> { it.recommendationScore }
                .thenBy { it.estimatedStorageGb }
                .thenByDescending { it.downloads },
        )
    }

    private suspend fun loadCuratedCatalog(): List<CompatibilityPrunedModel> = coroutineScope {
        curatedHuggingFaceCatalogSeeds.map { seed ->
            async {
                runCatching {
                    val repo = apiService.fetchRepo(seed.repoId)
                    val files = apiService.fetchRepoTree(seed.repoId)
                    val candidate = modelMapper.map(
                        seed = seed,
                        repo = repo,
                        files = files,
                    )
                    compatibilityEngine.compatibleModelOrNull(candidate) { path ->
                        apiService.buildDownloadUrl(
                            repoId = seed.repoId,
                            revision = "main",
                            filePath = path,
                        )
                    }
                }.getOrNull()
            }
        }.awaitAll().filterNotNull()
    }

    private suspend fun loadSearchCatalog(query: String): List<CompatibilityPrunedModel> = coroutineScope {
        apiService.searchRepos(query = query)
            .distinctBy { it.repoId }
            .map { repo ->
                async {
                    runCatching {
                        val files = apiService.fetchRepoTree(repo.repoId)
                        val candidate = modelMapper.mapSearchedRepo(
                            repo = repo,
                            files = files,
                        )
                        compatibilityEngine.compatibleModelOrNull(candidate) { path ->
                            apiService.buildDownloadUrl(
                                repoId = repo.repoId,
                                revision = "main",
                                filePath = path,
                            )
                        }
                    }.getOrNull()
                }
            }
            .awaitAll()
            .filterNotNull()
    }
}
