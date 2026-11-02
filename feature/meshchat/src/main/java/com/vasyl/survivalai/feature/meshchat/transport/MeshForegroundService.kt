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

    /**
     * Android 15+ caps dataSync foreground services and calls this when the budget is spent. The service
     * must stop promptly or the system crashes the app. The budget resets when the user next opens the
     * app, and [MeshForegroundServiceStarter] restarts the runtime at that point.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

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
