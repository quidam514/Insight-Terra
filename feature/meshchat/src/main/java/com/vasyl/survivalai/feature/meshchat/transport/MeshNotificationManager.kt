package com.vasyl.survivalai.feature.meshchat.transport

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vasyl.survivalai.feature.meshchat.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

object MeshNotificationChannels {
    const val runtimeChannelId = "mesh-runtime"
    const val messagesChannelId = "mesh-messages"
    const val runtimeNotificationId = 4041
}

object MeshForegroundServiceTypes {
    val runtimeType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
}

interface MeshMessageNotifier {
    fun showIncomingMessage(conversationId: String, title: String, body: String)
}

@Singleton
class MeshNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : MeshMessageNotifier {
    fun ensureChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                MeshNotificationChannels.runtimeChannelId,
                context.getString(R.string.mesh_runtime_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = context.getString(R.string.mesh_runtime_notification_channel_description)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                MeshNotificationChannels.messagesChannelId,
                context.getString(R.string.mesh_message_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.mesh_message_notification_channel_description)
            },
        )
    }

    fun buildRuntimeNotification(): Notification = NotificationCompat.Builder(
        context,
        MeshNotificationChannels.runtimeChannelId,
    )
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setContentTitle(context.getString(R.string.mesh_runtime_notification_title))
        .setContentText(context.getString(R.string.mesh_runtime_notification_body))
        .setOngoing(true)
        .setSilent(true)
        .setContentIntent(openAppIntent())
        .build()

    override fun showIncomingMessage(
        conversationId: String,
        title: String,
        body: String,
    ) {
        if (!canPostNotifications()) return
        ensureChannels()
        val notification = NotificationCompat.Builder(context, MeshNotificationChannels.messagesChannelId)
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title.ifBlank { context.getString(R.string.mesh_message_notification_title) })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(buildPublicIncomingMessageNotification())
            .setAutoCancel(true)
            .setContentIntent(openAppIntent())
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        runCatching {
            NotificationManagerCompat.from(context).notify(conversationId.stableNotificationId(), notification)
        }.onFailure { error ->
            if (error !is SecurityException) throw error
        }
    }

    private fun buildPublicIncomingMessageNotification(): Notification = NotificationCompat.Builder(
        context,
        MeshNotificationChannels.messagesChannelId,
    )
        .setSmallIcon(android.R.drawable.stat_notify_chat)
        .setContentTitle(context.getString(R.string.mesh_message_notification_title))
        .setContentText(context.getString(R.string.mesh_message_notification_private_body))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setAutoCancel(true)
        .setContentIntent(openAppIntent())
        .build()

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openAppIntent(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun String.stableNotificationId(): Int = Math.floorMod(hashCode(), Int.MAX_VALUE - 10_000) + 10_000
}
