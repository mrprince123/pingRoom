package com.example.pingroom.data.model

enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, DOCUMENT, POLL, LOCATION, CALL_LOG, STICKER
}

enum class MessageStatus {
    SENT, DELIVERED, READ
}

data class Message(
    val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val type: MessageType = MessageType.TEXT,
    val content: String = "",
    val mediaThumbnailUrl: String? = null,
    val mediaSize: Long = 0L,
    val mediaDurationSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null, // Epoch ms when message expires; filtered out in queries
    val status: MessageStatus = MessageStatus.SENT,
    val readBy: Map<String, Long> = emptyMap(),
    val replyToMessageId: String? = null,
    val replyToSnippet: String? = null,
    val forwarded: Boolean = false,
    val deletedForUids: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    val reactions: Map<String, String> = emptyMap(), // uid -> emoji
    val editedAt: Long? = null,
    val starredBy: List<String> = emptyList(),
    val pinned: Boolean = false,
    val viewOnce: Boolean = false,
    val viewedBy: List<String> = emptyList(),
    // Poll fields
    val pollQuestion: String? = null,
    val pollOptions: List<String> = emptyList(),
    val pollMultiSelect: Boolean = false,
    val pollVotes: Map<String, List<String>> = emptyMap(), // optionIndexString -> list of uids
    // Location fields
    val locationLat: Double? = null,
    val locationLng: Double? = null,
    val locationLabel: String? = null,
    // Call event fields
    val callType: String? = null,
    val callDurationSec: Long = 0L,
    val callResult: String? = null
) {
    val isExpired: Boolean
        get() = expiresAt != null && expiresAt > 0 && System.currentTimeMillis() > expiresAt
}
