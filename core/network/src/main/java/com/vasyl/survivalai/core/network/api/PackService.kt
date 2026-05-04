package com.vasyl.survivalai.core.network.api

import com.vasyl.survivalai.core.network.model.DeviceCapabilityRequest
import com.vasyl.survivalai.core.network.model.DeviceCapabilityResponse
import com.vasyl.survivalai.core.network.model.KnowledgeVaultSourceOptionDto
import com.vasyl.survivalai.core.network.model.MapSourceOptionDto
import com.vasyl.survivalai.core.network.model.PackDownloadUrlRequest
import com.vasyl.survivalai.core.network.model.PackDownloadUrlResponse
import com.vasyl.survivalai.core.network.model.PackManifestDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.POST

interface PackService {
    @GET("packs")
    suspend fun getPacks(): List<PackManifestDto>

    @POST("packs/download-url")
    suspend fun getDownloadUrl(@Body request: PackDownloadUrlRequest): PackDownloadUrlResponse

    @GET("map-sources/{packId}/options")
    suspend fun getMapSourceOptions(@Path("packId") packId: String): List<MapSourceOptionDto>

    @GET("knowledge-vault-sources/{packId}/options")
    suspend fun getKnowledgeVaultSourceOptions(
        @Path("packId") packId: String,
    ): List<KnowledgeVaultSourceOptionDto>

    @POST("device/capability")
    suspend fun submitCapability(@Body request: DeviceCapabilityRequest): DeviceCapabilityResponse
}
