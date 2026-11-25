package com.example.pingroom.model

data class Room(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val isPrivate: Boolean = false,
    val activeMembers: List<User> = emptyList(),
    val lastMessage: Message? = null,
    val unreadPings: Int = 0,
    val latencyMs: Int = 24,
    val isVoiceActive: Boolean = false,
    val voiceSpeakerCount: Int = 0
)
