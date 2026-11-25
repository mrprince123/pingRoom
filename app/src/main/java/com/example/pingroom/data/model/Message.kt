package com.example.pingroom.data.model

enum class MessageType {
    TEXT, IMAGE, VIDEO, AUDIO, DOCUMENT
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
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null, // Epoch ms when message expires; filtered out in queries
    val status: MessageStatus = MessageStatus.SENT,
    val readBy: Map<String, Long> = emptyMap(),
    val replyToMessageId: String? = null,
    val replyToSnippet: String? = null,
    val forwarded: Boolean = false,
    val deletedForUids: List<String> = emptyList(),
    val deletedForEveryone: Boolean = false,
    val reactions: Map<String, String> = emptyMap() // uid -> emoji
) {
    val isExpired: Boolean
        get() = expiresAt != null && expiresAt > 0 && System.currentTimeMillis() > expiresAt
}
