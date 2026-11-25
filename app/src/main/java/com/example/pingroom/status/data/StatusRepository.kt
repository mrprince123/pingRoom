package com.example.pingroom.status.data

import android.content.Context
import android.net.Uri
import com.example.pingroom.data.model.StatusPrivacy
import com.example.pingroom.data.model.StatusStory
import com.example.pingroom.data.model.StatusViewer
import com.example.pingroom.util.MediaCompressor
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

interface StatusRepository {
    fun getActiveStatuses(): Flow<List<StatusStory>>
    fun getMyStatuses(userId: String): Flow<List<StatusStory>>

    suspend fun postTextStatus(userId: String, userName: String, text: String, bgColorHex: String, privacy: StatusPrivacy): Result<StatusStory>
    suspend fun postMediaStatus(userId: String, userName: String, mediaUri: Uri, caption: String, context: Context, privacy: StatusPrivacy): Result<StatusStory>
    suspend fun recordView(statusId: String, viewerId: String, viewerName: String)
    suspend fun deleteStatus(statusId: String): Result<Unit>
}

class StatusRepositoryImpl(
    private val firestore: FirebaseFirestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { FirebaseFirestore.getInstance() },
    private val storage: FirebaseStorage = try { FirebaseStorage.getInstance() } catch (_: Exception) { FirebaseStorage.getInstance() }
) : StatusRepository {

    override fun getActiveStatuses(): Flow<List<StatusStory>> = callbackFlow {
        val now = System.currentTimeMillis()
        val listener = firestore.collection("statuses")
            .whereGreaterThan("expiresAt", now)
            .orderBy("expiresAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, _ ->
                val list = snapshot?.documents?.mapNotNull { it.toObject(StatusStory::class.java) } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    override fun getMyStatuses(userId: String): Flow<List<StatusStory>> = callbackFlow {
        val now = System.currentTimeMillis()
        val listener = firestore.collection("statuses")
            .whereEqualTo("userUid", userId)
            .whereGreaterThan("expiresAt", now)
            .orderBy("expiresAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, _ ->
                val list = snapshot?.documents?.mapNotNull { it.toObject(StatusStory::class.java) } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun postTextStatus(
        userId: String,
        userName: String,
        text: String,
        bgColorHex: String,
        privacy: StatusPrivacy
    ): Result<StatusStory> {
        return try {
            val statusId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val status = StatusStory(
                id = statusId,
                userUid = userId,
                userName = userName,
                caption = text,
                backgroundColorHex = bgColorHex,
                timestamp = now,
                expiresAt = now + (24 * 60 * 60 * 1000),
                privacy = privacy
            )
            firestore.collection("statuses").document(statusId).set(status).await()
            Result.success(status)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun postMediaStatus(
        userId: String,
        userName: String,
        mediaUri: Uri,
        caption: String,
        context: Context,
        privacy: StatusPrivacy
    ): Result<StatusStory> {
        return try {
            val statusId = UUID.randomUUID().toString()
            val photoBytes = MediaCompressor.compressImage(context, mediaUri)
            val storageRef = storage.reference.child("statuses/$statusId.jpg")
            storageRef.putBytes(photoBytes).await()
            val downloadUrl = storageRef.downloadUrl.await().toString()

            val now = System.currentTimeMillis()
            val status = StatusStory(
                id = statusId,
                userUid = userId,
                userName = userName,
                mediaUrl = downloadUrl,
                caption = caption,
                timestamp = now,
                expiresAt = now + (24 * 60 * 60 * 1000),
                privacy = privacy
            )
            firestore.collection("statuses").document(statusId).set(status).await()
            Result.success(status)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordView(statusId: String, viewerId: String, viewerName: String) {
        try {
            val viewer = StatusViewer(uid = viewerId, name = viewerName, timestamp = System.currentTimeMillis())
            firestore.collection("statuses").document(statusId)
                .update("viewers", FieldValue.arrayUnion(viewer))
                .await()
        } catch (_: Exception) {}
    }

    override suspend fun deleteStatus(statusId: String): Result<Unit> {
        return try {
            firestore.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
