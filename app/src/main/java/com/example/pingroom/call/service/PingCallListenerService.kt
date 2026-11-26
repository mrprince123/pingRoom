package com.example.pingroom.call.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.pingroom.MainActivity
import com.example.pingroom.PingRoomApp
import com.example.pingroom.R
import com.example.pingroom.call.ui.IncomingCallActivity
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.Chat
import com.example.pingroom.notification.PingNotificationManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class PingCallListenerService : Service() {

    companion object {
        const val ACTION_START = "action_start_listening"
        const val ACTION_STOP = "action_stop_listening"
        const val EXTRA_USER_ID = "extra_user_id"
        private const val CALL_NOTIFICATION_ID = 3001

        fun start(context: Context, userId: String) {
            val intent = Intent(context, PingCallListenerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USER_ID, userId)
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }

        fun stop(context: Context) {
            val intent = Intent(context, PingCallListenerService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {}
        }
    }

    private var callListener: ListenerRegistration? = null
    private var chatListener: ListenerRegistration? = null
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val notificationManager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }
    private val seenMessageIds = mutableSetOf<String>()
    private var isFirstChatSnapshot = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        if (action == ACTION_STOP) {
            cleanupListeners()
            stopSelf()
            return START_NOT_STICKY
        }

        val uid = intent?.getStringExtra(EXTRA_USER_ID) ?: FirebaseAuth.getInstance().currentUser?.uid
        if (!uid.isNullOrBlank()) {
            setupListeners(uid)
        }
        return START_STICKY
    }

    private fun setupListeners(userId: String) {
        cleanupListeners()

        // Listen for incoming calls where receiver is userId and status is CALLING
        callListener = firestore.collection("calls")
            .whereEqualTo("receiverUid", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val callingDoc = snapshot.documents.firstOrNull { doc ->
                    val status = doc.getString("status")
                    status == CallSessionStatus.CALLING.name
                }

                if (callingDoc != null) {
                    val call = callingDoc.toObject(CallSignaling::class.java) ?: return@addSnapshotListener
                    triggerIncomingCall(call)
                } else {
                    // Call was answered, declined, or ended
                    notificationManager.cancel(CALL_NOTIFICATION_ID)
                }
            }

        // Listen for incoming messages across user chats
        chatListener = firestore.collection("chats")
            .whereArrayContains("participants", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                for (doc in snapshot.documents) {
                    val chat = doc.toObject(Chat::class.java) ?: continue
                    val lastMsg = chat.lastMessage ?: continue
                    if (isFirstChatSnapshot) {
                        seenMessageIds.add(lastMsg.id)
                    } else if (lastMsg.senderId != userId && !seenMessageIds.contains(lastMsg.id)) {
                        seenMessageIds.add(lastMsg.id)
                        val otherUid = chat.participants.firstOrNull { it != userId }.orEmpty()
                        val senderName = if (chat.isGroup) {
                            "${lastMsg.senderName} (${chat.groupName ?: "Group"})"
                        } else {
                            chat.participantNames[otherUid]?.ifBlank { lastMsg.senderName } ?: lastMsg.senderName
                        }
                        PingNotificationManager.showMessageNotification(
                            context = applicationContext,
                            chatId = chat.id,
                            title = senderName.ifBlank { "New Message" },
                            content = lastMsg.content,
                            isOutbound = false
                        )
                    }
                }
                isFirstChatSnapshot = false
            }
    }

    private fun triggerIncomingCall(call: CallSignaling) {
        val fullScreenIntent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, call.callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_UID, call.callerUid)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, call.callerName)
            putExtra(IncomingCallActivity.EXTRA_CALLER_PHOTO_URL, call.callerPhotoUrl)
            putExtra(IncomingCallActivity.EXTRA_CALL_TYPE, call.type.name)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            call.callId.hashCode(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, PingRoomApp.CHANNEL_CALLS_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(call.callerName.ifBlank { "PingRoom User" })
            .setContentText("Incoming PingRoom ${call.type.name.lowercase().replaceFirstChar { it.uppercase() }} Call…")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .setAutoCancel(true)
            .setOngoing(true)
            .build()

        notificationManager.notify(CALL_NOTIFICATION_ID, notification)

        try {
            startActivity(fullScreenIntent)
        } catch (_: Exception) {}
    }

    private fun cleanupListeners() {
        try { callListener?.remove() } catch (_: Exception) {}
        try { chatListener?.remove() } catch (_: Exception) {}
        callListener = null
        chatListener = null
    }

    override fun onDestroy() {
        super.onDestroy()
        cleanupListeners()
    }
}
