package com.example.pingroom.model

data class User(
    val id: String,
    val name: String,
    val handle: String,
    val avatarColorHex: String = "#00E5FF",
    val status: String = "Online",
    val isMe: Boolean = false,
    val isSpeaking: Boolean = false
) {
    val initials: String
        get() = name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercase() }
            .joinToString("")
            .ifEmpty { "?" }
}
