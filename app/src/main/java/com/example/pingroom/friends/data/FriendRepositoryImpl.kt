package com.example.pingroom.friends.data

import com.example.pingroom.data.model.User
import com.example.pingroom.friends.domain.Friend
import com.example.pingroom.friends.domain.FriendCodeMapping
import com.example.pingroom.friends.domain.FriendRequest
import com.example.pingroom.friends.domain.FriendRequestStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class FriendRepositoryImpl(
    private val firestore: FirebaseFirestore = try {
        FirebaseFirestore.getInstance()
    } catch (_: Exception) {
        FirebaseFirestore.getInstance()
    }
) : FriendRepository {

    private val random = SecureRandom()
    private val codeChars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ" // Omit ambiguous 0, O, 1, I

    override suspend fun generateOrGetFriendCode(user: User): Result<String> {
        if (user.friendCode.isNotBlank()) {
            return Result.success(user.friendCode)
        }

        return try {
            var assignedCode = ""
            var attempts = 0
            while (assignedCode.isBlank() && attempts < 5) {
                attempts++
                val randomSuffix = (1..6)
                    .map { codeChars[random.nextInt(codeChars.length)] }
                    .joinToString("")
                val candidateCode = "PR-$randomSuffix"

                val codeRef = firestore.collection("friend_codes").document(candidateCode)
                val userRef = firestore.collection("users").document(user.uid)

                val success = firestore.runTransaction { transaction ->
                    val snapshot = transaction.get(codeRef)
                    if (snapshot.exists()) {
                        return@runTransaction false
                    }
                    val mapping = FriendCodeMapping(
                        code = candidateCode,
                        uid = user.uid,
                        createdAt = System.currentTimeMillis()
                    )
                    transaction.set(codeRef, mapping)
                    transaction.update(
                        userRef,
                        mapOf(
                            "friendCode" to candidateCode,
                            "qrToken" to "pingroom://invite/$candidateCode"
                        )
                    )
                    true
                }.await()

                if (success) {
                    assignedCode = candidateCode
                }
            }

            if (assignedCode.isNotBlank()) {
                Result.success(assignedCode)
            } else {
                Result.failure(Exception("Could not generate unique friend code after multiple attempts"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun findUserByFriendCode(code: String): Result<User?> {
        val cleanCode = code.trim().uppercase()
        if (cleanCode.isBlank()) return Result.success(null)

        return try {
            val codeDoc = firestore.collection("friend_codes").document(cleanCode).get().await()
            if (!codeDoc.exists()) {
                return Result.success(null)
            }
            val mapping = codeDoc.toObject(FriendCodeMapping::class.java)
            if (mapping == null || mapping.uid.isBlank()) {
                return Result.success(null)
            }
            val userDoc = firestore.collection("users").document(mapping.uid).get().await()
            val user = userDoc.toObject(User::class.java)
            Result.success(user)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendFriendRequest(sender: User, receiverUid: String): Result<Unit> {
        if (sender.uid == receiverUid) {
            return Result.failure(Exception("You cannot send a friend request to yourself."))
        }

        return try {
            val receiverDoc = firestore.collection("users").document(receiverUid).get().await()
            val receiverUser = receiverDoc.toObject(User::class.java)
                ?: return Result.failure(Exception("User not found."))

            if (receiverUser.blockedUsers.contains(sender.uid)) {
                return Result.failure(Exception("Unable to send request."))
            }

            // Check if already friends
            val existingFriendDoc = firestore.collection("users")
                .document(sender.uid)
                .collection("friends")
                .document(receiverUid)
                .get()
                .await()

            if (existingFriendDoc.exists()) {
                return Result.failure(Exception("You are already friends with this user."))
            }

            val requestId = "${sender.uid}_${receiverUid}"
            val request = FriendRequest(
                id = requestId,
                senderId = sender.uid,
                senderName = sender.name,
                senderEmail = sender.email,
                receiverId = receiverUid,
                status = FriendRequestStatus.PENDING,
                timestamp = System.currentTimeMillis()
            )

            firestore.collection("friend_requests").document(requestId).set(request).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getIncomingFriendRequests(userId: String): Flow<List<FriendRequest>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = firestore.collection("friend_requests")
            .whereEqualTo("receiverId", userId)
            .whereEqualTo("status", FriendRequestStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { it.toObject(FriendRequest::class.java) } ?: emptyList()
                trySend(requests)
            }
        awaitClose { listener.remove() }
    }

    override fun getOutgoingFriendRequests(userId: String): Flow<List<FriendRequest>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = firestore.collection("friend_requests")
            .whereEqualTo("senderId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val requests = snapshot?.documents?.mapNotNull { it.toObject(FriendRequest::class.java) } ?: emptyList()
                trySend(requests)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun acceptFriendRequest(request: FriendRequest, currentUser: User): Result<Unit> {
        return try {
            val batch = firestore.batch()

            // 1. Update friend request status to ACCEPTED
            val requestRef = firestore.collection("friend_requests").document(request.id)
            batch.update(requestRef, "status", FriendRequestStatus.ACCEPTED.name)

            // 2. Add sender to current user's friends subcollection
            val userFriendRef = firestore.collection("users")
                .document(currentUser.uid)
                .collection("friends")
                .document(request.senderId)
            val friendForCurrentUser = Friend(
                friendUid = request.senderId,
                name = request.senderName,
                email = request.senderEmail,
                addedAt = System.currentTimeMillis()
            )
            batch.set(userFriendRef, friendForCurrentUser, SetOptions.merge())

            // 3. Add current user to sender's friends subcollection
            val senderFriendRef = firestore.collection("users")
                .document(request.senderId)
                .collection("friends")
                .document(currentUser.uid)
            val friendForSender = Friend(
                friendUid = currentUser.uid,
                name = currentUser.name,
                email = currentUser.email,
                photoUrl = currentUser.photoUrl,
                friendCode = currentUser.friendCode,
                addedAt = System.currentTimeMillis()
            )
            batch.set(senderFriendRef, friendForSender, SetOptions.merge())

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun rejectFriendRequest(requestId: String): Result<Unit> {
        return try {
            firestore.collection("friend_requests").document(requestId)
                .update("status", FriendRequestStatus.REJECTED.name)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun unfriend(currentUserId: String, targetUserId: String): Result<Unit> {
        return try {
            val batch = firestore.batch()

            // 1. Remove from current user's friends subcollection
            val userFriendRef = firestore.collection("users")
                .document(currentUserId)
                .collection("friends")
                .document(targetUserId)
            batch.delete(userFriendRef)

            // 2. Remove from target user's friends subcollection
            val targetFriendRef = firestore.collection("users")
                .document(targetUserId)
                .collection("friends")
                .document(currentUserId)
            batch.delete(targetFriendRef)

            // 3. Remove friend request documents
            val req1 = firestore.collection("friend_requests").document("${currentUserId}_${targetUserId}")
            val req2 = firestore.collection("friend_requests").document("${targetUserId}_${currentUserId}")
            batch.delete(req1)
            batch.delete(req2)

            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getFriends(userId: String): Flow<List<Friend>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = firestore.collection("users")
            .document(userId)
            .collection("friends")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val friends = snapshot?.documents?.mapNotNull { it.toObject(Friend::class.java) } ?: emptyList()
                trySend(friends)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun blockUser(currentUserId: String, targetUserId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(currentUserId)
                .update("blockedUsers", FieldValue.arrayUnion(targetUserId))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun unblockUser(currentUserId: String, targetUserId: String): Result<Unit> {
        return try {
            firestore.collection("users").document(currentUserId)
                .update("blockedUsers", FieldValue.arrayRemove(targetUserId))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun getBlockedUsers(currentUserId: String): Flow<List<String>> = callbackFlow {
        if (currentUserId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = firestore.collection("users").document(currentUserId)
            .addSnapshotListener { snapshot, _ ->
                val user = snapshot?.toObject(User::class.java)
                trySend(user?.blockedUsers ?: emptyList())
            }
        awaitClose { listener.remove() }
    }
}
