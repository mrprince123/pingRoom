package com.example.pingroom.presence.data

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class UserPresence(
    val state: String = "offline",
    val lastSeen: Long = 0L
) {
    val isOnline: Boolean get() = state == "online"
}

interface PresenceManager {
    fun trackUserPresence(userId: String)
    fun getUserPresence(userId: String): Flow<UserPresence>
    fun setTyping(chatId: String, userId: String, isTyping: Boolean)
    fun getTypingUsers(chatId: String): Flow<List<String>>
    fun goOffline(userId: String)
}

class FirebasePresenceManager(
    private val database: FirebaseDatabase = try {
        FirebaseDatabase.getInstance()
    } catch (_: Exception) {
        FirebaseDatabase.getInstance()
    }
) : PresenceManager {

    private var connectedListener: ValueEventListener? = null
    private var currentTrackedUid: String? = null

    override fun trackUserPresence(userId: String) {
        if (userId.isBlank()) return
        currentTrackedUid = userId

        val userStatusRef = database.getReference("status").child(userId)
        val connectedRef = database.getReference(".info/connected")

        connectedListener?.let { connectedRef.removeEventListener(it) }

        connectedListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) ?: false
                if (connected) {
                    val offlineStatus = mapOf(
                        "state" to "offline",
                        "lastSeen" to ServerValue.TIMESTAMP
                    )
                    val onlineStatus = mapOf(
                        "state" to "online",
                        "lastSeen" to ServerValue.TIMESTAMP
                    )

                    // On unexpected disconnection or app backgrounding/kill
                    userStatusRef.onDisconnect().setValue(offlineStatus)

                    // Currently active online
                    userStatusRef.setValue(onlineStatus)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                // Log or handle error gracefully
            }
        }

        connectedRef.addValueEventListener(connectedListener as ValueEventListener)
    }

    override fun getUserPresence(userId: String): Flow<UserPresence> = callbackFlow {
        if (userId.isBlank()) {
            trySend(UserPresence())
            close()
            return@callbackFlow
        }

        val userStatusRef = database.getReference("status").child(userId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val state = snapshot.child("state").getValue(String::class.java) ?: "offline"
                val lastSeen = snapshot.child("lastSeen").getValue(Long::class.java) ?: 0L
                trySend(UserPresence(state = state, lastSeen = lastSeen))
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(UserPresence())
            }
        }

        userStatusRef.addValueEventListener(listener)
        awaitClose { userStatusRef.removeEventListener(listener) }
    }

    override fun setTyping(chatId: String, userId: String, isTyping: Boolean) {
        if (chatId.isBlank() || userId.isBlank()) return
        val typingRef = database.getReference("typing").child(chatId).child(userId)

        if (isTyping) {
            typingRef.onDisconnect().removeValue()
            typingRef.setValue(true)
        } else {
            typingRef.removeValue()
        }
    }

    override fun getTypingUsers(chatId: String): Flow<List<String>> = callbackFlow {
        if (chatId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val chatTypingRef = database.getReference("typing").child(chatId)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val typingUids = mutableListOf<String>()
                for (child in snapshot.children) {
                    if (child.getValue(Boolean::class.java) == true) {
                        child.key?.let { typingUids.add(it) }
                    }
                }
                trySend(typingUids)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }

        chatTypingRef.addValueEventListener(listener)
        awaitClose { chatTypingRef.removeEventListener(listener) }
    }

    override fun goOffline(userId: String) {
        if (userId.isBlank()) return
        val userStatusRef = database.getReference("status").child(userId)
        val offlineStatus = mapOf(
            "state" to "offline",
            "lastSeen" to ServerValue.TIMESTAMP
        )
        userStatusRef.setValue(offlineStatus)
    }
}
