package com.vasyl.survivalai.core.vision.plant

import com.vasyl.survivalai.core.common.model.PlantInstalledAssetBundle
import com.vasyl.survivalai.core.common.model.PlantRecognitionResult
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

interface PlantRecognitionService {
    suspend fun identify(
        imagePath: String,
        installedBundle: PlantInstalledAssetBundle,
    ): PlantRecognitionResult
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PlantRecognitionModule {
    @Binds
    @Singleton
    abstract fun bindPlantRecognitionService(
        implementation: TflitePlantRecognitionService,
    ): PlantRecognitionService
}
