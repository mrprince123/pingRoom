package com.example.pingroom

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class PingRoomApp : Application() {

    companion object {
        const val CHANNEL_MESSAGES_ID = "channel_messages"
        const val CHANNEL_CALLS_ID = "channel_calls"
        const val CHANNEL_CALLS_RINGING_ID = "channel_calls_ring"
        const val CHANNEL_BACKGROUND_LISTENER_ID = "channel_call_ready"
        const val CHANNEL_ONGOING_CALL_ID = "channel_ongoing_call"
        const val CHANNEL_MISSED_CALLS_ID = "channel_missed_calls"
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

            // Ringing Incoming Call channel used by background / FCM notifications
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val ringtoneAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val ringingCallChannel = NotificationChannel(
                CHANNEL_CALLS_RINGING_ID,
                "Incoming Call Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings and pops up incoming calls when PingRoom is closed or in the background"
                enableVibration(true)
                setSound(ringtoneUri, ringtoneAttrs)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            // Ongoing silent call service notification channel
            val ongoingCallChannel = NotificationChannel(
                CHANNEL_ONGOING_CALL_ID,
                "Ongoing Calls",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent notification while a call is active"
                setSound(null, null)
            }

            // Missed calls notification channel
            val missedCallChannel = NotificationChannel(
                CHANNEL_MISSED_CALLS_ID,
                "Missed Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for missed voice and video calls"
                enableVibration(true)
            }

            // Silent low-importance channel keeping background call & message listener alive
            val listenerChannel = NotificationChannel(
                CHANNEL_BACKGROUND_LISTENER_ID,
                "Call & Message Availability",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps incoming call alerts active while PingRoom is closed"
                setShowBadge(false)
                setSound(null, null)
            }

            notificationManager?.createNotificationChannel(messageChannel)
            notificationManager?.createNotificationChannel(callChannel)
            notificationManager?.createNotificationChannel(ringingCallChannel)
            notificationManager?.createNotificationChannel(listenerChannel)
            notificationManager?.createNotificationChannel(ongoingCallChannel)
            notificationManager?.createNotificationChannel(missedCallChannel)
        }
    }
}
