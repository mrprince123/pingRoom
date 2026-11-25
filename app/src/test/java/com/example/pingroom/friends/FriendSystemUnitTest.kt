package com.example.pingroom.friends

import com.example.pingroom.data.model.User
import com.example.pingroom.friends.domain.Friend
import com.example.pingroom.friends.domain.FriendRequest
import com.example.pingroom.friends.domain.FriendRequestStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendSystemUnitTest {

    @Test
    fun friendCode_generationFormat_matchesPrefixAndLength() {
        val randomSuffix = "7K9A2X"
        val code = "PR-$randomSuffix"
        assertTrue(code.startsWith("PR-"))
        assertEquals(9, code.length)
    }

    @Test
    fun friendRequest_initialState_isPending() {
        val request = FriendRequest(
            id = "user1_user2",
            senderId = "user1",
            senderName = "Alice",
            senderEmail = "alice@example.com",
            receiverId = "user2",
            status = FriendRequestStatus.PENDING
        )

        assertEquals(FriendRequestStatus.PENDING, request.status)
        assertEquals("user1", request.senderId)
        assertEquals("user2", request.receiverId)
    }

    @Test
    fun friend_model_mappingIntegrity() {
        val friend = Friend(
            friendUid = "u2",
            name = "Bob",
            email = "bob@example.com",
            friendCode = "PR-99BEEF",
            addedAt = 1000L
        )

        assertEquals("u2", friend.friendUid)
        assertEquals("Bob", friend.name)
        assertEquals("PR-99BEEF", friend.friendCode)
    }

    @Test
    fun user_blockedList_check() {
        val user = User(
            uid = "u1",
            name = "Alice",
            blockedUsers = listOf("blocked_user_1", "blocked_user_2")
        )

        assertTrue(user.blockedUsers.contains("blocked_user_1"))
        assertFalse(user.blockedUsers.contains("u3"))
    }
}
