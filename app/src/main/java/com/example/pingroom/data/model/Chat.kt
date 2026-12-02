package com.example.pingroom.data.model

data class LastMessagePreview(
    val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val content: String = "",
    val type: String = "TEXT",
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "SENT"
)

data class Chat(
    val id: String = "",
    val isGroup: Boolean = false,
    val participants: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val lastMessage: LastMessagePreview? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val groupName: String? = null,
    val groupPhotoUrl: String? = null,
    val groupDescription: String? = null,
    val adminUids: List<String> = emptyList(),
    val pinnedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val mutedUntil: Map<String, Long> = emptyMap(),
    val archivedBy: List<String> = emptyList(),
    val hiddenBy: List<String> = emptyList(),
    val markedUnreadBy: List<String> = emptyList(),
    val pinnedMessageIds: List<String> = emptyList(),
    val unreadCounts: Map<String, Int> = emptyMap(),
    val typingUsers: List<String> = emptyList(),
    val wallpaper: String? = null,
    val disappearingDuration: Long? = null // Milliseconds until expiration, null or 0 = disabled
)
