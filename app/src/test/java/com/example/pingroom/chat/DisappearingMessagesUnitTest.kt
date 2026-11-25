package com.example.pingroom.chat

import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisappearingMessagesUnitTest {

    @Test
    fun message_withFutureExpiresAt_isNotExpired() {
        val now = System.currentTimeMillis()
        val futureExpiration = now + 86400000L // 24 hours later
        val msg = Message(
            id = "msg1",
            content = "Hello",
            timestamp = now,
            expiresAt = futureExpiration
        )

        assertFalse(msg.isExpired)
    }

    @Test
    fun message_withPastExpiresAt_isExpired() {
        val now = System.currentTimeMillis()
        val pastExpiration = now - 5000L // 5 seconds ago
        val msg = Message(
            id = "msg2",
            content = "Old secret",
            timestamp = now - 100000L,
            expiresAt = pastExpiration
        )

        assertTrue(msg.isExpired)
    }

    @Test
    fun message_withNullExpiresAt_isNeverExpired() {
        val msg = Message(
            id = "msg3",
            content = "Permanent message",
            timestamp = System.currentTimeMillis(),
            expiresAt = null
        )

        assertFalse(msg.isExpired)
    }

    @Test
    fun messageList_filteringExpiredMessages_retainsOnlyActive() {
        val now = System.currentTimeMillis()
        val activeMsg1 = Message(id = "1", expiresAt = null)
        val activeMsg2 = Message(id = "2", expiresAt = now + 60000)
        val expiredMsg = Message(id = "3", expiresAt = now - 60000)

        val allMessages = listOf(activeMsg1, activeMsg2, expiredMsg)
        val filtered = allMessages.filter { it.expiresAt == null || it.expiresAt > now }

        assertEquals(2, filtered.size)
        assertTrue(filtered.any { it.id == "1" })
        assertTrue(filtered.any { it.id == "2" })
        assertFalse(filtered.any { it.id == "3" })
    }
}
