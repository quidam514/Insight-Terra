package com.vasyl.survivalai.feature.meshchat.di

import com.vasyl.survivalai.feature.meshchat.data.MeshConversationStore
import com.vasyl.survivalai.feature.meshchat.data.MeshMessageStore
import com.vasyl.survivalai.feature.meshchat.data.MeshPeerStore
import com.vasyl.survivalai.feature.meshchat.data.RoomMeshConversationStore
import com.vasyl.survivalai.feature.meshchat.data.RoomMeshMessageStore
import com.vasyl.survivalai.feature.meshchat.data.RoomMeshPeerStore
import com.vasyl.survivalai.feature.meshchat.identity.DefaultMeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.identity.MeshIdentityManager
import com.vasyl.survivalai.feature.meshchat.protocol.MeshDuplicateFilter
import com.vasyl.survivalai.feature.meshchat.transport.HybridMeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.MeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.ble.BleMeshTransportManager
import com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrRelayGateway
import com.vasyl.survivalai.feature.meshchat.transport.nostr.NostrRelayManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MeshChatBindings {
    @Binds
    @Singleton
    abstract fun bindMeshIdentityManager(
        implementation: DefaultMeshIdentityManager,
    ): MeshIdentityManager

    @Binds
    @Singleton
    abstract fun bindMeshTransportManager(
        implementation: HybridMeshTransportManager,
    ): MeshTransportManager

    @Binds
    @Singleton
    abstract fun bindMeshPeerStore(
        implementation: RoomMeshPeerStore,
    ): MeshPeerStore

    @Binds
    @Singleton
    abstract fun bindMeshConversationStore(
        implementation: RoomMeshConversationStore,
    ): MeshConversationStore

    @Binds
    @Singleton
    abstract fun bindMeshMessageStore(
        implementation: RoomMeshMessageStore,
    ): MeshMessageStore

    @Binds
    @Singleton
    abstract fun bindNostrRelayGateway(
        implementation: NostrRelayManager,
    ): NostrRelayGateway
}

@Module
@InstallIn(SingletonComponent::class)
object MeshChatProviders {
    @Provides
    @Singleton
    fun provideMeshDuplicateFilter(): MeshDuplicateFilter = MeshDuplicateFilter()
}
