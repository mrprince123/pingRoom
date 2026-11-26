package com.example.pingroom.friends.data

import com.example.pingroom.data.model.User
import com.example.pingroom.friends.domain.Friend
import com.example.pingroom.friends.domain.FriendRequest
import kotlinx.coroutines.flow.Flow

interface FriendRepository {
    suspend fun generateOrGetFriendCode(user: User): Result<String>
    suspend fun findUserByFriendCode(code: String): Result<User?>
    suspend fun sendFriendRequest(sender: User, receiverUid: String): Result<Unit>
    fun getIncomingFriendRequests(userId: String): Flow<List<FriendRequest>>
    fun getOutgoingFriendRequests(userId: String): Flow<List<FriendRequest>>
    suspend fun acceptFriendRequest(request: FriendRequest, currentUser: User): Result<Unit>
    suspend fun rejectFriendRequest(requestId: String): Result<Unit>
    suspend fun unfriend(currentUserId: String, targetUserId: String): Result<Unit>
    fun getFriends(userId: String): Flow<List<Friend>>
    suspend fun blockUser(currentUserId: String, targetUserId: String): Result<Unit>
    suspend fun unblockUser(currentUserId: String, targetUserId: String): Result<Unit>
    fun getBlockedUsers(currentUserId: String): Flow<List<String>>
}
