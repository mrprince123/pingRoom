package com.example.pingroom

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class PingRoomApp : Application() {

    companion object {
        const val CHANNEL_MESSAGES_ID = "channel_messages"
        const val CHANNEL_CALLS_ID = "channel_calls"
    }

    override fun onCreate() {
        super.onCreate()
        initFirebase()
        createNotificationChannels()
        val uid = try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid } catch (_: Exception) { null }
        if (!uid.isNullOrBlank()) {
            com.example.pingroom.call.service.PingCallListenerService.start(this, uid)
        }
    }

    private fun initFirebase() {
        if (FirebaseApp.getApps(this).isEmpty()) {
            try {
                FirebaseApp.initializeApp(this)
            } catch (_: Exception) {
                try {
                    val options = FirebaseOptions.Builder()
                        .setApplicationId("1:586513573188:android:932e41dce6be932e54e311")
                        .setApiKey("AIzaSyCaC7xsolZJcpdbOsk-EyD13klzdyUlXo8")
                        .setProjectId("pingroom-58a91")
                        .setDatabaseUrl("https://pingroom-58a91-default-rtdb.firebaseio.com")
                        .setStorageBucket("pingroom-58a91.firebasestorage.app")
                        .build()
                    FirebaseApp.initializeApp(this, options)
                } catch (_: Exception) {}
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Message notifications channel
            val messageChannel = NotificationChannel(
                CHANNEL_MESSAGES_ID,
                "Messages & Groups",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming chat and group message alerts"
                enableVibration(true)
            }

            // High-priority Full-screen call notifications channel
            val callChannel = NotificationChannel(
                CHANNEL_CALLS_ID,
                "Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming WebRTC audio and video call alerts"
                enableVibration(true)
                setSound(null, null) // In-call ringtone managed by CallService
            }

            notificationManager?.createNotificationChannel(messageChannel)
            notificationManager?.createNotificationChannel(callChannel)
        }
    }
}
