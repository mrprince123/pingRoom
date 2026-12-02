package com.example.pingroom.call.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.google.firebase.auth.FirebaseAuth

/**
 * Restarts PingCallListenerService after device boot, app update, or task swipe-away
 * whenever a user session is active.
 */
class CallListenerRestartReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_RESTART_CALL_LISTENER = "com.example.pingroom.action.RESTART_CALL_LISTENER"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()
        if (!uid.isNullOrBlank()) {
            PingCallListenerService.start(context.applicationContext, uid)
        }
    }
}
