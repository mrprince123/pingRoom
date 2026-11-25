package com.example.pingroom.call.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.MainActivity
import com.example.pingroom.call.data.CallRepositoryImpl
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.DarkSurfaceContainer
import com.example.pingroom.ui.theme.OnCallDecline
import com.example.pingroom.ui.theme.PingRoomTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class IncomingCallActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALLER_UID = "extra_caller_uid"
        const val EXTRA_CALLER_NAME = "extra_caller_name"
        const val EXTRA_CALL_TYPE = "extra_call_type"
    }

    private val callRepository = CallRepositoryImpl()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val callId = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
        val callerUid = intent.getStringExtra(EXTRA_CALLER_UID).orEmpty()
        val callerName = intent.getStringExtra(EXTRA_CALLER_NAME) ?: "PingRoom Contact"
        val callType = intent.getStringExtra(EXTRA_CALL_TYPE) ?: "VIDEO"

        setContent {
            PingRoomTheme {
                IncomingCallContent(
                    callerName = callerName,
                    callType = callType,
                    onAccept = {
                        CoroutineScope(Dispatchers.IO).launch {
                            callRepository.answerCall(callId, "answer_sdp")
                        }
                        val mainIntent = Intent(this@IncomingCallActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra("callId", callId)
                            putExtra("targetUid", callerUid)
                            putExtra("partnerName", callerName)
                            putExtra("callType", callType)
                            putExtra("isCaller", false)
                        }
                        startActivity(mainIntent)
                        finish()
                    },
                    onDecline = {
                        CoroutineScope(Dispatchers.IO).launch {
                            callRepository.declineCall(callId)
                        }
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
fun IncomingCallContent(
    callerName: String,
    callType: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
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
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = callerName.take(2).uppercase(),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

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

        // Accept & Decline Action Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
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
