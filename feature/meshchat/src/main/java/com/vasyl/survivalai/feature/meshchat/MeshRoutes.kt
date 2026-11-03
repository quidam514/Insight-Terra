package com.vasyl.survivalai.feature.meshchat

import java.net.URLEncoder

object MeshRoutes {
    const val root = "meshchat"
    const val nearby = "meshchat/nearby"
    const val settings = "meshchat/settings"
    const val conversationArgument = "conversationId"
    const val conversationPattern = "meshchat/conversation/{$conversationArgument}"

    fun conversationRoute(conversationId: String): String =
        "meshchat/conversation/" + URLEncoder.encode(conversationId, Charsets.UTF_8.name()).replace("+", "%20")
}

const val meshChatRoute = MeshRoutes.root
const val meshChatNearbyRoute = MeshRoutes.nearby
const val meshChatSettingsRoute = MeshRoutes.settings

fun meshChatConversationRoute(conversationId: String): String = MeshRoutes.conversationRoute(conversationId)
