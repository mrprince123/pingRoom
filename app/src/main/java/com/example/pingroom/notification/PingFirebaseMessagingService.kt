package com.example.pingroom.notification

import android.content.Intent
import android.util.Log
import com.example.pingroom.call.service.ActiveCallBridge
import com.example.pingroom.call.service.CallService
import com.example.pingroom.call.ui.IncomingCallActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PingFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "PingFcmService"

        fun syncFcmToken(uid: String) {
            if (uid.isBlank()) return
            runCatching {
                FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        FirebaseFirestore.getInstance().collection("users").document(uid)
                            .set(mapOf("fcmToken" to token), SetOptions.merge())
                            .addOnFailureListener { e ->
                                Log.w(TAG, "Failed to sync FCM token for $uid: ${e.message}")
                            }
                    }
                }
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        if (!uid.isNullOrBlank()) {
            FirebaseFirestore.getInstance().collection("users").document(uid)
                .set(mapOf("fcmToken" to token), SetOptions.merge())
                .addOnFailureListener { e ->
                    Log.w(TAG, "Failed to save refreshed FCM token: ${e.message}")
                }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        when (data["type"] ?: "message") {
            "call" -> handleIncomingCallNotification(data)
            "call_ended", "call_cancelled" -> PingNotificationManager.cancelIncomingCallNotification(applicationContext)
            "call_missed" -> {
                PingNotificationManager.cancelIncomingCallNotification(applicationContext)
                val callId = data["callId"].orEmpty()
                if (callId.isNotBlank()) {
                    CallService.showMissedCallNotification(
                        context = applicationContext,
                        callId = callId,
                        partnerUid = data["callerUid"].orEmpty(),
                        partnerName = data["callerName"] ?: "PingRoom Contact",
                        callType = data["callType"] ?: "VIDEO"
                    )
                }
            }
            else -> handleChatMessageNotification(data, remoteMessage.notification)
        }
    }

    private fun handleIncomingCallNotification(data: Map<String, String>) {
        val callId = data["callId"].orEmpty()
        if (callId.isBlank()) return

        val active = ActiveCallBridge.summary.value
        if (active.isActive && active.callId == callId) return

        val callerUid = data["callerUid"].orEmpty()
        val callerName = data["callerName"] ?: "PingRoom Caller"
        val callerPhotoUrl = data["callerPhotoUrl"].orEmpty()
        val callType = data["callType"] ?: "VIDEO"

        PingNotificationManager.showIncomingCallNotification(
            context = applicationContext,
            callId = callId,
            callerUid = callerUid,
            callerName = callerName,
            callerPhotoUrl = callerPhotoUrl,
            callType = callType
        )

        val fullScreenIntent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_UID, callerUid)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, callerName)
            putExtra(IncomingCallActivity.EXTRA_CALLER_PHOTO_URL, callerPhotoUrl)
            putExtra(IncomingCallActivity.EXTRA_CALL_TYPE, callType)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { startActivity(fullScreenIntent) }
    }

    private fun handleChatMessageNotification(data: Map<String, String>, notification: RemoteMessage.Notification?) {
        val senderName = notification?.title ?: data["senderName"] ?: "New Message"
        val messageBody = notification?.body ?: data["content"] ?: "You received a new message"
        val chatId = data["chatId"].orEmpty()

        PingNotificationManager.showMessageNotification(
            context = applicationContext,
            chatId = chatId,
            title = senderName,
            content = messageBody,
            isOutbound = false
        )
    }
}
