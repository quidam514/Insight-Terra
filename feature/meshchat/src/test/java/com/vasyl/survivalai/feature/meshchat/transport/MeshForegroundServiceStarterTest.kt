package com.vasyl.survivalai.feature.meshchat.transport

import android.content.Context
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MeshForegroundServiceStarterTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val intent = Intent(context, MeshForegroundService::class.java)

    @Test
    fun reportsSuccessWhenTheSystemAcceptsTheStart() {
        var started: Intent? = null

        val result = startForegroundServiceSafely(context, intent) { _, requested -> started = requested }

        assertTrue(result)
        assertEquals(intent, started)
    }

    @Test
    fun returnsFalseInsteadOfCrashingWhenAndroidRejectsABackgroundStart() {
        // ForegroundServiceStartNotAllowedException (API 31+) is an IllegalStateException.
        val result = startForegroundServiceSafely(context, intent) { _, _ ->
            throw IllegalStateException("startForegroundService() not allowed due to mAllowStartForeground false")
        }

        assertFalse(result)
    }

    @Test
    fun returnsFalseWhenTheForegroundServiceTypePermissionIsMissing() {
        val result = startForegroundServiceSafely(context, intent) { _, _ ->
            throw SecurityException("Starting FGS with type dataSync requires permissions")
        }

        assertFalse(result)
    }

    @Test
    fun serviceHandlesTheAndroid15ForegroundServiceTimeout() {
        // dataSync services are capped on Android 15+. Without onTimeout the system crashes the app
        // after a grace period, so the service must stop itself when asked.
        val intType = Int::class.javaPrimitiveType
        val handler = MeshForegroundService::class.java.declaredMethods.firstOrNull { method ->
            method.name == "onTimeout" && method.parameterTypes.toList() == listOf(intType, intType)
        }

        assertNotNull("MeshForegroundService must override onTimeout(int, int)", handler)
    }
}
