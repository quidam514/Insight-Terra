package com.vasyl.survivalai.app

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import com.vasyl.survivalai.feature.meshchat.transport.MeshForegroundService
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre

@HiltAndroidApp
class SurvivalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        ContextCompat.startForegroundService(
            this,
            Intent(this, MeshForegroundService::class.java),
        )
    }
}
