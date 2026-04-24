package com.vasyl.survivalai.core.storage

import android.os.StatFs
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StorageMonitor @Inject constructor(
    private val storageManager: StorageManager,
) {
    fun availableAppBytes(): Long {
        val stat = StatFs(storageManager.appStorageRoot().absolutePath)
        return stat.availableBytes
    }

    fun totalAppBytes(): Long {
        val stat = StatFs(storageManager.appStorageRoot().absolutePath)
        return stat.totalBytes
    }
}
