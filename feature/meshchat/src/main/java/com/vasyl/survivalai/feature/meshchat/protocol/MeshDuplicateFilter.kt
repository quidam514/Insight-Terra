package com.vasyl.survivalai.feature.meshchat.protocol

class MeshDuplicateFilter(
    private val windowSize: Int = 256,
) {
    private val seen = LinkedHashMap<String, Long>(windowSize, 0.75f, true)

    @Synchronized
    fun isDuplicate(senderId: String, messageId: String): Boolean {
        val key = "$senderId:$messageId"
        if (seen.containsKey(key)) {
            return true
        }
        seen[key] = System.currentTimeMillis()
        trimToWindow()
        return false
    }

    private fun trimToWindow() {
        while (seen.size > windowSize) {
            val oldestKey = seen.entries.iterator().next().key
            seen.remove(oldestKey)
        }
    }

    @Synchronized
    fun clear() {
        seen.clear()
    }
}
