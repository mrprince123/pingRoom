package com.example.pingroom.call.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.example.pingroom.call.audio.CallRinger
import com.example.pingroom.call.data.CallPreferencesStore
import com.example.pingroom.call.data.CallRepositoryImpl
import com.example.pingroom.call.service.CallService
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.notification.PingNotificationManager
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.DarkSurfaceContainer
import com.example.pingroom.ui.theme.OnCallDecline
import com.example.pingroom.ui.theme.PingRoomTheme
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class IncomingCallActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALLER_UID = "extra_caller_uid"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_CALLER_PHOTO_URL = "extra_caller_photo_url"
        const val EXTRA_CALL_TYPE = "extra_call_type"
    }

    private val callRepository = CallRepositoryImpl()
    private lateinit var callRinger: CallRinger

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        callRinger = CallRinger(this)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }

        val callId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val callerUid = intent.getStringExtra(EXTRA_CALLER_UID).orEmpty()
        val callerName = intent.getStringExtra(EXTRA_CALLER_NAME) ?: "PingRoom Contact"
        val callerPhotoUrl = intent.getStringExtra(EXTRA_CALLER_PHOTO_URL).orEmpty()
        val callType = intent.getStringExtra(EXTRA_CALL_TYPE) ?: "VIDEO"

        val ringtoneMode = CallPreferencesStore.get(this).state.value.ringtoneMode
        PingNotificationManager.cancelIncomingCallNotification(this)
        callRinger.startRinging(ringtoneMode)

        if (callId.isNotBlank()) {
            lifecycleScope.launch {
                callRepository.markRinging(callId)
                callRepository.listenToCallSession(callId).collect { session ->
                    if (session == null ||
                        session.status == CallSessionStatus.ENDED ||
                        session.status == CallSessionStatus.DECLINED ||
                        session.status == CallSessionStatus.MISSED
                    ) {
                        callRinger.stop()
                        if (session?.status == CallSessionStatus.MISSED) {
                            CallService.showMissedCallNotification(
                                context = applicationContext,
                                callId = callId,
                                partnerUid = callerUid,
                                partnerName = callerName,
                                callType = callType
                            )
                        }
                        finish()
                    }
                }
            }
        }

        setContent {
            PingRoomTheme {
                IncomingCallContent(
                    callerName = callerName,
                    callerPhotoUrl = callerPhotoUrl,
                    callType = callType,
                    onAccept = {
                        callRinger.stop()
                        val callIntent = CallActivity.createIntent(
                            context = this@IncomingCallActivity,
                            callId = callId,
                            targetUid = callerUid,
                            partnerName = callerName,
                            partnerPhoto = callerPhotoUrl,
                            callType = callType,
                            isCaller = false
                        )
                        startActivity(callIntent)
                        finish()
                    },
                    onDecline = {
                        callRinger.stop()
                        CoroutineScope(Dispatchers.IO).launch {
                            callRepository.declineCall(callId)
                        }
                        finish()
                    },
                    onQuickReplyAndDecline = { replyText ->
                        callRinger.stop()
                        val myUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
                        val myName = runCatching { FirebaseAuth.getInstance().currentUser?.displayName.orEmpty() }.getOrDefault("User")
                        CoroutineScope(Dispatchers.IO).launch {
                            callRepository.declineCall(callId)
                            if (myUid.isNotBlank() && callerUid.isNotBlank()) {
                                val chatRepo = ChatRepositoryImpl()
                                val chat = chatRepo.getOrCreateDirectChat(myUid, callerUid).getOrNull()
                                if (chat != null) {
                                    chatRepo.sendTextMessage(chat.id, myUid, myName, replyText)
                                }
                            }
                        }
                        finish()
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::callRinger.isInitialized) {
            callRinger.stop()
        }
    }
}

@Composable
fun IncomingCallContent(
    callerName: String,
    callerPhotoUrl: String = "",
    callType: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onQuickReplyAndDecline: (String) -> Unit = { onDecline() }
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkSurfaceContainer)
            .padding(32.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 80.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PingAvatar(
                photoUrl = callerPhotoUrl,
                displayName = callerName,
                size = 104.dp
            )

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = callerName,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "PingRoom $callType Call",
                fontSize = 15.sp,
                color = Color.White.copy(alpha = 0.7f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Velvet Quick Reply & Decline chips
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "I'll call you back.",
                    "I'm in a meeting. Can I call you later?",
                    "Can't talk now, please text me."
                ).forEach { msg ->
                    Text(
                        text = msg,
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable { onQuickReplyAndDecline(msg) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Accept & Decline Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                // Decline Button
                FloatingActionButton(
                    onClick = onDecline,
                    containerColor = CallDecline,
                    contentColor = OnCallDecline,
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(imageVector = Icons.Default.CallEnd, contentDescription = "Decline")
                }

                // Accept Button
                FloatingActionButton(
                    onClick = onAccept,
                    containerColor = CallAccept,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = if (callType.equals("VIDEO", ignoreCase = true)) Icons.Default.Videocam else Icons.Default.Call,
                        contentDescription = "Accept"
                    )
                }
            }
        }
    }
}
