package com.example.pingroom.chat.data

import android.content.Context
import android.net.Uri
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.LastMessagePreview
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageStatus
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.data.model.User
import com.example.pingroom.util.MediaCompressor
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.UUID

class ChatRepositoryImpl(
    private val firestore: FirebaseFirestore = try { FirebaseFirestore.getInstance() } catch (_: Exception) { FirebaseFirestore.getInstance() },
    private val storage: FirebaseStorage = try { FirebaseStorage.getInstance() } catch (_: Exception) { FirebaseStorage.getInstance() }
) : ChatRepository {

    override fun getChats(userId: String): Flow<List<Chat>> = callbackFlow {
        val listener = firestore.collection("chats")
            .whereArrayContains("participants", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val chats = snapshot?.documents?.mapNotNull { it.toObject(Chat::class.java) }
                    ?.sortedByDescending { it.updatedAt }
                    ?: emptyList()
                trySend(chats)
            }
        awaitClose { listener.remove() }
    }

    override fun getMessages(chatId: String): Flow<List<Message>> = callbackFlow {
        val listener = firestore.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val now = System.currentTimeMillis()
                // Strict Spark Filter: Filter out expired messages in client query flow
                val messages = snapshot?.documents?.mapNotNull { it.toObject(Message::class.java) }
                    ?.filter { msg -> msg.expiresAt == null || msg.expiresAt == 0L || msg.expiresAt > now }
                    ?: emptyList()
                trySend(messages)
            }
        awaitClose { listener.remove() }
    }

    override fun getUser(userId: String): Flow<User?> = callbackFlow {
        val listener = firestore.collection("users").document(userId)
            .addSnapshotListener { snapshot, _ ->
                val user = snapshot?.toObject(User::class.java)
                trySend(user)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getOrCreateDirectChat(currentUserId: String, targetUserId: String): Result<Chat> {
        return try {
            val (u1, u2) = if (currentUserId < targetUserId) currentUserId to targetUserId else targetUserId to currentUserId
            val canonicalChatId = "direct_${u1}_${u2}"

            val doc = firestore.collection("chats").document(canonicalChatId).get().await()
            val existing = if (doc.exists()) doc.toObject(Chat::class.java) else null
            if (existing != null && existing.participantNames.isNotEmpty()) {
                return Result.success(existing)
            }

            // Fetch user profiles for participant names & photos
            val user1Doc = firestore.collection("users").document(currentUserId).get().await()
            val user2Doc = firestore.collection("users").document(targetUserId).get().await()
            val name1 = user1Doc.getString("name") ?: "User"
            val name2 = user2Doc.getString("name") ?: "User"
            val photo1 = user1Doc.getString("photoUrl") ?: ""
            val photo2 = user2Doc.getString("photoUrl") ?: ""

            val newChat = Chat(
                id = canonicalChatId,
                isGroup = false,
                participants = listOf(currentUserId, targetUserId),
                participantNames = mapOf(currentUserId to name1, targetUserId to name2),
                participantPhotos = mapOf(currentUserId to photo1, targetUserId to photo2),
                updatedAt = System.currentTimeMillis()
            )

            firestore.collection("chats").document(canonicalChatId).set(newChat, SetOptions.merge()).await()
            Result.success(newChat)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun createGroupChat(
        name: String,
        description: String,
        photoUri: Uri?,
        adminId: String,
        memberIds: List<String>,
        context: Context
    ): Result<Chat> {
        return try {
            val groupId = "group_${UUID.randomUUID().toString().take(12)}"
            var photoUrl = ""

            if (photoUri != null) {
                val compressedBytes = MediaCompressor.compressImage(context, photoUri, maxDimension = 512, quality = 85)
                val photoRef = storage.reference.child("group_avatars/$groupId.jpg")
                photoRef.putBytes(compressedBytes).await()
                photoUrl = photoRef.downloadUrl.await().toString()
            }

            val allMembers = (memberIds + adminId).distinct()
            val newGroup = Chat(
                id = groupId,
                isGroup = true,
                groupName = name,
                groupDescription = description,
                groupPhotoUrl = photoUrl,
                adminUids = listOf(adminId),
                participants = allMembers,
                updatedAt = System.currentTimeMillis()
            )

            firestore.collection("chats").document(groupId).set(newGroup).await()
            Result.success(newGroup)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendTextMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        text: String,
        replyToId: String?,
        replyToSnippet: String?,
        forwarded: Boolean
    ): Result<Message> {
        return try {
            val chatRef = firestore.collection("chats").document(chatId)
            val chatDoc = chatRef.get().await()
            val disappearingDuration = chatDoc.getLong("disappearingDuration")

            val now = System.currentTimeMillis()
            val expiresAt = if (disappearingDuration != null && disappearingDuration > 0) {
                now + disappearingDuration
            } else {
                null
            }

            val messageId = UUID.randomUUID().toString()
            val message = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = MessageType.TEXT,
                content = text,
                timestamp = now,
                expiresAt = expiresAt,
                status = MessageStatus.SENT,
                replyToMessageId = replyToId,
                replyToSnippet = replyToSnippet,
                forwarded = forwarded
            )

            chatRef.collection("messages").document(messageId).set(message).await()
            updateLastMessagePreview(chatRef, chatId, message, text)
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun updateLastMessagePreview(
        chatRef: com.google.firebase.firestore.DocumentReference,
        chatId: String,
        message: Message,
        previewText: String
    ) {
        chatRef.set(
            mapOf(
                "id" to chatId,
                "lastMessage" to LastMessagePreview(
                    id = message.id,
                    senderId = message.senderId,
                    senderName = message.senderName,
                    content = previewText,
                    type = message.type.name,
                    timestamp = message.timestamp,
                    status = "SENT"
                ),
                "updatedAt" to message.timestamp
            ),
            SetOptions.merge()
        ).await()
    }

    override suspend fun sendMediaMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        mediaUri: Uri,
        type: MessageType,
        context: Context,
        replyToId: String?,
        replyToSnippet: String?,
        viewOnce: Boolean
    ): Result<Message> {
        return try {
            // Validate media size strictly under 5MB
            val rawFileSize = MediaCompressor.getFileSize(context, mediaUri)
            if (type != MessageType.IMAGE && rawFileSize > MediaCompressor.MAX_MEDIA_SIZE_BYTES) {
                return Result.failure(Exception("File size exceeds 5MB limit. Please select media under 5MB."))
            }

            val fileId = UUID.randomUUID().toString()
            val storagePath = "chats/$chatId/${type.name.lowercase()}/$fileId"
            val fileRef = storage.reference.child(storagePath)

            val downloadUrl: String = if (type == MessageType.IMAGE) {
                val compressedBytes = MediaCompressor.compressImage(context, mediaUri, maxDimension = 960, quality = 75)
                if (compressedBytes.size > MediaCompressor.MAX_MEDIA_SIZE_BYTES) {
                    return Result.failure(Exception("Compressed image exceeds 5MB limit. Please choose a smaller image."))
                }
                try {
                    fileRef.putBytes(compressedBytes).await()
                    fileRef.downloadUrl.await().toString()
                } catch (_: Exception) {
                    val base64 = android.util.Base64.encodeToString(compressedBytes, android.util.Base64.NO_WRAP)
                    "data:image/jpeg;base64,$base64"
                }
            } else {
                try {
                    fileRef.putFile(mediaUri).await()
                    fileRef.downloadUrl.await().toString()
                } catch (_: Exception) {
                    val stream = context.contentResolver.openInputStream(mediaUri)
                    val rawBytes = stream?.readBytes() ?: ByteArray(0)
                    stream?.close()
                    val base64 = android.util.Base64.encodeToString(rawBytes, android.util.Base64.NO_WRAP)
                    "data:application/octet-stream;base64,$base64"
                }
            }

            val chatRef = firestore.collection("chats").document(chatId)
            val chatDoc = chatRef.get().await()
            val disappearingDuration = chatDoc.getLong("disappearingDuration")

            val now = System.currentTimeMillis()
            val expiresAt = if (disappearingDuration != null && disappearingDuration > 0) {
                now + disappearingDuration
            } else {
                null
            }

            val messageId = UUID.randomUUID().toString()
            val message = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = type,
                content = downloadUrl,
                mediaSize = rawFileSize,
                timestamp = now,
                expiresAt = expiresAt,
                status = MessageStatus.SENT,
                replyToMessageId = replyToId,
                replyToSnippet = replyToSnippet,
                viewOnce = viewOnce
            )

            chatRef.collection("messages").document(messageId).set(message).await()

            val previewText = when (type) {
                MessageType.IMAGE -> if (viewOnce) "📷 View once photo" else "📷 Photo"
                MessageType.VIDEO -> "📹 Video"
                MessageType.AUDIO -> "🎤 Voice Note"
                MessageType.DOCUMENT -> "📄 Document"
                else -> "Attachment"
            }

            updateLastMessagePreview(chatRef, chatId, message, previewText)
            Result.success(message)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendVoiceMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        audioFile: File,
        durationSec: Int,
        replyToId: String?,
        replyToSnippet: String?
    ): Result<Message> {
        return try {
            val bytes = audioFile.readBytes()
            if (bytes.size > MediaCompressor.MAX_MEDIA_SIZE_BYTES) {
                return Result.failure(Exception("Voice message exceeds 5MB limit"))
            }
            val fileId = UUID.randomUUID().toString()
            val fileRef = storage.reference.child("chats/$chatId/audio/$fileId.m4a")
            val contentUrl = try {
                fileRef.putBytes(bytes).await()
                fileRef.downloadUrl.await().toString()
            } catch (_: Exception) {
                val base64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                "data:audio/mp4;base64,$base64"
            }

            val chatRef = firestore.collection("chats").document(chatId)
            val now = System.currentTimeMillis()
            val expiring = chatRef.get().await().getLong("disappearingDuration")
            val messageId = UUID.randomUUID().toString()
            val msg = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = MessageType.AUDIO,
                content = contentUrl,
                mediaSize = bytes.size.toLong(),
                mediaDurationSec = durationSec,
                timestamp = now,
                expiresAt = if (expiring != null && expiring > 0) now + expiring else null,
                replyToMessageId = replyToId,
                replyToSnippet = replyToSnippet
            )
            chatRef.collection("messages").document(messageId).set(msg).await()
            updateLastMessagePreview(chatRef, chatId, msg, "🎤 Voice message (${durationSec}s)")
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPollMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        question: String,
        options: List<String>,
        multiSelect: Boolean
    ): Result<Message> {
        return try {
            val chatRef = firestore.collection("chats").document(chatId)
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val msg = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = MessageType.POLL,
                content = question,
                timestamp = now,
                pollQuestion = question,
                pollOptions = options,
                pollMultiSelect = multiSelect,
                pollVotes = emptyMap()
            )
            chatRef.collection("messages").document(messageId).set(msg).await()
            updateLastMessagePreview(chatRef, chatId, msg, "📊 Poll: $question")
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun votePoll(
        chatId: String,
        messageId: String,
        optionIndex: Int,
        userId: String,
        multiSelect: Boolean
    ): Result<Unit> {
        return try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            firestore.runTransaction { tx ->
                val snap = tx.get(msgRef)
                val msg = snap.toObject(Message::class.java) ?: return@runTransaction
                val updated = msg.pollVotes.mapValues { it.value.toMutableList() }.toMutableMap()
                val key = optionIndex.toString()
                val currentList = updated.getOrPut(key) { mutableListOf() }
                if (currentList.contains(userId)) {
                    currentList.remove(userId)
                } else {
                    if (!multiSelect) {
                        updated.values.forEach { it.remove(userId) }
                    }
                    currentList.add(userId)
                }
                tx.update(msgRef, "pollVotes", updated)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendLocationMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        lat: Double,
        lng: Double,
        label: String
    ): Result<Message> {
        return try {
            val chatRef = firestore.collection("chats").document(chatId)
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val msg = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = MessageType.LOCATION,
                content = label.ifBlank { String.format("%.5f, %.5f", lat, lng) },
                timestamp = now,
                locationLat = lat,
                locationLng = lng,
                locationLabel = label
            )
            chatRef.collection("messages").document(messageId).set(msg).await()
            updateLastMessagePreview(chatRef, chatId, msg, "📍 Location")
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendCallLogMessage(
        chatId: String,
        senderId: String,
        senderName: String,
        callType: CallType,
        durationSec: Long,
        callResult: String
    ): Result<Message> {
        return try {
            val chatRef = firestore.collection("chats").document(chatId)
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val label = buildString {
                append(if (callType == CallType.VIDEO) "Video call" else "Voice call")
                append(" · ")
                append(callResult)
                if (durationSec > 0) append(" (${durationSec / 60}:${String.format("%02d", durationSec % 60)})")
            }
            val msg = Message(
                id = messageId,
                chatId = chatId,
                senderId = senderId,
                senderName = senderName,
                type = MessageType.CALL_LOG,
                content = label,
                timestamp = now,
                callType = callType.name,
                callDurationSec = durationSec,
                callResult = callResult
            )
            chatRef.collection("messages").document(messageId).set(msg).await()
            updateLastMessagePreview(chatRef, chatId, msg, "📞 $label")
            Result.success(msg)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markViewOnceOpened(chatId: String, messageId: String, userId: String) {
        try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            msgRef.update("viewedBy", FieldValue.arrayUnion(userId)).await()
        } catch (_: Exception) {}
    }

    override suspend fun editMessage(chatId: String, messageId: String, senderId: String, newText: String): Result<Unit> {
        return try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            val msg = msgRef.get().await().toObject(Message::class.java)
                ?: return Result.failure(Exception("Message not found"))
            if (msg.senderId != senderId) {
                return Result.failure(Exception("You can only edit your own messages"))
            }
            if (System.currentTimeMillis() - msg.timestamp > 15 * 60_000L) {
                return Result.failure(Exception("You can only edit a message for 15 minutes"))
            }
            msgRef.update(
                mapOf(
                    "content" to newText,
                    "editedAt" to System.currentTimeMillis()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun togglePinMessage(chatId: String, messageId: String): Result<Unit> {
        return try {
            val chatRef = firestore.collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document(messageId)
            val chat = chatRef.get().await().toObject(Chat::class.java)
                ?: return Result.failure(Exception("Chat not found"))
            val currentPins = chat.pinnedMessageIds.toMutableList()
            val willPin = !currentPins.contains(messageId)
            if (willPin && currentPins.size >= 3) {
                return Result.failure(Exception("You can pin up to 3 messages"))
            }
            if (willPin) {
                currentPins.add(messageId)
            } else {
                currentPins.remove(messageId)
            }
            chatRef.update("pinnedMessageIds", currentPins).await()
            msgRef.update("pinned", willPin).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleStarMessage(chatId: String, messageId: String, userId: String) {
        try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            val msg = msgRef.get().await().toObject(Message::class.java) ?: return
            if (msg.starredBy.contains(userId)) {
                msgRef.update("starredBy", FieldValue.arrayRemove(userId)).await()
            } else {
                msgRef.update("starredBy", FieldValue.arrayUnion(userId)).await()
            }
        } catch (_: Exception) {}
    }

    override suspend fun forwardMessage(targetChatId: String, senderId: String, senderName: String, source: Message): Result<Message> {
        return try {
            val chatRef = firestore.collection("chats").document(targetChatId)
            val now = System.currentTimeMillis()
            val messageId = UUID.randomUUID().toString()
            val fwd = source.copy(
                id = messageId,
                chatId = targetChatId,
                senderId = senderId,
                senderName = senderName,
                timestamp = now,
                status = MessageStatus.SENT,
                forwarded = true,
                replyToMessageId = null,
                replyToSnippet = null,
                reactions = emptyMap(),
                editedAt = null,
                pinned = false,
                starredBy = emptyList()
            )
            chatRef.collection("messages").document(messageId).set(fwd).await()
            val preview = when (source.type) {
                MessageType.IMAGE -> "📷 Photo"
                MessageType.AUDIO -> "🎤 Voice Note"
                MessageType.LOCATION -> "📍 Location"
                MessageType.POLL -> "📊 Poll"
                else -> source.content
            }
            updateLastMessagePreview(chatRef, targetChatId, fwd, preview)
            Result.success(fwd)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markChatAsRead(chatId: String, currentUserId: String) {
        try {
            val chatRef = firestore.collection("chats").document(chatId)
            chatRef.update("unreadCounts.$currentUserId", 0).await()

            val unreadQuery = chatRef.collection("messages")
                .whereEqualTo("status", MessageStatus.SENT.name)
                .limit(50)
                .get()
                .await()

            val batch = firestore.batch()
            var count = 0
            for (doc in unreadQuery.documents) {
                val senderId = doc.getString("senderId")
                if (senderId != currentUserId) {
                    batch.update(doc.reference, "status", MessageStatus.READ.name)
                    count++
                }
            }
            if (count > 0) {
                batch.commit().await()
            }
        } catch (_: Exception) {}
    }

    override suspend fun addReaction(chatId: String, messageId: String, userId: String, emoji: String) {
        try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            msgRef.update("reactions.$userId", emoji).await()
        } catch (_: Exception) {}
    }

    override suspend fun deleteForMe(chatId: String, messageId: String, userId: String) {
        try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            msgRef.update("deletedForUids", FieldValue.arrayUnion(userId)).await()
        } catch (_: Exception) {}
    }

    override suspend fun deleteForEveryone(chatId: String, messageId: String, senderId: String): Result<Unit> {
        return try {
            val msgRef = firestore.collection("chats").document(chatId).collection("messages").document(messageId)
            val snapshot = msgRef.get().await()
            val msg = snapshot.toObject(Message::class.java) ?: throw Exception("Message not found")

            val oneHourAgo = System.currentTimeMillis() - 3600_000
            if (msg.timestamp < oneHourAgo) {
                return Result.failure(Exception("Cannot delete message older than 1 hour for everyone"))
            }

            msgRef.update(
                mapOf(
                    "deletedForEveryone" to true,
                    "content" to "This message was deleted",
                    "type" to MessageType.TEXT.name
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setTyping(chatId: String, userId: String, isTyping: Boolean) {
        // Typing indicator is handled via Firebase Realtime Database (PresenceManager)
        // to strictly avoid exhausting Firestore 20,000 writes/day on the Spark plan.
    }

    override suspend fun setChatWallpaper(chatId: String, wallpaper: String): Result<Unit> {
        return try {
            firestore.collection("chats").document(chatId).update("wallpaper", wallpaper).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setDisappearingDuration(chatId: String, durationMillis: Long?): Result<Unit> {
        return try {
            firestore.collection("chats").document(chatId).update("disappearingDuration", durationMillis).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Best-effort client-side garbage collection for expired messages.
     * Operates without Cloud Functions or Cloud Scheduler.
     */
    override suspend fun cleanupExpiredMessages(chatId: String): Result<Int> {
        return try {
            val now = System.currentTimeMillis()
            val expiredQuery = firestore.collection("chats")
                .document(chatId)
                .collection("messages")
                .whereGreaterThan("expiresAt", 0)
                .whereLessThanOrEqualTo("expiresAt", now)
                .limit(20)
                .get()
                .await()

            if (expiredQuery.isEmpty) {
                return Result.success(0)
            }

            val batch = firestore.batch()
            for (doc in expiredQuery.documents) {
                batch.delete(doc.reference)
            }
            batch.commit().await()
            Result.success(expiredQuery.size())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun togglePinChat(chatId: String, userId: String) {
        toggleFieldArray(chatId, "pinnedBy", userId)
    }

    override suspend fun toggleMuteChat(chatId: String, userId: String) {
        toggleFieldArray(chatId, "mutedBy", userId)
    }

    override suspend fun muteChatFor(chatId: String, userId: String, durationMs: Long?) {
        try {
            val chatRef = firestore.collection("chats").document(chatId)
            if (durationMs == null) {
                chatRef.update(
                    mapOf(
                        "mutedBy" to FieldValue.arrayRemove(userId),
                        "mutedUntil.$userId" to FieldValue.delete()
                    )
                ).await()
            } else {
                val until = if (durationMs < 0L) Long.MAX_VALUE else System.currentTimeMillis() + durationMs
                chatRef.update(
                    mapOf(
                        "mutedBy" to FieldValue.arrayUnion(userId),
                        "mutedUntil.$userId" to until
                    )
                ).await()
            }
        } catch (_: Exception) {}
    }

    override suspend fun toggleArchiveChat(chatId: String, userId: String) {
        toggleFieldArray(chatId, "archivedBy", userId)
    }

    override suspend fun toggleHideChat(chatId: String, userId: String) {
        toggleFieldArray(chatId, "hiddenBy", userId)
    }

    override suspend fun toggleMarkUnread(chatId: String, userId: String) {
        toggleFieldArray(chatId, "markedUnreadBy", userId)
    }

    override suspend fun clearChatForMe(chatId: String, userId: String): Result<Int> {
        return try {
            val msgs = firestore.collection("chats").document(chatId).collection("messages").get().await()
            var count = 0
            msgs.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.update(doc.reference, "deletedForUids", FieldValue.arrayUnion(userId))
                    count++
                }
                batch.commit().await()
            }
            Result.success(count)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun toggleFieldArray(chatId: String, field: String, userId: String) {
        try {
            val doc = firestore.collection("chats").document(chatId).get().await()
            val list = (doc.get(field) as? List<*>)?.filterIsInstance<String>() ?: emptyList()
            val chatRef = firestore.collection("chats").document(chatId)
            if (list.contains(userId)) {
                chatRef.update(field, FieldValue.arrayRemove(userId)).await()
            } else {
                chatRef.update(field, FieldValue.arrayUnion(userId)).await()
            }
        } catch (_: Exception) {}
    }

    override suspend fun updateGroupInfo(chatId: String, name: String, description: String): Result<Unit> {
        return try {
            firestore.collection("chats").document(chatId).update(
                mapOf(
                    "groupName" to name,
                    "groupDescription" to description
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun addGroupMembers(chatId: String, newMemberIds: List<String>): Result<Unit> {
        return try {
            firestore.collection("chats").document(chatId).update(
                "participants", FieldValue.arrayUnion(*newMemberIds.toTypedArray())
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeGroupMember(chatId: String, memberId: String): Result<Unit> {
        return try {
            firestore.collection("chats").document(chatId).update(
                "participants", FieldValue.arrayRemove(memberId)
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun leaveGroup(chatId: String, memberId: String): Result<Unit> {
        return removeGroupMember(chatId, memberId)
    }
}
