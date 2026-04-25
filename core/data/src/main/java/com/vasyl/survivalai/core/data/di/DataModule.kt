package com.vasyl.survivalai.core.data.di

import android.content.Context
import androidx.room.Room
import com.vasyl.survivalai.core.data.db.SurvivalDatabase
import com.vasyl.survivalai.core.data.db.SurvivalDatabaseMigrations
import com.vasyl.survivalai.core.data.preferences.AppPreferencesRepository
import com.vasyl.survivalai.core.data.preferences.DataStoreAppPreferencesRepository
import com.vasyl.survivalai.core.data.repository.DefaultMapPackLifecycleManager
import com.vasyl.survivalai.core.data.repository.MapPackLifecycleManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /**
     * Provides the persisted app database with explicit migration registration.
     */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SurvivalDatabase =
        Room.databaseBuilder(context, SurvivalDatabase::class.java, "survival.db")
            // AUDIT-012: Missing migrations must fail loudly instead of deleting user data.
            .addMigrations(*SurvivalDatabaseMigrations.ALL)
            .build()

    @Provides
    fun provideAgentsDao(database: SurvivalDatabase) = database.agentsDao()

    @Provides
    fun provideChatDao(database: SurvivalDatabase) = database.chatDao()

    @Provides
    fun provideMeshPeerDao(database: SurvivalDatabase) = database.meshPeerDao()

    @Provides
    fun provideMeshConversationDao(database: SurvivalDatabase) = database.meshConversationDao()

    @Provides
    fun provideMeshMessageDao(database: SurvivalDatabase) = database.meshMessageDao()

    @Provides
    fun provideMeshPathPointDao(database: SurvivalDatabase) = database.meshPathPointDao()

    @Provides
    fun provideVaultDao(database: SurvivalDatabase) = database.vaultDao()

    @Provides
    fun provideMapsDao(database: SurvivalDatabase) = database.mapsDao()

    @Provides
    fun providePacksDao(database: SurvivalDatabase) = database.packsDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesModule {
    @Binds
    @Singleton
    abstract fun bindAppPreferencesRepository(
        implementation: DataStoreAppPreferencesRepository,
    ): AppPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindMapPackLifecycleManager(
        implementation: DefaultMapPackLifecycleManager,
    ): MapPackLifecycleManager
}
