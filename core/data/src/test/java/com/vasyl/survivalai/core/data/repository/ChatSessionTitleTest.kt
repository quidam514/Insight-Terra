package com.vasyl.survivalai.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSessionTitleTest {
    @Test
    fun legacyTimestampTitlesDisplayAsNewChat() {
        assertEquals("New chat", displayChatSessionTitle("Field Session 1793630816723"))
    }

    @Test
    fun customAndCurrentTitlesAreLeftAlone() {
        assertEquals("Route to the lake", displayChatSessionTitle("Route to the lake"))
        assertEquals("Field Session notes", displayChatSessionTitle("Field Session notes"))
        assertEquals("New chat 11/2/26, 12:18 PM", displayChatSessionTitle("New chat 11/2/26, 12:18 PM"))
    }

    @Test
    fun bothDefaultPrefixesCountAsUntitled() {
        assertTrue(isDefaultChatSessionTitle("New chat 11/2/26, 12:18 PM"))
        assertTrue(isDefaultChatSessionTitle("Field Session 1793630816723"))
        assertFalse(isDefaultChatSessionTitle("Route to the lake"))
    }
}
