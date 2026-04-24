package com.vasyl.survivalai.feature.meshchat.transport

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.vasyl.survivalai.feature.meshchat.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MeshForegroundService : Service() {
    @Inject
    lateinit var runtimeController: MeshRuntimeController

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        startForeground(notificationId, buildNotification())
        runtimeController.start()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runtimeController.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification() = NotificationCompat.Builder(this, notificationChannelId)
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setContentTitle(getString(R.string.mesh_runtime_notification_title))
        .setContentText(getString(R.string.mesh_runtime_notification_body))
        .setOngoing(true)
        .setSilent(true)
        .build()

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            notificationChannelId,
            getString(R.string.mesh_runtime_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.mesh_runtime_notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val notificationChannelId = "mesh-runtime"
        const val notificationId = 4041
    }
}
