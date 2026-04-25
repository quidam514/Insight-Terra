package com.vasyl.survivalai.feature.onboarding

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.google.gson.Gson
import com.vasyl.survivalai.core.common.model.PackStoreSummary
import com.vasyl.survivalai.core.data.repository.PacksRepository
import com.vasyl.survivalai.core.network.repository.PackageStoreRepository
import java.io.File

class OnboardingPackProvisionWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    private val dependencies: OnboardingPackProvisionWorkerEntryPoint by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            OnboardingPackProvisionWorkerEntryPoint::class.java,
        )
    }

    override suspend fun doWork(): Result {
        val packJson = inputData.getString(KEY_PACK_JSON)
            ?: return Result.failure(
                workDataOf(KEY_MESSAGE to "Missing package payload for onboarding provisioning."),
            )
        val pack = runCatching {
            gson.fromJson(packJson, PackStoreSummary::class.java)
        }.getOrElse {
            return Result.failure(
                workDataOf(KEY_MESSAGE to "Unable to parse package payload for onboarding provisioning."),
            )
        }

        setProgress(provisioningProgressData(stage = PackProvisionStage.Downloading))

        val downloadedFile = runCatching {
            dependencies.packageStoreRepository().downloadToCache(pack) { downloadedBytes, totalBytes ->
                setProgressAsync(
                    provisioningProgressData(
                        stage = PackProvisionStage.Downloading,
                        downloadedBytes = downloadedBytes,
                        totalBytes = totalBytes,
                    ),
                )
            }
        }.getOrElse { throwable ->
            return Result.failure(
                provisioningProgressData(
                    stage = PackProvisionStage.Failed,
                    message = throwable.message ?: "Package download failed.",
                ),
            )
        }

        val installResult = try {
            setProgress(provisioningProgressData(stage = PackProvisionStage.Installing))
            dependencies.packsRepository().installPackageStorePack(
                pack = pack,
                downloadedFile = downloadedFile,
                modality = resolveOnboardingModelModality(pack),
            )
        } finally {
            downloadedFile.deleteDownloadedPayload()
        }

        if (!installResult.isSuccess) {
            return Result.failure(
                provisioningProgressData(
                    stage = PackProvisionStage.Failed,
                    message = installResult.errorMessage ?: "Package install failed.",
                ),
            )
        }

        setProgress(provisioningProgressData(stage = PackProvisionStage.Verifying))

        return Result.success(
            provisioningProgressData(
                stage = PackProvisionStage.Ready,
                downloadedBytes = pack.sizeBytes.takeIf { it > 0L },
                totalBytes = pack.sizeBytes.takeIf { it > 0L },
                message = installResult.successMessage,
            ),
        )
    }

    private fun provisioningProgressData(
        stage: PackProvisionStage,
        downloadedBytes: Long? = null,
        totalBytes: Long? = null,
        message: String? = null,
    ): Data = workDataOf(
        KEY_STAGE to stage.name,
        KEY_DOWNLOADED_BYTES to (downloadedBytes ?: -1L),
        KEY_TOTAL_BYTES to (totalBytes ?: -1L),
        KEY_MESSAGE to message.orEmpty(),
    )

    private companion object {
        val gson = Gson()
    }
}

internal const val onboardingProvisionWorkNamePrefix = "onboarding_provision_pack_"
internal const val KEY_PACK_JSON = "key_pack_json"
internal const val KEY_STAGE = "key_stage"
internal const val KEY_DOWNLOADED_BYTES = "key_downloaded_bytes"
internal const val KEY_TOTAL_BYTES = "key_total_bytes"
internal const val KEY_MESSAGE = "key_message"

internal fun onboardingProvisionWorkName(packId: String): String = "$onboardingProvisionWorkNamePrefix$packId"

internal fun Data.toPackProvisionSnapshot(): PackProvisionSnapshot {
    val stage = getString(KEY_STAGE)
        ?.runCatching(PackProvisionStage::valueOf)
        ?.getOrNull()
        ?: PackProvisionStage.Waiting
    val downloadedBytes = getLong(KEY_DOWNLOADED_BYTES, -1L).takeIf { it >= 0L }
    val totalBytes = getLong(KEY_TOTAL_BYTES, -1L).takeIf { it >= 0L }
    val message = getString(KEY_MESSAGE)?.takeIf(String::isNotBlank)
    return PackProvisionSnapshot(
        stage = stage,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        message = message,
    )
}

private fun File.deleteDownloadedPayload() {
    if (!exists()) return
    if (isDirectory) {
        deleteRecursively()
    } else {
        delete()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface OnboardingPackProvisionWorkerEntryPoint {
    fun packageStoreRepository(): PackageStoreRepository
    fun packsRepository(): PacksRepository
}
