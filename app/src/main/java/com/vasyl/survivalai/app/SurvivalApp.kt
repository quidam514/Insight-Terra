package com.vasyl.survivalai.app

import android.app.Application
import com.vasyl.survivalai.feature.maps.OfflineArchiveTileProvider
import com.vasyl.survivalai.feature.meshchat.transport.MeshForegroundServiceStarter
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre

@HiltAndroidApp
class SurvivalApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
        OfflineArchiveTileProvider.installHttpClient()
        MeshForegroundServiceStarter.startIfAllowed(this)
    }
}
