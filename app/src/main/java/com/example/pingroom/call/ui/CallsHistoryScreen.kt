package com.example.pingroom.call.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.call.data.CallRepository
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.example.pingroom.ui.components.NavTab
import com.example.pingroom.ui.components.PingRoomBottomNav
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CallsHistoryScreen(
    currentUserId: String,
    callRepository: CallRepository,
    onStartCall: (String, String, CallType) -> Unit,
    onNewCallClick: () -> Unit,
    onChatsTabClick: () -> Unit = {},
    onStatusTabClick: () -> Unit = {},
    onSettingsTabClick: () -> Unit = {}
) {
    val callHistoryState by produceState<List<CallSignaling>?>(null, currentUserId) {
        callRepository.getCallHistory(currentUserId).collect { value = it }
    }
    val callHistory = callHistoryState.orEmpty()
    val themeController = LocalThemeController.current
    val context = LocalContext.current
    var isRefreshing by remember { mutableStateOf(false) }
    var selectedCallForDeletion by remember { mutableStateOf<CallSignaling?>(null) }
    var showClearHistoryConfirmation by remember { mutableStateOf(false) }
    var isDeletingCall by remember { mutableStateOf(false) }
    var isClearingHistory by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (selectedCallForDeletion != null) {
        val selectedCall = selectedCallForDeletion!!
        val partnerName = if (selectedCall.callerUid == currentUserId) {
            selectedCall.receiverName.ifBlank { "Contact" }
        } else {
            selectedCall.callerName.ifBlank { "Contact" }
        }
        AlertDialog(
            onDismissRequest = { selectedCallForDeletion = null },
            title = { Text("Delete call from history?") },
            text = { Text("This will remove the call with $partnerName from your history.") },
            confirmButton = {
                TextButton(enabled = !isDeletingCall, onClick = {
                    scope.launch {
                        isDeletingCall = true
                        try {
                            callRepository.deleteCallHistoryItem(selectedCall.callId, currentUserId)
                                .onSuccess { android.widget.Toast.makeText(context, "Call deleted", android.widget.Toast.LENGTH_SHORT).show() }
                                .onFailure { error -> android.widget.Toast.makeText(context, error.message ?: "Could not delete call", android.widget.Toast.LENGTH_SHORT).show() }
                            selectedCallForDeletion = null
                        } finally {
                            isDeletingCall = false
                        }
                    }
                }) {
                    if (isDeletingCall) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedCallForDeletion = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearHistoryConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirmation = false },
            title = { Text("Clear call history?") },
            text = { Text("This removes all completed calls from your history. Active calls are kept.") },
            confirmButton = {
                TextButton(enabled = !isClearingHistory, onClick = {
                    scope.launch {
                        isClearingHistory = true
                        try {
                            callRepository.clearCallHistory(currentUserId)
                                .onSuccess { count -> android.widget.Toast.makeText(context, "$count calls deleted", android.widget.Toast.LENGTH_SHORT).show() }
                                .onFailure { error -> android.widget.Toast.makeText(context, error.message ?: "Could not clear history", android.widget.Toast.LENGTH_SHORT).show() }
                            showClearHistoryConfirmation = false
                        } finally {
                            isClearingHistory = false
                        }
                    }
                }) {
                    if (isClearingHistory) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Clear all", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirmation = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Calls",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (callHistory.isNotEmpty()) {
                            IconButton(onClick = { showClearHistoryConfirmation = true }, modifier = Modifier.size(44.dp)) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Clear call history",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        IconButton(onClick = { themeController.toggleTheme() }, modifier = Modifier.size(44.dp)) {
                            Icon(
                                imageVector = Icons.Default.Contrast,
                                contentDescription = "Toggle dark theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewCallClick,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.AddIcCall, contentDescription = "New Call", modifier = Modifier.size(22.dp))
                    Text("New call", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        bottomBar = {
            PingRoomBottomNav(
                currentTab = "calls",
                onTabSelected = { tab ->
                    when (tab) {
                        NavTab.CHATS -> onChatsTabClick()
                        NavTab.CALLS -> { /* Already here */ }
                        NavTab.STATUS -> onStatusTabClick()
                        NavTab.SETTINGS -> onSettingsTabClick()
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    isRefreshing = true
                    delay(800)
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (callHistoryState == null) {
                PingRoomLoader(Modifier.fillMaxSize(), "Loading call history…")
            } else LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            item {
                Text(
                    text = "RECENT CALLS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                )
            }

            if (callHistory.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 80.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "📞", fontSize = 44.sp)
                            Text(
                                text = "No recent calls",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap 'New call' below to connect with friends!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(callHistory) { call ->
                    val isOutgoing = call.callerUid == currentUserId
                    val partnerName = if (isOutgoing) call.receiverName.ifBlank { "Contact" } else call.callerName.ifBlank { "Contact" }
                    val partnerPhoto = if (isOutgoing) call.receiverPhotoUrl else call.callerPhotoUrl
                    val partnerId = if (isOutgoing) call.receiverUid else call.callerUid

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .combinedClickable(
                                onClick = { onStartCall(partnerId, partnerName, call.type) },
                                onLongClick = { selectedCallForDeletion = call }
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PingAvatar(
                                photoUrl = partnerPhoto,
                                displayName = partnerName,
                                size = 48.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = partnerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val statusIcon = when {
                                        call.status == CallSessionStatus.DECLINED -> Icons.AutoMirrored.Filled.CallMissed
                                        isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                    }
                                    val iconColor = when {
                                        call.status == CallSessionStatus.DECLINED -> CallDecline
                                        else -> CallAccept
                                    }
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = iconColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = DateUtils.formatTime(call.createdAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            IconButton(onClick = { onStartCall(partnerId, partnerName, call.type) }) {
                                Icon(
                                    imageVector = if (call.type == CallType.VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                    contentDescription = "Call",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
