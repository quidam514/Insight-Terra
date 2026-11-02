package com.vasyl.survivalai.feature.meshchat.transport

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

object MeshForegroundServiceStarter {
    fun startIfAllowed(context: Context): Boolean {
        val applicationContext = context.applicationContext
        if (!applicationContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            return false
        }
        val adapter = applicationContext.getSystemService(BluetoothManager::class.java)?.adapter
        if (adapter?.isEnabled != true) return false
        if (!hasRequiredRuntimePermissions(applicationContext)) return false
        return startForegroundServiceSafely(
            applicationContext,
            Intent(applicationContext, MeshForegroundService::class.java),
        )
    }

    fun hasRequiredRuntimePermissions(context: Context): Boolean =
        requiredRuntimePermissions().all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
        }

    fun requiredRuntimePermissions(): List<String> = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_ADVERTISE)
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
}

/**
 * Starts the mesh runtime without letting a rejected start take the process down. Android 12+ refuses
 * foreground service starts while the app is in the background (for example when WorkManager or a
 * broadcast launched the process), which surfaces as an [IllegalStateException]; a missing
 * foreground-service-type permission surfaces as a [SecurityException].
 */
internal fun startForegroundServiceSafely(
    context: Context,
    intent: Intent,
    start: (Context, Intent) -> Unit = ContextCompat::startForegroundService,
): Boolean = try {
    start(context, intent)
    true
} catch (error: IllegalStateException) {
    Log.w(TAG, "Mesh runtime start was rejected by the system; it will start when the app is opened.", error)
    false
} catch (error: SecurityException) {
    Log.w(TAG, "Mesh runtime start is missing a required permission.", error)
    false
}

private const val TAG = "MeshForegroundStarter"
