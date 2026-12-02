package com.example.pingroom.call.service

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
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
        private const val TAG = "PingCallListener"
        const val ACTION_START = "action_start_listening"
        const val ACTION_STOP = "action_stop_listening"
        const val EXTRA_USER_ID = "extra_user_id"
        private const val LISTENER_NOTIFICATION_ID = 3100
        private const val STALE_CALL_THRESHOLD_MS = 90_000L

        fun start(context: Context, userId: String) {
            if (userId.isBlank()) return
            val intent = Intent(context, PingCallListenerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_USER_ID, userId)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService fallback: ${e.message}")
                runCatching { context.startService(intent) }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, PingCallListenerService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }
    }

    private var callListener: ListenerRegistration? = null
    private var chatListener: ListenerRegistration? = null
    private var activeUserId: String? = null
    private val firestore by lazy { FirebaseFirestore.getInstance() }
    private val seenMessageIds = mutableSetOf<String>()
    private val launchedCallIds = mutableSetOf<String>()
    private var isFirstChatSnapshot = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        if (action == ACTION_STOP) {
            activeUserId = null
            cleanupListeners()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground()

        val uid = intent?.getStringExtra(EXTRA_USER_ID)
            ?.takeIf { it.isNotBlank() }
            ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

        if (!uid.isNullOrBlank()) {
            if (uid != activeUserId || callListener == null) {
                activeUserId = uid
                setupListeners(uid)
            }
        } else {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun promoteToForeground() {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            3101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, PingRoomApp.CHANNEL_BACKGROUND_LISTENER_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle("PingRoom ready for calls")
            .setContentText("Listening for incoming voice & video calls")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPending)
            .setSilent(true)
            .setOngoing(true)
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    LISTENER_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
                )
            } else {
                startForeground(LISTENER_NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to promote listener to foreground: ${e.message}")
        }
    }

    private fun setupListeners(userId: String) {
        cleanupListeners()

        // Listen for incoming calls where receiver is userId
        callListener = firestore.collection("calls")
            .whereEqualTo("receiverUid", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Incoming call listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                val now = System.currentTimeMillis()
                val callingDoc = snapshot.documents.firstOrNull { doc ->
                    val status = doc.getString("status")
                    val createdAt = doc.getLong("createdAt") ?: now
                    status == CallSessionStatus.CALLING.name &&
                        (now - createdAt) <= STALE_CALL_THRESHOLD_MS
                }

                if (callingDoc != null) {
                    val call = callingDoc.toObject(CallSignaling::class.java) ?: return@addSnapshotListener
                    if (ActiveCallBridge.summary.value.callId == call.callId && ActiveCallBridge.summary.value.isActive) {
                        return@addSnapshotListener
                    }
                    if (launchedCallIds.add(call.callId)) {
                        triggerIncomingCall(call)
                    }
                } else {
                    PingNotificationManager.cancelIncomingCallNotification(applicationContext)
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
        PingNotificationManager.showIncomingCallNotification(
            context = applicationContext,
            callId = call.callId,
            callerUid = call.callerUid,
            callerName = call.callerName,
            callerPhotoUrl = call.callerPhotoUrl,
            callType = call.type.name
        )

        val fullScreenIntent = Intent(this, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, call.callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_UID, call.callerUid)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, call.callerName)
            putExtra(IncomingCallActivity.EXTRA_CALLER_PHOTO_URL, call.callerPhotoUrl)
            putExtra(IncomingCallActivity.EXTRA_CALL_TYPE, call.type.name)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        try {
            startActivity(fullScreenIntent)
        } catch (_: Exception) {}
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        val uid = activeUserId ?: runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        if (!uid.isNullOrBlank()) {
            val restartIntent = Intent(applicationContext, CallListenerRestartReceiver::class.java).apply {
                action = CallListenerRestartReceiver.ACTION_RESTART_CALL_LISTENER
            }
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                3102,
                restartIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 800L,
                pendingIntent
            )
        }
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
