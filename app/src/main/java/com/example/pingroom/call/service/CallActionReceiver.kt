package com.example.pingroom.call.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.pingroom.call.data.CallRepositoryImpl
import com.example.pingroom.notification.PingNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_HANGUP = "com.example.pingroom.action.CALL_HANGUP"
        const val ACTION_DECLINE = "com.example.pingroom.action.CALL_DECLINE"
        const val ACTION_TOGGLE_MUTE = "com.example.pingroom.action.CALL_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.example.pingroom.action.CALL_TOGGLE_SPEAKER"
        const val EXTRA_CALL_ID = "extra_call_id"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ACTION_HANGUP -> {
                ActiveCallBridge.onHangupAction?.invoke()
                context.stopService(Intent(context, CallService::class.java))
            }
            ACTION_TOGGLE_MUTE -> {
                ActiveCallBridge.onToggleMuteAction?.invoke()
            }
            ACTION_TOGGLE_SPEAKER -> {
                ActiveCallBridge.onToggleSpeakerAction?.invoke()
            }
            ACTION_DECLINE -> {
                val callId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
                PingNotificationManager.cancelIncomingCallNotification(context)
                if (callId.isNotBlank()) {
                    val pendingResult = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            CallRepositoryImpl().declineCall(callId)
                        } finally {
                            pendingResult.finish()
                        }
                    }
                }
            }
        }
    }
}
