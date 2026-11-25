package com.example.pingroom.data

import com.example.pingroom.model.DirectPing
import com.example.pingroom.model.Message
import com.example.pingroom.model.Room
import com.example.pingroom.model.ServerPingNode
import com.example.pingroom.model.User
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

object PingRoomRepository {

    private val scope = CoroutineScope(Dispatchers.Default)

    // Current logged-in user
    private val _currentUser = MutableStateFlow(
        User(
            id = "me_1",
            name = "Prince Sahni",
            handle = "@princesahni",
            avatarColorHex = "#00E5FF",
            status = "Online",
            isMe = true
        )
    )
    val currentUser: StateFlow<User> = _currentUser.asStateFlow()

    // Mock Users
    val sampleUsers = listOf(
        User("u1", "Aria Stark", "@aria_code", "#00F5A0", "Online"),
        User("u2", "Marcus Vance", "@marcus_v", "#8B5CF6", "In Voice"),
        User("u3", "Elena Rostova", "@elena_ux", "#F43F5E", "Online"),
        User("u4", "Devon Knight", "@devon_k", "#F59E0B", "Away"),
        User("u5", "Sophia Lin", "@sophia_l", "#00E5FF", "Online")
    )

    // Rooms State
    private val _rooms = MutableStateFlow<List<Room>>(emptyList())
    val rooms: StateFlow<List<Room>> = _rooms.asStateFlow()

    // Room Messages State: Map<RoomId, MutableStateFlow<List<Message>>>
    private val messagesByRoom = mutableMapOf<String, MutableStateFlow<List<Message>>>()

    // Direct Pings State
    private val _directPings = MutableStateFlow<List<DirectPing>>(emptyList())
    val directPings: StateFlow<List<DirectPing>> = _directPings.asStateFlow()

    // Server Ping Nodes
    private val _serverNodes = MutableStateFlow<List<ServerPingNode>>(emptyList())
    val serverNodes: StateFlow<List<ServerPingNode>> = _serverNodes.asStateFlow()

    init {
        seedInitialData()
        startLivePulseSimulation()
    }

    private fun seedInitialData() {
        val defaultRooms = listOf(
            Room(
                id = "room_tech_pulse",
                name = "⚡ Tech Pulse & Architecture",
                description = "Deep dive into system design, Kotlin coroutines, microservices and AI",
                category = "Engineering",
                activeMembers = listOf(sampleUsers[0], sampleUsers[1], sampleUsers[2]),
                latencyMs = 18,
                isVoiceActive = true,
                voiceSpeakerCount = 2,
                unreadPings = 3
            ),
            Room(
                id = "room_dev_chill",
                name = "☕ Coffee & Code Hangout",
                description = "Casual morning chats, music shares, and general daily standup banter",
                category = "Social",
                activeMembers = listOf(sampleUsers[1], sampleUsers[3], sampleUsers[4]),
                latencyMs = 24,
                isVoiceActive = false,
                voiceSpeakerCount = 0,
                unreadPings = 1
            ),
            Room(
                id = "room_android_ninjas",
                name = "🤖 Android OS & Jetpack",
                description = "Material 3, edge-to-edge, performance benchmarks, and native dev",
                category = "Mobile",
                activeMembers = listOf(sampleUsers[0], sampleUsers[2], sampleUsers[4]),
                latencyMs = 12,
                isVoiceActive = true,
                voiceSpeakerCount = 3,
                unreadPings = 5
            ),
            Room(
                id = "room_gaming_arena",
                name = "🎮 Cyber Arena & Esports",
                description = "Co-op matches, strategy discussions, and weekend tournament planning",
                category = "Gaming",
                activeMembers = listOf(sampleUsers[3], sampleUsers[4]),
                latencyMs = 32,
                isVoiceActive = false,
                voiceSpeakerCount = 0,
                unreadPings = 0
            )
        )
        _rooms.value = defaultRooms

        // Messages for first room
        val now = System.currentTimeMillis()
        val room1Messages = mutableListOf(
            Message(
                id = "m1",
                roomId = "room_tech_pulse",
                sender = sampleUsers[0],
                content = "Hey everyone! We just shipped the new WebSocket latency pipeline.",
                timestamp = now - 3600000,
                isFromMe = false
            ),
            Message(
                id = "m2",
                roomId = "room_tech_pulse",
                sender = sampleUsers[1],
                content = "Awesome news! Testing round-trip ping times right now.",
                timestamp = now - 1800000,
                isFromMe = false
            ),
            Message(
                id = "m3",
                roomId = "room_tech_pulse",
                sender = sampleUsers[2],
                content = "PING! ⚡ Need an urgent look at PR #482 on the connection pooler!",
                timestamp = now - 600000,
                isPingAlert = true,
                reactions = mutableMapOf("🔥" to 3, "🚀" to 2),
                isFromMe = false
            )
        )
        messagesByRoom["room_tech_pulse"] = MutableStateFlow(room1Messages)

        // Direct Pings
        _directPings.value = listOf(
            DirectPing("dp1", sampleUsers[0], _currentUser.value, "Hey Prince! Quick sync in 5 mins? ☕", now - 1200000),
            DirectPing("dp2", sampleUsers[1], _currentUser.value, "Checked your latest branch. Looks super clean! 🚀", now - 3400000),
            DirectPing("dp3", sampleUsers[2], _currentUser.value, "Ping! Voice room is active, hop on! 🎙️", now - 7200000)
        )

        // Server Ping Nodes
        _serverNodes.value = listOf(
            ServerPingNode("sn1", "US East (N. Virginia)", "us-east.pingroom.net", "Virginia, USA", 28, 0, "Optimal"),
            ServerPingNode("sn2", "EU Central (Frankfurt)", "eu-central.pingroom.net", "Frankfurt, Germany", 42, 0, "Optimal"),
            ServerPingNode("sn3", "Asia South (Mumbai)", "in-mum.pingroom.net", "Mumbai, India", 11, 0, "Ultra Fast"),
            ServerPingNode("sn4", "AP East (Tokyo)", "ap-east.pingroom.net", "Tokyo, Japan", 65, 1, "Good"),
            ServerPingNode("sn5", "Voice Relay Mesh", "voice.pingroom.net", "Global Edge", 19, 0, "Optimal")
        )
    }

