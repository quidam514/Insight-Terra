package com.vasyl.survivalai.feature.meshchat.transport

import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MeshForegroundService : Service() {
    @Inject
    lateinit var runtimeController: MeshRuntimeController

    @Inject
    lateinit var meshNotificationManager: MeshNotificationManager

    override fun onCreate() {
        super.onCreate()
        meshNotificationManager.ensureChannels()
        startForegroundWithDataSyncType()
        runtimeController.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runtimeController.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundWithDataSyncType() {
        val notification = meshNotificationManager.buildRuntimeNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                MeshNotificationChannels.runtimeNotificationId,
                notification,
                MeshForegroundServiceTypes.runtimeType,
            )
        } else {
            startForeground(MeshNotificationChannels.runtimeNotificationId, notification)
        }
    }
}
