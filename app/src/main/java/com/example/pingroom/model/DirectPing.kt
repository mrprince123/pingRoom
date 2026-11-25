package com.example.pingroom.model

data class DirectPing(
    val id: String,
    val sender: User,
    val target: User,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isAcknowledged: Boolean = false
)

data class ServerPingNode(
    val id: String,
    val name: String,
    val host: String,
    val region: String,
    val latencyMs: Int,
    val packetLossPct: Int = 0,
    val status: String = "Optimal"
)
