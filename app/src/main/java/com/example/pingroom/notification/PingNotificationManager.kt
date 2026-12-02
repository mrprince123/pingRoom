package com.example.pingroom.notification

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.example.pingroom.MainActivity
import com.example.pingroom.PingRoomApp
import com.example.pingroom.R
import com.example.pingroom.call.service.CallActionReceiver
import com.example.pingroom.call.ui.CallActivity
import com.example.pingroom.call.ui.IncomingCallActivity

object PingNotificationManager {

    const val CALL_NOTIFICATION_ID = 3001
    private var notificationIdCounter = 1000

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerUid: String,
        callerName: String,
        callerPhotoUrl: String,
        callType: String
    ) {
        if (callId.isBlank()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        val displayCaller = callerName.ifBlank { "PingRoom Caller" }
        val normalizedCallType = if (callType.equals("AUDIO", ignoreCase = true)) "AUDIO" else "VIDEO"

        val fullScreenIntent = Intent(context, IncomingCallActivity::class.java).apply {
            putExtra(IncomingCallActivity.EXTRA_CALL_ID, callId)
            putExtra(IncomingCallActivity.EXTRA_CALLER_UID, callerUid)
            putExtra(IncomingCallActivity.EXTRA_CALLER_NAME, displayCaller)
            putExtra(IncomingCallActivity.EXTRA_CALLER_PHOTO_URL, callerPhotoUrl)
            putExtra(IncomingCallActivity.EXTRA_CALL_TYPE, normalizedCallType)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode(),
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(context, CallActionReceiver::class.java).apply {
            action = CallActionReceiver.ACTION_DECLINE
            putExtra(CallActionReceiver.EXTRA_CALL_ID, callId)
        }
        val declinePendingIntent = PendingIntent.getBroadcast(
            context,
            callId.hashCode() + 2,
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = CallActivity.createIntent(
            context = context,
            callId = callId,
            targetUid = callerUid,
            partnerName = displayCaller,
            partnerPhoto = callerPhotoUrl,
            callType = normalizedCallType,
            isCaller = false
        )
        val answerPendingIntent = PendingIntent.getActivity(
            context,
            callId.hashCode() + 3,
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callerPerson = Person.Builder()
            .setName(displayCaller)
            .build()

        val callLabel = if (normalizedCallType == "VIDEO") "Video" else "Voice"
        val builder = NotificationCompat.Builder(context, PingRoomApp.CHANNEL_CALLS_RINGING_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(displayCaller)
            .setContentText("Incoming PingRoom $callLabel Call…")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declinePendingIntent,
                    answerPendingIntent
                ).setIsVideo(normalizedCallType == "VIDEO")
            )
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setAutoCancel(true)
            .setOngoing(true)

        try {
            notificationManager.notify(CALL_NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {}
    }

    fun cancelIncomingCallNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(CALL_NOTIFICATION_ID)
        }
    }

    fun showMessageNotification(
        context: Context,
        chatId: String,
        title: String,
        content: String,
        isOutbound: Boolean = false
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("extra_chat_id", chatId)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            chatId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayTitle = if (isOutbound) "Sent: $title" else title
        val notificationId = ++notificationIdCounter

        val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_MARK_READ
            putExtra(NotificationActionReceiver.EXTRA_CHAT_ID, chatId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notificationId)
        }
        val markReadPending = PendingIntent.getBroadcast(
            context,
            notificationId + 100,
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
            .setLabel("Reply")
            .build()
        val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_REPLY
            putExtra(NotificationActionReceiver.EXTRA_CHAT_ID, chatId)
            putExtra(NotificationActionReceiver.EXTRA_NOTIF_ID, notificationId)
        }
        val replyPending = PendingIntent.getBroadcast(
            context,
            notificationId + 200,
            replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        val replyAction = NotificationCompat.Action.Builder(
            0,
            "Reply",
            replyPending
        ).addRemoteInput(remoteInput).build()

        val builder = NotificationCompat.Builder(context, PingRoomApp.CHANNEL_MESSAGES_ID)
            .setSmallIcon(R.drawable.ic_ping_bolt)
            .setContentTitle(displayTitle)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .addAction(replyAction)
            .addAction(0, "Mark read", markReadPending)

        try {
            notificationManager.notify(notificationId, builder.build())
        } catch (_: SecurityException) {}
    }
}