    fun getRoom(roomId: String): Room? {
        return _rooms.value.find { it.id == roomId }
    }

    fun getRoomMessages(roomId: String): StateFlow<List<Message>> {
        return messagesByRoom.getOrPut(roomId) {
            MutableStateFlow(
                listOf(
                    Message(
                        id = UUID.randomUUID().toString(),
                        roomId = roomId,
                        sender = sampleUsers[0],
                        content = "Welcome to the room! Let's start the conversation.",
                        timestamp = System.currentTimeMillis() - 300000,
                        isFromMe = false
                    )
                )
            )
        }.asStateFlow()
    }

    fun sendMessage(roomId: String, text: String, isPingAlert: Boolean = false): Message {
        val me = _currentUser.value
        val msg = Message(
            id = UUID.randomUUID().toString(),
            roomId = roomId,
            sender = me,
            content = text,
            timestamp = System.currentTimeMillis(),
            isPingAlert = isPingAlert,
            isFromMe = true
        )
        val flow = messagesByRoom.getOrPut(roomId) { MutableStateFlow(emptyList()) }
        flow.update { it + msg }

        // Update room's last message
        _rooms.update { list ->
            list.map { room ->
                if (room.id == roomId) {
                    room.copy(lastMessage = msg)
                } else room
            }
        }
        return msg
    }

    fun addReaction(roomId: String, messageId: String, emoji: String) {
        val flow = messagesByRoom[roomId] ?: return
        flow.update { list ->
            list.map { msg ->
                if (msg.id == messageId) {
                    val reactions = msg.reactions.toMutableMap()
                    reactions[emoji] = (reactions[emoji] ?: 0) + 1
                    msg.copy(reactions = reactions)
                } else msg
            }
        }
    }

    fun createRoom(name: String, description: String, category: String, isPrivate: Boolean): Room {
        val newRoom = Room(
            id = "room_" + UUID.randomUUID().toString().take(8),
            name = name,
            description = description,
            category = category,
            isPrivate = isPrivate,
            activeMembers = listOf(_currentUser.value),
            latencyMs = 14,
            isVoiceActive = false,
            voiceSpeakerCount = 0,
            unreadPings = 0
        )
        _rooms.update { listOf(newRoom) + it }
        return newRoom
    }

    fun sendDirectPing(targetUser: User, note: String) {
        val ping = DirectPing(
            id = UUID.randomUUID().toString(),
            sender = _currentUser.value,
            target = targetUser,
            message = note.ifBlank { "PING! ⚡ Direct nudge" },
            timestamp = System.currentTimeMillis()
        )
        _directPings.update { listOf(ping) + it }
    }

    fun toggleVoice(roomId: String, join: Boolean) {
        _rooms.update { list ->
            list.map { room ->
                if (room.id == roomId) {
                    val count = if (join) room.voiceSpeakerCount + 1 else maxOf(0, room.voiceSpeakerCount - 1)
                    room.copy(
                        isVoiceActive = count > 0,
                        voiceSpeakerCount = count
                    )
                } else room
            }
        }
    }

    fun updateProfile(name: String, handle: String, status: String) {
        _currentUser.update {
            it.copy(name = name, handle = handle, status = status)
        }
    }

    private fun startLivePulseSimulation() {
        scope.launch {
            while (true) {
                delay(12000)
                // Randomly fluctuate ping nodes slightly to simulate real dynamic network
                _serverNodes.update { nodes ->
                    nodes.map { node ->
                        val delta = (-2..2).random()
                        val newLatency = maxOf(8, node.latencyMs + delta)
                        node.copy(latencyMs = newLatency)
                    }
                }
            }
        }
    }
}
