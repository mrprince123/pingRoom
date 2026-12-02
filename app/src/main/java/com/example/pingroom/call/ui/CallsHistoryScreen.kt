package com.example.pingroom.call.ui

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.clip
import com.example.pingroom.contacts.data.ContactsRepositoryImpl
import com.example.pingroom.data.model.User
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.pingroom.call.data.CallRepository
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.example.pingroom.ui.components.NavTab
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomBottomNav
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.util.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CallHistoryFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    VIDEO("Video"),
    VOICE("Voice")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CallsHistoryScreen(
    currentUserId: String,
    callRepository: CallRepository,
    onStartCall: (String, String, CallType) -> Unit,
    onNewCallClick: () -> Unit,
    onOpenCallInfo: (String) -> Unit = {},
    onOpenCallSettings: () -> Unit = {},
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
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(CallHistoryFilter.ALL) }
    var showAddFavDialog by remember { mutableStateOf(false) }
    var favouriteContacts by remember { mutableStateOf(loadCallFavourites(context)) }
    val scope = rememberCoroutineScope()

    val filteredHistory = remember(callHistory, searchQuery, activeFilter, currentUserId) {
        callHistory.filter { call ->
            val isOutgoing = call.callerUid == currentUserId
            val partnerName = if (isOutgoing) call.receiverName else call.callerName
            val matchesQuery = searchQuery.isBlank() || partnerName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                CallHistoryFilter.ALL -> true
                CallHistoryFilter.MISSED -> call.status == CallSessionStatus.MISSED || call.status == CallSessionStatus.DECLINED
                CallHistoryFilter.INCOMING -> !isOutgoing
                CallHistoryFilter.OUTGOING -> isOutgoing
                CallHistoryFilter.VIDEO -> call.type == CallType.VIDEO
                CallHistoryFilter.VOICE -> call.type == CallType.AUDIO
            }
            matchesQuery && matchesFilter
        }
    }

    val totalMinutes = remember(callHistory) {
        callHistory.sumOf { it.durationSeconds } / 60L
    }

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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = {
                            searchVisible = !searchVisible
                            if (!searchVisible) searchQuery = ""
                        }, modifier = Modifier.size(40.dp)) {
                            Icon(if (searchVisible) Icons.Default.Close else Icons.Default.Search, contentDescription = "Search calls")
                        }
                        if (callHistory.isNotEmpty()) {
                            IconButton(onClick = {
                                exportCallHistoryCsv(context, currentUserId, callHistory)
                            }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Download, contentDescription = "Export CSV")
                            }
                            IconButton(onClick = { showClearHistoryConfirmation = true }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Clear call history", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        IconButton(onClick = onOpenCallSettings, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Settings, contentDescription = "Call settings")
                        }
                        IconButton(onClick = { themeController.toggleTheme() }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Contrast, contentDescription = "Toggle dark theme", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (searchVisible) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search calls by name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CallHistoryFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) }
                        )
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
                        NavTab.CALLS -> { }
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
                // Velvet Call Favourites Row
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "FAVOURITES",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                letterSpacing = 1.2.sp
                            )
                            TextButton(onClick = { showAddFavDialog = true }) {
                                Text("Add favourite")
                            }
                        }
                        if (favouriteContacts.isEmpty()) {
                            Text(
                                text = "People you add here are one tap away on the Calls tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                favouriteContacts.forEach { fav ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                            .combinedClickable(
                                                onClick = { onStartCall(fav.uid, fav.name, CallType.VIDEO) },
                                                onLongClick = {
                                                    favouriteContacts = favouriteContacts.filterNot { it.uid == fav.uid }
                                                    saveCallFavourites(context, favouriteContacts)
                                                }
                                            )
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        PingAvatar(photoUrl = fav.photoUrl, displayName = fav.name, size = 44.dp)
                                        Text(fav.name.substringBefore(" "), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                if (callHistory.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${callHistory.size} calls", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Text("$totalMinutes call minutes", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                item {
                    Text(
                        text = "RECENT CALLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }

                if (filteredHistory.isEmpty()) {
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
                                    text = if (callHistory.isEmpty()) "No recent calls" else "No calls match these filters",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (callHistory.isEmpty()) "Tap 'New call' below to connect with friends!" else "Try another filter or search query.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(filteredHistory, key = { it.callId }) { call ->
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
                                    onClick = { onOpenCallInfo(call.callId) },
                                    onLongClick = { selectedCallForDeletion = call }
                                )
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PingAvatar(photoUrl = partnerPhoto, displayName = partnerName, size = 48.dp)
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
                                        val isMissedOrDeclined = call.status == CallSessionStatus.DECLINED || call.status == CallSessionStatus.MISSED
                                        val statusIcon = when {
                                            isMissedOrDeclined -> Icons.AutoMirrored.Filled.CallMissed
                                            isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                            else -> Icons.AutoMirrored.Filled.CallReceived
                                        }
                                        val iconColor = if (isMissedOrDeclined) CallDecline else CallAccept
                                        Icon(imageVector = statusIcon, contentDescription = null, tint = iconColor, modifier = Modifier.size(16.dp))
                                        val meta = buildString {
                                            append(DateUtils.formatTime(call.createdAt))
                                            if (call.durationSeconds > 0) append(" · ${formatDuration(call.durationSeconds)}")
                                            else if (call.status == CallSessionStatus.MISSED) append(" · Missed")
                                            else if (call.status == CallSessionStatus.DECLINED) append(" · Declined")
                                        }
                                        Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                IconButton(onClick = { onOpenCallInfo(call.callId) }) {
                                    Icon(Icons.Default.Info, contentDescription = "Call info", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }

                                IconButton(onClick = { onStartCall(partnerId, partnerName, call.type) }) {
                                    Icon(
                                        imageVector = if (call.type == CallType.VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                        contentDescription = "Call back",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    if (showAddFavDialog) {
        val contactsRepo = remember { ContactsRepositoryImpl() }
        val allUsers by contactsRepo.getAllRegisteredUsers().collectAsState(initial = emptyList())
        val candidates = allUsers.filter { it.uid != currentUserId && favouriteContacts.none { f -> f.uid == it.uid } }
        AlertDialog(
            onDismissRequest = { showAddFavDialog = false },
            title = { Text("Add favourite") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No additional contacts available.")
                } else {
                    LazyColumn(modifier = Modifier.height(240.dp)) {
                        items(candidates, key = { it.uid }) { user: User ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        favouriteContacts = favouriteContacts + CallFavourite(user.uid, user.name.ifBlank { "Contact" }, user.photoUrl)
                                        saveCallFavourites(context, favouriteContacts)
                                        showAddFavDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PingAvatar(photoUrl = user.photoUrl, displayName = user.name, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(user.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAddFavDialog = false }) { Text("Close") } }
        )
    }
}

private data class CallFavourite(val uid: String, val name: String, val photoUrl: String)

private fun loadCallFavourites(context: android.content.Context): List<CallFavourite> {
    val raw = context.getSharedPreferences("pingroom_call_prefs", android.content.Context.MODE_PRIVATE)
        .getString("call_favourites", "[]") ?: "[]"
    return runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            CallFavourite(o.getString("uid"), o.getString("name"), o.optString("photoUrl", ""))
        }
    }.getOrDefault(emptyList())
}

private fun saveCallFavourites(context: android.content.Context, list: List<CallFavourite>) {
    val arr = JSONArray()
    list.forEach { f ->
        arr.put(JSONObject().apply {
            put("uid", f.uid)
            put("name", f.name)
            put("photoUrl", f.photoUrl)
        })
    }
    context.getSharedPreferences("pingroom_call_prefs", android.content.Context.MODE_PRIVATE)
        .edit()
        .putString("call_favourites", arr.toString())
        .apply()
}

private fun exportCallHistoryCsv(
    context: android.content.Context,
    currentUserId: String,
    calls: List<CallSignaling>
) {
    runCatching {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder("callId,direction,partner,type,status,durationSec,avgBitrateKbps,rttMs,packetLossPct,resolution,codec,createdAt\n")
        calls.forEach { c ->
            val isOutgoing = c.callerUid == currentUserId
            val partner = (if (isOutgoing) c.receiverName else c.callerName).replace(",", " ")
            sb.append("${c.callId},${if (isOutgoing) "OUTGOING" else "INCOMING"},$partner,${c.type.name},${c.status.name},${c.durationSeconds},${c.avgBitrateKbps},${c.rttMs},${c.packetLossPct},${c.resolution},${c.codec},${sdf.format(Date(c.createdAt))}\n")
        }
        val file = File(context.cacheDir, "pingroom_call_history.csv")
        file.writeText(sb.toString())
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_SUBJECT, "PingRoom Call History")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export call history"))
    }.onFailure {
        android.widget.Toast.makeText(context, "Could not export CSV", android.widget.Toast.LENGTH_SHORT).show()
    }
}
