package com.example.pingroom.data.model

enum class CallType {
    AUDIO, VIDEO
}

enum class CallSessionStatus {
    CALLING, RINGING, CONNECTED, RECONNECTING, ENDED, DECLINED, MISSED
}

enum class CallQualityPreset(
    val label: String,
    val description: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val maxVideoBitrateKbps: Int,
    val maxAudioBitrateKbps: Int
) {
    SAVER(
        label = "Battery & Data Saver",
        description = "480p · 15 fps · 48 kbps audio",
        width = 640,
        height = 480,
        fps = 15,
        maxVideoBitrateKbps = 600,
        maxAudioBitrateKbps = 48
    ),
    AUTO(
        label = "Auto (Adaptive)",
        description = "Adapts automatically (starts 720p · 30 fps)",
        width = 1280,
        height = 720,
        fps = 30,
        maxVideoBitrateKbps = 2500,
        maxAudioBitrateKbps = 64
    ),
    HD(
        label = "HD Quality",
        description = "720p · 30 fps · crisp & balanced",
        width = 1280,
        height = 720,
        fps = 30,
        maxVideoBitrateKbps = 4000,
        maxAudioBitrateKbps = 96
    ),
    BEST_1080P(
        label = "Best Quality (1080p 60)",
        description = "1080p up to 60 fps · H.264 · up to 9 Mbps",
        width = 1920,
        height = 1080,
        fps = 60,
        maxVideoBitrateKbps = 9000,
        maxAudioBitrateKbps = 128
    ),
    ULTRA_4K(
        label = "Best + 4K (1-to-1)",
        description = "1080p 60 fps, climbs to 4K 30 fps (20 Mbps ceiling)",
        width = 3840,
        height = 2160,
        fps = 30,
        maxVideoBitrateKbps = 20000,
        maxAudioBitrateKbps = 128
    )
}

enum class AudioRouteType(val label: String) {
    EARPIECE("Earpiece"),
    SPEAKER("Speaker"),
    WIRED_HEADSET("Wired Headset"),
    BLUETOOTH("Bluetooth")
}

enum class RingtoneMode(val label: String) {
    APP("PingRoom ringtone"),
    PHONE("Phone ringtone"),
    VIBRATE("Vibrate only"),
    SILENT("Silent")
}

enum class GestureSensitivity(val label: String, val minConfidence: Float) {
    LOW("Low (clearer gesture)", 0.72f),
    MEDIUM("Medium (balanced)", 0.58f),
    HIGH("High (reacts faster)", 0.45f)
}

data class CallQualityMetrics(
    val avgBitrateKbps: Int = 0,
    val videoBitrateKbps: Int = 0,
    val audioBitrateKbps: Int = 0,
    val rttMs: Int = 0,
    val packetLossPct: Float = 0f,
    val resolution: String = "",
    val fps: Int = 0,
    val codec: String = "",
    val isWeakConnection: Boolean = false
)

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
    val durationSeconds: Long = 0L,
    val endReason: String = "",
    val avgBitrateKbps: Int = 0,
    val rttMs: Int = 0,
    val packetLossPct: Float = 0f,
    val resolution: String = "",
    val fps: Int = 0,
    val codec: String = "",
    val switchRequestedBy: String? = null,
    val switchTargetType: String? = null,
    val recordingRequestedBy: String? = null,
    val recordingActiveBy: String? = null,
    val invitedParticipantUids: List<String> = emptyList(),
    val lastReaction: String? = null,
    val lastReactionAt: Long = 0L,
    val lastReactionBy: String? = null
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
