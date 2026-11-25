package com.example.pingroom.model

data class Message(
    val id: String,
    val roomId: String,
    val sender: User,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isPingAlert: Boolean = false,
    val reactions: MutableMap<String, Int> = mutableMapOf(),
    val isFromMe: Boolean = false
)
