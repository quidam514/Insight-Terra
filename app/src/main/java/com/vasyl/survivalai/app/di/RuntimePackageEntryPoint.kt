package com.vasyl.survivalai.app.di

import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.AgentRepository
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.data.repository.VaultRepository
import com.vasyl.survivalai.core.llm.ModelPreflightService
import com.vasyl.survivalai.core.llm.ModelSmokeTestService
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import com.vasyl.survivalai.feature.maps.MapsRegionalCatalogRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RuntimePackageEntryPoint {
    fun preferencesRepository(): AppPreferencesRepository
    fun packsRepository(): PacksRepository
    fun agentRepository(): AgentRepository
    fun mapPackLifecycleManager(): MapPackLifecycleManager
    fun vaultRepository(): VaultRepository
    fun modelPreflightService(): ModelPreflightService
    fun modelSmokeTestService(): ModelSmokeTestService
    fun packageStoreRepository(): PackageStoreRepository
    fun mapsRegionalCatalogRepository(): MapsRegionalCatalogRepository
}
