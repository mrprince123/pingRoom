package com.example.pingroom.data.model

data class UserPreferences(
    val wallpaper: String = "DEFAULT",
    val disappearingDefault: Long = 0L, // 0 = Off, 86400000 = 24h, 604800000 = 7d, 7776000000 = 90d
    val readReceipts: Boolean = true,
    val lastSeenVisibility: String = "EVERYONE", // "EVERYONE", "FRIENDS", "NOBODY"
    val allowAddedToCalls: Boolean = true,
    val verifiedBadge: Boolean = false
)

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    val about: String = "Hey there! I am using PingRoom.",
    val online: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis(),
    val fcmToken: String = "",
    val friendCode: String = "",
    val qrToken: String = "",
    val preferences: UserPreferences = UserPreferences(),
    val blockedUsers: List<String> = emptyList()
) {
    val initials: String
        get() = name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
}
