package com.example.pingroom.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.pingroom.MainActivity
import com.example.pingroom.PingRoomApp
import com.example.pingroom.R
import com.example.pingroom.call.ui.IncomingCallActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PingFirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null) {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .update("fcmToken", token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val type = data["type"] ?: "message"

        if (type == "call") {
            handleIncomingCallNotification(data)
        } else {
            handleChatMessageNotification(data, remoteMessage.notification)
        }
    }

    private fun handleIncomingCallNotification(data: Map<String, String>) {
        val callId = data["callId"].orEmpty()
        val callerName = data["callerName"] ?: "WhatsApp Caller"
        val callType = data["callType"] ?: "VIDEO"

        val fullScreenIntent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(IncomingCallActivity.EXTRA_CALL_TYPE, callType)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this, 201, fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, PingRoomApp.CHANNEL_CALLS_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(callerName)
            .setContentText("Incoming WhatsApp $callType Call")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setAutoCancel(true)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(3001, notification)
    }

    private fun handleChatMessageNotification(data: Map<String, String>, notification: RemoteMessage.Notification?) {
        val senderName = notification?.title ?: data["senderName"] ?: "New Message"
        val messageBody = notification?.body ?: data["content"] ?: "You received a new message"
        val chatId = data["chatId"].orEmpty()

        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("extra_chat_id", chatId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this, 101, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notificationBuilder = NotificationCompat.Builder(this, PingRoomApp.CHANNEL_MESSAGES_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(senderName)
            .setContentText(messageBody)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(chatId.hashCode(), notificationBuilder.build())
    }
}
