package com.example.pingroom.call.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pingroom.call.data.CallRepository
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallInfoScreen(
    callId: String,
    currentUserId: String,
    callRepository: CallRepository,
    onNavigateBack: () -> Unit,
    onCallBack: (targetUid: String, partnerName: String, callType: CallType) -> Unit,
    onOpenChat: (targetUid: String) -> Unit
) {
    var call by remember { mutableStateOf<CallSignaling?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(callId) {
        call = callRepository.getCallById(callId)
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Call info") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (call != null) {
                        IconButton(onClick = {
                            scope.launch {
                                callRepository.deleteCallHistoryItem(callId, currentUserId)
                                onNavigateBack()
                            }
                        }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            PingRoomLoader(Modifier.fillMaxSize().padding(padding), "Loading call info…")
        } else {
            val c = call
            if (c == null) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Text("Call details unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                val isOutgoing = c.callerUid == currentUserId
                val partnerUid = if (isOutgoing) c.receiverUid else c.callerUid
                val partnerName = if (isOutgoing) c.receiverName.ifBlank { "Contact" } else c.callerName.ifBlank { "Contact" }
                val partnerPhoto = if (isOutgoing) c.receiverPhotoUrl else c.callerPhotoUrl
                val statusLabel = when (c.status) {
                    CallSessionStatus.DECLINED -> "Call declined"
                    CallSessionStatus.MISSED -> if (isOutgoing) "No answer" else "Missed call"
                    else -> if (c.durationSeconds > 0) "Connected · ${formatDuration(c.durationSeconds)}" else "Call cancelled"
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Partner Header Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PingAvatar(photoUrl = partnerPhoto, displayName = partnerName, size = 76.dp)
                        Text(partnerName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${if (isOutgoing) "Outgoing" else "Incoming"} ${if (c.type == CallType.VIDEO) "Video" else "Voice"} Call",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (c.status == CallSessionStatus.DECLINED || c.status == CallSessionStatus.MISSED) CallDecline else CallAccept
                        )

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onCallBack(partnerUid, partnerName, CallType.AUDIO) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = CallAccept)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Voice")
                            }
                            Button(
                                onClick = { onCallBack(partnerUid, partnerName, CallType.VIDEO) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Video")
                            }
                            OutlinedButton(
                                onClick = { onOpenChat(partnerUid) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chat")
                            }
                        }
                    }

                    // Session Details
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Session Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        InfoRow("Time", DateUtils.formatChatListTimestamp(c.createdAt))
                        InfoRow("Duration", formatDuration(c.durationSeconds))
                        InfoRow("Call ID", c.callId.take(16))
                    }

                    // Call Quality Numbers (Velvet feature)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Call Quality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (c.avgBitrateKbps <= 0 && c.rttMs <= 0 && c.resolution.isBlank()) {
                            Text(
                                "No quality telemetry recorded for this call.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            InfoRow("Average bitrate", "${c.avgBitrateKbps} kbps")
                            InfoRow("Delay (round trip)", "${c.rttMs} ms")
                            InfoRow("Packet loss", String.format("%.2f%%", c.packetLossPct))
                            if (c.resolution.isNotBlank()) {
                                InfoRow("Resolution & FPS", "${c.resolution} @ ${c.fps} fps")
                            }
                            if (c.codec.isNotBlank()) {
                                InfoRow("Codec", c.codec)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
}

internal fun formatDuration(seconds: Long): String {
    if (seconds <= 0L) return "0s"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return when {
        h > 0 -> String.format("%dh %02dm %02ds", h, m, s)
        m > 0 -> String.format("%dm %02ds", m, s)
        else -> "${s}s"
    }
}
