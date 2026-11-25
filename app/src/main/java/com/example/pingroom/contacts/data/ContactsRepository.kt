package com.example.pingroom.contacts.data

import com.example.pingroom.data.model.User
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

interface ContactsRepository {
    fun getAllRegisteredUsers(): Flow<List<User>>
    suspend fun blockUser(currentUserId: String, targetUserId: String): Result<Unit>
    suspend fun unblockUser(currentUserId: String, targetUserId: String): Result<Unit>
}

class ContactsRepositoryImpl(
    private val firestore: FirebaseFirestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { FirebaseFirestore.getInstance() }
) : ContactsRepository {

    override fun getAllRegisteredUsers(): Flow<List<User>> = callbackFlow {
        val listener = firestore.collection("users")
            .limit(100)
            .addSnapshotListener { snapshot, _ ->
                val users = snapshot?.documents?.mapNotNull { it.toObject(User::class.java) } ?: emptyList()
                trySend(users)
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
}
