package com.vasyl.survivalai.app

import android.app.Application
import com.vasyl.survivalai.feature.meshchat.transport.MeshForegroundServiceStarter
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre

@HiltAndroidApp
class SurvivalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        MeshForegroundServiceStarter.startIfAllowed(this)
    }
}
