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
    fun getActiveStatuses(userId: String): Flow<List<StatusStory>>
    fun getMyStatuses(userId: String): Flow<List<StatusStory>>

    suspend fun postTextStatus(userId: String, userName: String, text: String, bgColorHex: String, privacy: StatusPrivacy, userPhotoUrl: String = ""): Result<StatusStory>
    suspend fun postMediaStatus(userId: String, userName: String, mediaUri: Uri, caption: String, context: Context, privacy: StatusPrivacy, userPhotoUrl: String = ""): Result<StatusStory>
    suspend fun recordView(statusId: String, viewerId: String, viewerName: String)
    suspend fun deleteStatus(statusId: String): Result<Unit>
}

class StatusRepositoryImpl(
    private val firestore: FirebaseFirestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { FirebaseFirestore.getInstance() },
    private val storage: FirebaseStorage = try { FirebaseStorage.getInstance() } catch (_: Exception) { FirebaseStorage.getInstance() }
) : StatusRepository {

    override fun getActiveStatuses(userId: String): Flow<List<StatusStory>> = callbackFlow {
        if (userId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        var publicStatuses = emptyList<StatusStory>()
        var ownStatuses = emptyList<StatusStory>()

        fun emitStatuses() {
            val now = System.currentTimeMillis()
            trySend((publicStatuses + ownStatuses)
                .distinctBy { it.id }
                .filter { it.expiresAt > now }
                .sortedByDescending { it.timestamp })
        }

        // These constrained queries satisfy Firestore's status read rules.
        val publicListener = firestore.collection("statuses")
            .whereEqualTo("privacy", StatusPrivacy.ALL_CONTACTS.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    publicStatuses = emptyList()
                    emitStatuses()
                    return@addSnapshotListener
                }
                publicStatuses = snapshot?.documents?.mapNotNull { it.toObject(StatusStory::class.java) } ?: emptyList()
                emitStatuses()
            }
        val ownListener = firestore.collection("statuses")
            .whereEqualTo("userUid", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    ownStatuses = emptyList()
                    emitStatuses()
                    return@addSnapshotListener
                }
                ownStatuses = snapshot?.documents?.mapNotNull { it.toObject(StatusStory::class.java) } ?: emptyList()
                emitStatuses()
            }

        awaitClose {
            publicListener.remove()
            ownListener.remove()
        }
    }

    override fun getMyStatuses(userId: String): Flow<List<StatusStory>> = callbackFlow {
        val listener = firestore.collection("statuses")
            .whereEqualTo("userUid", userId)
            .addSnapshotListener { snapshot, _ ->
                val now = System.currentTimeMillis()
                val list = snapshot?.documents?.mapNotNull { it.toObject(StatusStory::class.java) }
                    ?.filter { it.expiresAt > now }
                    ?.sortedBy { it.timestamp }
                    ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun postTextStatus(
        userId: String,
        userName: String,
        text: String,
        bgColorHex: String,
        privacy: StatusPrivacy,
        userPhotoUrl: String
    ): Result<StatusStory> {
        return try {
            val statusId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val status = StatusStory(
                id = statusId,
                userUid = userId,
                userName = userName,
                userPhotoUrl = userPhotoUrl,
                caption = text,
                backgroundColorHex = bgColorHex,
                timestamp = now,
                expiresAt = now + (24 * 60 * 60 * 1000L),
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
        privacy: StatusPrivacy,
        userPhotoUrl: String
    ): Result<StatusStory> {
        return try {
            val statusId = UUID.randomUUID().toString()
            var photoBytes = MediaCompressor.compressImage(context, mediaUri, maxDimension = 800, quality = 70)
            if (photoBytes.isEmpty()) {
                val stream = context.contentResolver.openInputStream(mediaUri)
                val rawBytes = stream?.readBytes() ?: ByteArray(0)
                stream?.close()
                if (rawBytes.isNotEmpty()) {
                    photoBytes = rawBytes
                }
            }

            if (photoBytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Could not read the selected image."))
            }

            val downloadUrl = try {
                val storageRef = storage.reference.child("statuses/$statusId.jpg")
                storageRef.putBytes(photoBytes).await()
                storageRef.downloadUrl.await().toString()
            } catch (_: Exception) {
                // Free Spark fallback: embed compressed Base64 data URI (compact size to strictly fit Firestore doc limits)
                val base64 = android.util.Base64.encodeToString(photoBytes, android.util.Base64.NO_WRAP)
                "data:image/jpeg;base64,$base64"
            }

            val now = System.currentTimeMillis()
            val status = StatusStory(
                id = statusId,
                userUid = userId,
                userName = userName,
                userPhotoUrl = userPhotoUrl,
                mediaUrl = downloadUrl,
                caption = caption,
                timestamp = now,
                expiresAt = now + (24 * 60 * 60 * 1000L),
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
