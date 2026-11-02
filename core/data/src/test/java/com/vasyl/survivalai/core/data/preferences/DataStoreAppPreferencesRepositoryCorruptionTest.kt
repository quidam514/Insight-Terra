package com.vasyl.survivalai.core.data.preferences

import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DataStoreAppPreferencesRepositoryCorruptionTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun corruptPreferencesFile() {
        val file = context.preferencesDataStoreFile("survival_preferences.preferences_pb")
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(64) { (it * 31 + 7).toByte() })
    }

    @Test
    fun corruptPreferencesFileStillReadsAsFreshDefaults() = runBlocking {
        corruptPreferencesFile()
        val repository = DataStoreAppPreferencesRepository(context)

        assertFalse(repository.observePreferences().first().onboardingComplete)
    }

    @Test
    fun corruptPreferencesFileDoesNotBlockSavingNewPreferences() = runBlocking {
        corruptPreferencesFile()
        val repository = DataStoreAppPreferencesRepository(context)

        repository.setOnboardingComplete(true)

        assertTrue(repository.observePreferences().first().onboardingComplete)
    }
}
