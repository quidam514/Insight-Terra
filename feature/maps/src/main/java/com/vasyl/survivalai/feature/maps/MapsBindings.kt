package com.vasyl.survivalai.feature.maps

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MapsBindings {
    @Binds
    @Singleton
    abstract fun bindLocationContextProvider(
        implementation: DefaultLocationContextProvider,
    ): LocationContextProvider

    @Binds
    @Singleton
    abstract fun bindMapPackResolver(
        implementation: OfflineMapPackResolver,
    ): MapPackResolver

    @Binds
    @Singleton
    abstract fun bindMapsInterchangeRepository(
        implementation: DefaultMapsInterchangeRepository,
    ): MapsInterchangeRepository

    @Binds
    @Singleton
    abstract fun bindMapsRegionalCatalogRepository(
        implementation: DefaultMapsRegionalCatalogRepository,
    ): MapsRegionalCatalogRepository
}
