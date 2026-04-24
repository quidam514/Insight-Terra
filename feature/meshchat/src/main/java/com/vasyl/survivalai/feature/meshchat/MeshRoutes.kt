package com.vasyl.survivalai.feature.meshchat

object MeshRoutes {
    const val root = "meshchat"
    const val nearby = "meshchat/nearby"
    const val settings = "meshchat/settings"
    const val conversationArgument = "conversationId"
    const val conversationPattern = "meshchat/conversation/{$conversationArgument}"

    fun conversationRoute(conversationId: String): String = "meshchat/conversation/$conversationId"
}

const val meshChatRoute = MeshRoutes.root
const val meshChatNearbyRoute = MeshRoutes.nearby
const val meshChatSettingsRoute = MeshRoutes.settings

fun meshChatConversationRoute(conversationId: String): String = MeshRoutes.conversationRoute(conversationId)
