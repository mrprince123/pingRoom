package com.example.pingroom.friends.domain

enum class FriendRequestStatus {
    PENDING, ACCEPTED, REJECTED
}

data class FriendRequest(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderEmail: String = "",
    val receiverId: String = "",
    val status: FriendRequestStatus = FriendRequestStatus.PENDING,
    val timestamp: Long = System.currentTimeMillis()
)

data class Friend(
    val friendUid: String = "",
    val name: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val friendCode: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

data class FriendCodeMapping(
    val code: String = "",
    val uid: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
