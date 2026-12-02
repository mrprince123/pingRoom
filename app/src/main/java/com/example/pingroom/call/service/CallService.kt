package com.example.pingroom.call.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.pingroom.MainActivity
import com.example.pingroom.PingRoomApp
import com.example.pingroom.R
import com.example.pingroom.call.ui.CallActivity

class CallService : Service() {

    companion object {
        const val ACTION_START_CALL = "action_start_call"
        const val ACTION_UPDATE_CALL = "action_update_call"
        const val ACTION_ENABLE_SCREEN_SHARE = "action_enable_screen_share"
        const val ACTION_END_CALL = "action_end_call"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_CALL_TYPE = "extra_call_type"
        const val EXTRA_CALL_STATUS = "extra_call_status"
        const val EXTRA_IS_MUTED = "extra_is_muted"
        const val EXTRA_IS_SPEAKER = "extra_is_speaker"
        const val NOTIFICATION_ID = 2001
        private const val MISSED_CALL_BASE_ID = 2500

        fun showMissedCallNotification(
            context: Context,
            callId: String,
            partnerUid: String,
            partnerName: String,
            callType: String
        ) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "calls")
            }
            val openPending = PendingIntent.getActivity(
                context,
                callId.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val callbackIntent = CallActivity.createIntent(
                context = context,
                callId = java.util.UUID.randomUUID().toString(),
                targetUid = partnerUid,
                partnerName = partnerName,
                callType = callType,
                isCaller = true
            )
            val callbackPending = PendingIntent.getActivity(
                context,
                callId.hashCode() + 1,
                callbackIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val typeLabel = if (callType.equals("VIDEO", ignoreCase = true)) "video call" else "voice call"
            val notif = NotificationCompat.Builder(context, PingRoomApp.CHANNEL_MISSED_CALLS_ID)
                .setSmallIcon(R.drawable.ic_ping_bolt)
                .setContentTitle("Missed $typeLabel")
                .setContentText(partnerName.ifBlank { "PingRoom Contact" })
                .setContentIntent(openPending)
                .setAutoCancel(true)
                .addAction(0, "Call back", callbackPending)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            nm.notify(MISSED_CALL_BASE_ID + (callId.hashCode() and 0xFF), notif)
        }
    }

    private var lastCallerName: String = "PingRoom Call"
    private var lastCallType: String = "VIDEO"
    private var lastStatus: String = "Ongoing call"
    private var lastMuted: Boolean = false
    private var lastSpeaker: Boolean = true
    private var screenShareActive: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_CALL, ACTION_UPDATE_CALL -> {
                lastCallerName = intent.getStringExtra(EXTRA_CALLER_NAME) ?: lastCallerName
                lastCallType = intent.getStringExtra(EXTRA_CALL_TYPE) ?: lastCallType
                lastStatus = intent.getStringExtra(EXTRA_CALL_STATUS) ?: lastStatus
                if (intent.hasExtra(EXTRA_IS_MUTED)) {
                    lastMuted = intent.getBooleanExtra(EXTRA_IS_MUTED, false)
                }
                if (intent.hasExtra(EXTRA_IS_SPEAKER)) {
                    lastSpeaker = intent.getBooleanExtra(EXTRA_IS_SPEAKER, true)
                }
                startOrUpdateForeground()
            }
            ACTION_ENABLE_SCREEN_SHARE -> {
                screenShareActive = true
                startOrUpdateForeground()
            }
            ACTION_END_CALL -> {
                screenShareActive = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startOrUpdateForeground() {
        val launchIntent = Intent(this, CallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val muteIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_TOGGLE_MUTE
        }
        val mutePending = PendingIntent.getBroadcast(
            this, 10, muteIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val speakerIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_TOGGLE_SPEAKER
        }
        val speakerPending = PendingIntent.getBroadcast(
            this, 11, speakerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val hangupIntent = Intent(this, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_HANGUP
        }
        val hangupPending = PendingIntent.getBroadcast(
            this, 12, hangupIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val typeLabel = if (lastCallType.contains("VIDEO", ignoreCase = true)) "Video Call" else "Voice Call"
        val notification: Notification = NotificationCompat.Builder(this, PingRoomApp.CHANNEL_ONGOING_CALL_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(lastCallerName)
            .setContentText("$typeLabel · $lastStatus")
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(ActiveCallBridge.summary.value.isConnected)
            .addAction(0, if (lastMuted) "Unmute" else "Mute", mutePending)
            .addAction(0, if (lastSpeaker) "Earpiece" else "Speaker", speakerPending)
            .addAction(0, "Hang Up", hangupPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMic = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val hasCam = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED

            var fgsType = 0
            if (hasMic) {
                fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (lastCallType.contains("Video", ignoreCase = true) && hasCam) {
                fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
            if (screenShareActive) {
                fgsType = fgsType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }

            if (fgsType == 0) {
                Log.w("CallService", "Skipping startForeground: missing required runtime permissions")
                stopSelf()
                return
            }

            try {
                startForeground(NOTIFICATION_ID, notification, fgsType)
            } catch (e: SecurityException) {
                Log.e("CallService", "Foreground service permission error", e)
                stopSelf()
            } catch (e: Exception) {
                Log.e("CallService", "Failed to start foreground call service", e)
                stopSelf()
            }
        } else {
            try {
                startForeground(NOTIFICATION_ID, notification)
            } catch (e: Exception) {
                Log.e("CallService", "Failed to start foreground call service", e)
                stopSelf()
            }
        }
    }
}
