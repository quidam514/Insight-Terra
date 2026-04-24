package com.vasyl.survivalai.feature.meshchat.protocol

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeshDuplicateFilterTest {

    @Test
    fun `duplicate filter returns true on repeated sender and message id`() {
        val filter = MeshDuplicateFilter(windowSize = 4)

        assertFalse(filter.isDuplicate(senderId = "alpha", messageId = "msg-1"))
        assertTrue(filter.isDuplicate(senderId = "alpha", messageId = "msg-1"))
    }

    @Test
    fun `duplicate filter evicts oldest entries when window exceeded`() {
        val filter = MeshDuplicateFilter(windowSize = 2)

        assertFalse(filter.isDuplicate("alpha", "msg-1"))
        assertFalse(filter.isDuplicate("alpha", "msg-2"))
        assertFalse(filter.isDuplicate("alpha", "msg-3"))
        assertFalse(filter.isDuplicate("alpha", "msg-1"))
    }
}
