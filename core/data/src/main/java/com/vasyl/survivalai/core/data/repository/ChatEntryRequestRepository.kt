package com.vasyl.survivalai.core.data.repository

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ChatEntryAction {
    NewSession,
    AttachFiles,
    AttachImages,
    AttachLocation,
}

@Singleton
class ChatEntryRequestRepository @Inject constructor() {
    private val pendingAction = MutableStateFlow<ChatEntryAction?>(null)

    fun observePendingAction(): StateFlow<ChatEntryAction?> = pendingAction.asStateFlow()

    fun request(action: ChatEntryAction) {
        pendingAction.value = action
    }

    fun clear() {
        pendingAction.value = null
    }
}
