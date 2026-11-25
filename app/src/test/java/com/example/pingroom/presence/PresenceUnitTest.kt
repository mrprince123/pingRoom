package com.example.pingroom.presence

import com.example.pingroom.presence.data.UserPresence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PresenceUnitTest {

    @Test
    fun userPresence_onlineState_evaluatesIsOnlineTrue() {
        val presence = UserPresence(state = "online", lastSeen = 1711314000000L)
        assertTrue(presence.isOnline)
        assertEquals("online", presence.state)
    }

    @Test
    fun userPresence_offlineState_evaluatesIsOnlineFalse() {
        val presence = UserPresence(state = "offline", lastSeen = 1711314000000L)
        assertFalse(presence.isOnline)
        assertEquals("offline", presence.state)
        assertTrue(presence.lastSeen > 0L)
    }
}
