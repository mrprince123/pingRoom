package com.example.pingroom.notification

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_MARK_READ = "com.example.pingroom.action.MARK_READ"
        const val ACTION_REPLY = "com.example.pingroom.action.INLINE_REPLY"
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val KEY_TEXT_REPLY = "key_text_reply"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val chatId = intent.getStringExtra(EXTRA_CHAT_ID) ?: return
        val notifId = intent.getIntExtra(EXTRA_NOTIF_ID, chatId.hashCode())
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull().orEmpty()
        if (uid.isBlank()) return

        val repo = ChatRepositoryImpl()
        when (action) {
            ACTION_MARK_READ -> {
                CoroutineScope(Dispatchers.IO).launch {
                    repo.markChatAsRead(chatId, uid)
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(notifId)
            }
            ACTION_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_TEXT_REPLY)?.toString().orEmpty()
                if (replyText.isNotBlank()) {
                    val name = runCatching { FirebaseAuth.getInstance().currentUser?.displayName }.getOrNull() ?: "You"
                    CoroutineScope(Dispatchers.IO).launch {
                        repo.sendTextMessage(chatId, uid, name, replyText.trim())
                        repo.markChatAsRead(chatId, uid)
                    }
                }
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(notifId)
            }
        }
    }
}
