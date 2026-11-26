package com.example.pingroom.data.model

enum class CallType {
    AUDIO, VIDEO
}

enum class CallSessionStatus {
    CALLING, RINGING, CONNECTED, RECONNECTING, ENDED, DECLINED
}

data class CallSignaling(
    val callId: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String = "",
    val receiverUid: String = "",
    val receiverName: String = "",
    val receiverPhotoUrl: String = "",
    val participants: List<String> = emptyList(),
    val type: CallType = CallType.VIDEO,
    val status: CallSessionStatus = CallSessionStatus.CALLING,
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val endedAt: Long? = null,
    val durationSeconds: Long = 0L
)

enum class StatusPrivacy {
    ALL_CONTACTS, SELECTED
}

data class StatusViewer(
    val uid: String = "",
    val name: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class StatusStory(
    val id: String = "",
    val userUid: String = "",
    val userName: String = "",
    val userPhotoUrl: String = "",
    val mediaUrl: String? = null,
    val caption: String = "",
    val backgroundColorHex: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + (12 * 60 * 60 * 1000L),
    val viewers: List<StatusViewer> = emptyList(),
    val privacy: StatusPrivacy = StatusPrivacy.ALL_CONTACTS
)
