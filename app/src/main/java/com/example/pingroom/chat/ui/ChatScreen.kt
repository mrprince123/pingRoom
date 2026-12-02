package com.example.pingroom.chat.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import coil.compose.SubcomposeAsyncImage
import com.example.pingroom.chat.data.AudioPlayerHelper
import com.example.pingroom.chat.data.VoiceRecorderHelper
import com.example.pingroom.chat.worker.ScheduledMessageWorker
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageStatus
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.presence.data.UserPresence
import com.example.pingroom.profile.ui.UserProfileDetailDialog
import com.example.pingroom.settings.data.AppPreferencesStore
import com.example.pingroom.settings.data.ChatFontOption
import com.example.pingroom.settings.data.ScheduledMessageItem
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.components.PingRoomLoadingOverlay
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.ui.theme.OnlineBlue
import com.example.pingroom.util.DateUtils
import com.example.pingroom.util.mediaImageModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    chat: Chat,
    viewModel: ChatViewModel,
    currentUser: User? = null,
    friendRepository: FriendRepository? = null,
    onNavigateBack: () -> Unit,
    onStartVoiceCall: (String, String) -> Unit,
    onStartVideoCall: (String, String) -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenMediaGallery: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appPrefs = remember { AppPreferencesStore.get(context) }
    val appearance by appPrefs.appearance.collectAsState()
    val drafts by appPrefs.drafts.collectAsState()
    val scheduledList by appPrefs.scheduledMessages.collectAsState()
    val allChats by viewModel.allChats.collectAsState()

    val messages by viewModel.messages.collectAsState()
    val isLoadingMessages by viewModel.isLoadingMessages.collectAsState()
    val isSendingMedia by viewModel.isSendingMedia.collectAsState()
    val isSendingText by viewModel.isSendingText.collectAsState()
    val partner by viewModel.chatPartner.collectAsState()
    val typingUsers by viewModel.typingUsers.collectAsState()
    val partnerPresence by viewModel.getUserPresence(partner?.uid.orEmpty()).collectAsState(initial = UserPresence())
    val themeController = LocalThemeController.current

    var inputText by remember(chat.id) { mutableStateOf(drafts[chat.id].orEmpty()) }
    var replyingToMessage by remember { mutableStateOf<Message?>(null) }
    var editingMessage by remember { mutableStateOf<Message?>(null) }
    var selectedMessageForMenu by remember { mutableStateOf<Message?>(null) }
    var forwardingMessage by remember { mutableStateOf<Message?>(null) }
    var viewOncePreviewMsg by remember { mutableStateOf<Message?>(null) }

    var showOptionsMenu by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showProfileDetail by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showScheduledListDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var sendNextImageAsViewOnce by remember { mutableStateOf(false) }

    // Search inside chat
    var showInChatSearch by remember { mutableStateOf(false) }
    var inChatQuery by remember { mutableStateOf("") }

    // Voice note recording
    val voiceRecorder = remember { VoiceRecorderHelper(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingAudioId by remember { mutableStateOf<String?>(null) }
    var audioSpeed by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingSeconds = 0
            while (true) {
                delay(1000)
                recordingSeconds++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            AudioPlayerHelper.stop()
        }
    }

    var currentWallpaper by remember(chat.id) {
        mutableStateOf(chat.wallpaper ?: currentUser?.preferences?.wallpaper ?: "DEFAULT")
    }

    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && !showInChatSearch) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val otherUid = chat.participants.firstOrNull { it != viewModel.currentUserId }.orEmpty()
    val partnerName = if (chat.isGroup) {
        chat.groupName.orEmpty().ifBlank { "Group" }
    } else {
        partner?.name.orEmpty().ifBlank {
            chat.participantNames[otherUid]?.ifBlank { otherUid } ?: otherUid.ifBlank { "User" }
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaMessage(
                chatId = chat.id,
                mediaUri = uri,
                type = MessageType.IMAGE,
                context = context,
                replyToId = replyingToMessage?.id,
                replyToSnippet = replyingToMessage?.content,
                viewOnce = sendNextImageAsViewOnce
            )
            sendNextImageAsViewOnce = false
            replyingToMessage = null
        }
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaMessage(
                chatId = chat.id,
                mediaUri = uri,
                type = MessageType.DOCUMENT,
                context = context,
                replyToId = replyingToMessage?.id,
                replyToSnippet = replyingToMessage?.content
            )
            replyingToMessage = null
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && voiceRecorder.startRecording()) {
            isRecordingVoice = true
        } else if (!granted) {
            Toast.makeText(context, "Microphone permission needed for voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("MissingPermission")
    fun sendCurrentDeviceLocation() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = runCatching {
            lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
        }.getOrNull()
        if (loc == null) {
            Toast.makeText(context, "Unable to read GPS location right now", Toast.LENGTH_SHORT).show()
            return
        }
        val label = runCatching {
            @Suppress("DEPRECATION")
            val addr = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)?.firstOrNull()
            listOfNotNull(addr?.featureName, addr?.locality, addr?.adminArea).joinToString(", ")
        }.getOrNull().orEmpty().ifBlank { "Shared location" }
        viewModel.sendLocationMessage(chat.id, loc.latitude, loc.longitude, label)
    }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val ok = (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) ||
            (grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true)
        if (ok) sendCurrentDeviceLocation()
        else Toast.makeText(context, "Location permission is needed to share your location.", Toast.LENGTH_SHORT).show()
    }

    val isOnline = partnerPresence.isOnline
    val isTyping = typingUsers.isNotEmpty()
    val pinnedMessages = remember(messages) { messages.filter { it.pinned } }
    var pinnedIdx by remember { mutableIntStateOf(0) }

    val matchingSearchIndices = remember(messages, inChatQuery) {
        if (inChatQuery.isBlank()) emptyList()
        else messages.mapIndexedNotNull { index, msg ->
            if (msg.content.contains(inChatQuery, ignoreCase = true)) index else null
        }
    }
    var searchMatchPos by remember { mutableIntStateOf(0) }

    if (showProfileDetail) {
        val targetUser = partner ?: User(uid = otherUid, name = partnerName)
        UserProfileDetailDialog(
            user = targetUser,
            currentUser = currentUser ?: User(uid = viewModel.currentUserId, name = viewModel.currentUserName),
            friendRepository = friendRepository ?: com.example.pingroom.friends.data.FriendRepositoryImpl(),
            onDismiss = { showProfileDetail = false },
            onStartChat = { showProfileDetail = false },
            onStartCall = { u, type ->
                showProfileDetail = false
                if (type == CallType.VIDEO) onStartVideoCall(u.uid, u.name)
                else onStartVoiceCall(u.uid, u.name)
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
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (chat.isGroup) onOpenGroupInfo(chat.id)
                                else showProfileDetail = true
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onNavigateBack, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to chats")
                        }

                        val partnerPhoto = partner?.photoUrl?.ifBlank { chat.participantPhotos[otherUid] } ?: chat.participantPhotos[otherUid]
                        PingAvatar(
                            photoUrl = partnerPhoto,
                            displayName = partnerName,
                            size = 40.dp,
                            showOnlineBadge = true,
                            isOnline = isOnline
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = partnerName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val statusText = when {
                                isTyping -> "typing…"
                                chat.isGroup -> "${chat.participants.size} members"
                                isOnline -> "Online"
                                partnerPresence.lastSeen > 0L && (partner?.preferences?.lastSeenVisibility != "NOBODY") ->
                                    DateUtils.formatLastSeen(partnerPresence.lastSeen)
                                else -> "Offline"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isTyping) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isTyping || isOnline) OnlineBlue else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        val targetUid = if (chat.isGroup) "" else otherUid
                        if (!chat.isGroup && targetUid.isNotBlank()) {
                            IconButton(onClick = { onStartVideoCall(targetUid, partnerName) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Videocam, contentDescription = "Start video call")
                            }
                            IconButton(onClick = { onStartVoiceCall(targetUid, partnerName) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Call, contentDescription = "Start audio call")
                            }
                        }

                        IconButton(onClick = { themeController.toggleTheme() }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.Contrast, contentDescription = "Toggle theme", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        IconButton(onClick = { showOptionsMenu = true }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Search in this chat") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    showInChatSearch = !showInChatSearch
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Media, docs and links") },
                                leadingIcon = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    onOpenMediaGallery(partnerName)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Scheduled messages (${scheduledList.count { it.chatId == chat.id }})") },
                                leadingIcon = { Icon(Icons.Default.ScheduleSend, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    showScheduledListDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Disappearing Messages") },
                                leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    showDisappearingDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Wallpaper") },
                                leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    showWallpaperDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export chat (.txt)") },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = {
                                    showOptionsMenu = false
                                    exportChatAsText(context, partnerName, messages)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear chat", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                onClick = {
                                    showOptionsMenu = false
                                    showClearConfirm = true
                                }
                            )
                        }
                    }
                }

                // In-chat Search Bar
                AnimatedVisibility(visible = showInChatSearch) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = inChatQuery,
                            onValueChange = {
                                inChatQuery = it
                                searchMatchPos = 0
                            },
                            placeholder = { Text("Search messages…") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (matchingSearchIndices.isNotEmpty()) {
                            TextButton(onClick = {
                                val target = matchingSearchIndices[searchMatchPos % matchingSearchIndices.size]
                                searchMatchPos++
                                scope.launch { listState.animateScrollToItem(target) }
                            }) {
                                Text("${(searchMatchPos % matchingSearchIndices.size) + 1}/${matchingSearchIndices.size}")
                            }
                        }
                        IconButton(onClick = {
                            showInChatSearch = false
                            inChatQuery = ""
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close search")
                        }
                    }
                }

                // Pinned Messages Banner (up to 3 pinned messages)
                if (pinnedMessages.isNotEmpty()) {
                    val currentPin = pinnedMessages[pinnedIdx % pinnedMessages.size]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                            .clickable {
                                val idx = messages.indexOfFirst { it.id == currentPin.id }
                                if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                                pinnedIdx++
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = currentPin.content,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (pinnedMessages.size > 1) {
                            Text("${(pinnedIdx % pinnedMessages.size) + 1}/${pinnedMessages.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Editing or Reply Banner
                editingMessage?.let { editMsg ->
                    ComposerBanner(
                        title = "Editing message",
                        snippet = editMsg.content,
                        onCancel = {
                            editingMessage = null
                            inputText = ""
                        }
                    )
                } ?: replyingToMessage?.let { replyMsg ->
                    ComposerBanner(
                        title = "Replying to ${if (replyMsg.senderId == viewModel.currentUserId) "yourself" else replyMsg.senderName}",
                        snippet = replyMsg.content,
                        onCancel = { replyingToMessage = null }
                    )
                }

                if (showEmojiPicker) {
                    val emojis = listOf(
                        "😀", "😂", "🤣", "😍", "🥰", "😎", "🥳", "🤔",
                        "👍", "👏", "🙌", "🔥", "✨", "💯", "❤️", "💖",
                        "🎉", "🚀", "💬", "👀", "🙏", "🥺", "😢", "😴"
                    )
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(emojis) { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 24.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        inputText += emoji
                                        appPrefs.saveDraft(chat.id, inputText)
                                        viewModel.onUserTyping(chat.id)
                                    }
                                    .padding(4.dp)
                            )
                        }
                    }
                }

                if (isRecordingVoice) {
                    // Active Voice Recording Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9999.dp))
                            .background(MaterialTheme.colorScheme.errorContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = {
                            voiceRecorder.stopAndDiscard()
                            isRecordingVoice = false
                        }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Text(
                            text = "● Recording ${String.format("%02d:%02d", recordingSeconds / 60, recordingSeconds % 60)}",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = {
                            val res = voiceRecorder.stopAndGetFile()
                            isRecordingVoice = false
                            if (res != null) {
                                viewModel.sendVoiceMessage(
                                    chatId = chat.id,
                                    audioFile = res.first,
                                    durationSec = res.second,
                                    context = context,
                                    replyToId = replyingToMessage?.id,
                                    replyToSnippet = replyingToMessage?.content
                                )
                                replyingToMessage = null
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send voice", tint = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            enabled = !isSendingMedia,
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(9999.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(9999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                                .padding(horizontal = 12.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = inputText,
                                onValueChange = {
                                    inputText = it
                                    appPrefs.saveDraft(chat.id, it)
                                    viewModel.onUserTyping(chat.id)
                                },
                                placeholder = {
                                    Text("Message $partnerName…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = false,
                                maxLines = 4,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                                )
                            )

                            IconButton(onClick = { showEmojiPicker = !showEmojiPicker }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Mood, contentDescription = "Emoji", tint = if (showEmojiPicker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (inputText.isNotBlank() && editingMessage == null) {
                                IconButton(onClick = { showScheduleDialog = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.ScheduleSend, contentDescription = "Send later", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        // Send Text OR Start Voice Recording
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .clickable(enabled = !isSendingText) {
                                    if (inputText.isNotBlank()) {
                                        val textToSend = inputText.trim()
                                        val editTarget = editingMessage
                                        if (editTarget != null) {
                                            viewModel.editMessage(chat.id, editTarget.id, textToSend) { ok, err ->
                                                if (!ok) Toast.makeText(context, err ?: "Cannot edit", Toast.LENGTH_SHORT).show()
                                            }
                                            editingMessage = null
                                        } else {
                                            viewModel.sendTextMessage(
                                                chatId = chat.id,
                                                text = textToSend,
                                                replyToId = replyingToMessage?.id,
                                                replyToSnippet = replyingToMessage?.content
                                            )
                                            replyingToMessage = null
                                        }
                                        inputText = ""
                                        appPrefs.saveDraft(chat.id, "")
                                    } else {
                                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                        if (hasMic) {
                                            if (voiceRecorder.startRecording()) isRecordingVoice = true
                                        } else {
                                            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSendingText) {
                                CircularProgressIndicator(Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = if (inputText.isNotBlank()) Icons.AutoMirrored.Filled.Send else Icons.Default.Mic,
                                    contentDescription = if (inputText.isNotBlank()) "Send" else "Record voice note",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        val wallpaperBrush = when (currentWallpaper) {
            "OCEAN" -> Brush.verticalGradient(listOf(Color(0xFF071927), Color(0xFF0F2B48), Color(0xFF0A1B2A)))
            "AZURE" -> Brush.verticalGradient(listOf(Color(0xFF0B1E36), Color(0xFF103A60), Color(0xFF071526)))
            "CHARCOAL" -> Brush.verticalGradient(listOf(Color(0xFF18181B), Color(0xFF27272A), Color(0xFF121215)))
            "EMERALD" -> Brush.verticalGradient(listOf(Color(0xFF081C15), Color(0xFF1B4332), Color(0xFF0D281E)))
            else -> Brush.verticalGradient(listOf(Color(appearance.preset.bgHex), Color(appearance.preset.bgHex)))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(wallpaperBrush)
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isLoadingMessages) {
                    PingRoomLoader(Modifier.fillMaxSize(), "Loading messages…")
                } else LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (chat.disappearingDuration != null && chat.disappearingDuration > 0) {
                        item {
                            val durationText = when (chat.disappearingDuration) {
                                86400000L -> "24 hours"
                                604800000L -> "7 days"
                                7776000000L -> "90 days"
                                else -> "selected duration"
                            }
                            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "⏱️ Messages expire in $durationText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { message ->
                        val isHighlighted = inChatQuery.isNotBlank() && message.content.contains(inChatQuery, ignoreCase = true)
                        StitchMessageBubble(
                            message = message,
                            isFromMe = message.senderId == viewModel.currentUserId,
                            currentUserId = viewModel.currentUserId,
                            isGroup = chat.isGroup,
                            isHighlighted = isHighlighted,
                            cornerDp = appearance.bubbleCornerDp,
                            textScale = appearance.textScale,
                            chatFont = appearance.chatFont,
                            gradientBubbles = appearance.gradientBubbles,
                            outStartColor = Color(appearance.preset.outBubbleHex),
                            outEndColor = Color(appearance.preset.outBubbleEndHex),
                            inColor = Color(appearance.preset.inBubbleHex),
                            isPlayingAudio = playingAudioId == message.id,
                            audioSpeed = audioSpeed,
                            onPlayAudio = {
                                val started = AudioPlayerHelper.playOrToggle(context, message.id, message.content, audioSpeed) {
                                    playingAudioId = null
                                }
                                playingAudioId = if (started) message.id else null
                            },
                            onCycleAudioSpeed = {
                                audioSpeed = when (audioSpeed) {
                                    1.0f -> 1.5f
                                    1.5f -> 2.0f
                                    else -> 1.0f
                                }
                                AudioPlayerHelper.setSpeed(audioSpeed)
                            },
                            onVotePoll = { optIndex ->
                                viewModel.votePoll(chat.id, message.id, optIndex, message.pollMultiSelect)
                            },
                            onOpenViewOnce = {
                                if (!message.viewedBy.contains(viewModel.currentUserId)) {
                                    viewOncePreviewMsg = message
                                    viewModel.markViewOnceOpened(chat.id, message.id)
                                } else {
                                    Toast.makeText(context, "View once photo already opened", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onOpenLocation = { lat, lng, label ->
                                val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(label)})")
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                            },
                            onLongClick = { selectedMessageForMenu = message }
                        )
                    }
                }
                PingRoomLoadingOverlay(isSendingMedia, "Uploading attachment…")
            }
        }

        // Attachment Picker Sheet (Photo, View Once, Document, Poll, Location)
        if (showAttachSheet) {
            ModalBottomSheet(onDismissRequest = { showAttachSheet = false }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Share in chat", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    AttachRow(Icons.Default.PhotoLibrary, "Photo", "Send a compressed image") {
                        sendNextImageAsViewOnce = false
                        showAttachSheet = false
                        mediaPickerLauncher.launch("image/*")
                    }
                    AttachRow(Icons.Default.VisibilityOff, "View-once photo", "Disappears after recipient opens it once") {
                        sendNextImageAsViewOnce = true
                        showAttachSheet = false
                        mediaPickerLauncher.launch("image/*")
                    }
                    AttachRow(Icons.Default.Description, "Document / PDF", "Share a file up to 5 MB") {
                        showAttachSheet = false
                        docPickerLauncher.launch(arrayOf("application/pdf", "*/*"))
                    }
                    AttachRow(Icons.Default.Poll, "Create poll", "Ask a question with live votes") {
                        showAttachSheet = false
                        showPollDialog = true
                    }
                    AttachRow(Icons.Default.LocationOn, "Share current location", "Send your GPS coordinates & address") {
                        showAttachSheet = false
                        val hasLoc = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (hasLoc) sendCurrentDeviceLocation()
                        else locationPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                }
            }
        }

        // Poll Creator Dialog
        if (showPollDialog) {
            PollCreatorDialog(
                onDismiss = { showPollDialog = false },
                onCreate = { q, opts, multi ->
                    viewModel.sendPollMessage(chat.id, q, opts, multi)
                    showPollDialog = false
                }
            )
        }

        // Schedule Message Dialog (Send Later)
        if (showScheduleDialog) {
            AlertDialog(
                onDismissRequest = { showScheduleDialog = false },
                title = { Text("Send later") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Schedule \"${inputText.trim()}\" to send automatically:")
                        listOf("In 5 minutes" to 5 * 60_000L, "In 1 hour" to 3600_000L, "In 8 hours" to 8 * 3600_000L).forEach { (label, delayMs) ->
                            OutlinedButton(
                                onClick = {
                                    val item = ScheduledMessageItem(
                                        id = UUID.randomUUID().toString(),
                                        chatId = chat.id,
                                        chatTitle = partnerName,
                                        senderId = viewModel.currentUserId,
                                        senderName = viewModel.currentUserName,
                                        text = inputText.trim(),
                                        scheduledAt = System.currentTimeMillis() + delayMs
                                    )
                                    ScheduledMessageWorker.schedule(context, item)
                                    inputText = ""
                                    appPrefs.saveDraft(chat.id, "")
                                    showScheduleDialog = false
                                    Toast.makeText(context, "Scheduled ($label)", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(label)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("Cancel") } }
            )
        }

        if (showScheduledListDialog) {
            val chatSched = scheduledList.filter { it.chatId == chat.id }
            AlertDialog(
                onDismissRequest = { showScheduledListDialog = false },
                title = { Text("Scheduled messages") },
                text = {
                    if (chatSched.isEmpty()) {
                        Text("No scheduled messages in this chat.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            chatSched.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.text, maxLines = 2, fontWeight = FontWeight.Medium)
                                        Text(DateUtils.formatChatListTimestamp(item.scheduledAt), style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { ScheduledMessageWorker.cancel(context, item.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showScheduledListDialog = false }) { Text("Done") } }
            )
        }

        // View-Once Fullscreen Viewer
        viewOncePreviewMsg?.let { msg ->
            Dialog(onDismissRequest = { viewOncePreviewMsg = null }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("View once photo", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    SubcomposeAsyncImage(
                        model = mediaImageModel(msg.content),
                        contentDescription = "View once",
                        modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(12.dp))
                    )
                    Button(onClick = { viewOncePreviewMsg = null }) {
                        Text("Close")
                    }
                }
            }
        }

        // Forward Message Dialog
        forwardingMessage?.let { src ->
            AlertDialog(
                onDismissRequest = { forwardingMessage = null },
                title = { Text("Forward message to") },
                text = {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        items(allChats) { target ->
                            val oUid = target.participants.firstOrNull { it != viewModel.currentUserId }.orEmpty()
                            val title = if (target.isGroup) target.groupName ?: "Group" else target.participantNames[oUid] ?: "Chat"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.forwardMessage(target.id, src) {
                                            Toast.makeText(context, "Forwarded to $title", Toast.LENGTH_SHORT).show()
                                        }
                                        forwardingMessage = null
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PingAvatar(photoUrl = target.participantPhotos[oUid], displayName = title, size = 36.dp)
                                Spacer(Modifier.width(12.dp))
                                Text(title, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { TextButton(onClick = { forwardingMessage = null }) { Text("Cancel") } }
            )
        }

        if (showClearConfirm) {
            AlertDialog(
                onDismissRequest = { showClearConfirm = false },
                title = { Text("Clear this chat?") },
                text = { Text("Messages will be removed from your view only.") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.clearChatForMe(chat.id) {
                            Toast.makeText(context, "Cleared $it messages", Toast.LENGTH_SHORT).show()
                        }
                        showClearConfirm = false
                    }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } }
            )
        }

        if (showDisappearingDialog) {
            val options = listOf("Off" to 0L, "24 Hours" to 86400000L, "7 Days" to 604800000L, "90 Days" to 7776000000L)
            AlertDialog(
                onDismissRequest = { showDisappearingDialog = false },
                title = { Text("Disappearing Messages") },
                text = {
                    Column {
                        options.forEach { (label, duration) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.setDisappearingDuration(chat.id, if (duration == 0L) null else duration)
                                        showDisappearingDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = (chat.disappearingDuration ?: 0L) == duration,
                                    onClick = {
                                        viewModel.setDisappearingDuration(chat.id, if (duration == 0L) null else duration)
                                        showDisappearingDialog = false
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(label)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showDisappearingDialog = false }) { Text("Done") } }
            )
        }

        if (showWallpaperDialog) {
            val wallpapers = listOf("DEFAULT", "OCEAN", "AZURE", "CHARCOAL", "EMERALD")
            AlertDialog(
                onDismissRequest = { showWallpaperDialog = false },
                title = { Text("Chat Wallpaper") },
                text = {
                    Column {
                        wallpapers.forEach { wp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentWallpaper = wp
                                        viewModel.setChatWallpaper(chat.id, wp)
                                        showWallpaperDialog = false
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = currentWallpaper == wp,
                                    onClick = {
                                        currentWallpaper = wp
                                        viewModel.setChatWallpaper(chat.id, wp)
                                        showWallpaperDialog = false
                                    }
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(wp)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showWallpaperDialog = false }) { Text("Close") } }
            )
        }

        selectedMessageForMenu?.let { message ->
            val canEdit = message.senderId == viewModel.currentUserId &&
                message.type == MessageType.TEXT &&
                !message.deletedForEveryone &&
                (System.currentTimeMillis() - message.timestamp <= 15 * 60_000L)
            MessageActionBottomSheet(
                message = message,
                currentUserId = viewModel.currentUserId,
                canEdit = canEdit,
                onDismiss = { selectedMessageForMenu = null },
                onReply = {
                    replyingToMessage = message
                    selectedMessageForMenu = null
                },
                onEdit = {
                    editingMessage = message
                    inputText = message.content
                    selectedMessageForMenu = null
                },
                onPin = {
                    viewModel.togglePinMessage(chat.id, message.id) { _, err ->
                        if (err != null) Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                    }
                    selectedMessageForMenu = null
                },
                onStar = {
                    viewModel.toggleStarMessage(chat.id, message.id)
                    selectedMessageForMenu = null
                },
                onForward = {
                    forwardingMessage = message
                    selectedMessageForMenu = null
                },
                onCopy = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Message", message.content))
                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                    selectedMessageForMenu = null
                },
                onReact = { emoji ->
                    viewModel.addReaction(chat.id, message.id, emoji)
                    selectedMessageForMenu = null
                },
                onDeleteForMe = {
                    viewModel.deleteForMe(chat.id, message.id)
                    selectedMessageForMenu = null
                },
                onDeleteForEveryone = {
                    viewModel.deleteForEveryone(chat.id, message.id) { success, err ->
                        if (!success) Toast.makeText(context, err ?: "Cannot delete for everyone", Toast.LENGTH_SHORT).show()
                    }
                    selectedMessageForMenu = null
                }
            )
        }
    }
}

@Composable
private fun ComposerBanner(title: String, snippet: String, onCancel: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.width(4.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(snippet, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Cancel", modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun AttachRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PollCreatorDialog(
    onDismiss: () -> Unit,
    onCreate: (question: String, options: List<String>, multiSelect: Boolean) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var multiSelect by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create poll") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Ask a question") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { options[idx] = it },
                        label = { Text("Option ${idx + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 5) {
                    TextButton(onClick = { options.add("") }) { Text("+ Add option") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Allow several answers", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = multiSelect, onCheckedChange = { multiSelect = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = question.isNotBlank() && options.count { it.isNotBlank() } >= 2,
                onClick = { onCreate(question.trim(), options.map { it.trim() }.filter { it.isNotBlank() }, multiSelect) }
            ) { Text("Send poll") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StitchMessageBubble(
    message: Message,
    isFromMe: Boolean,
    currentUserId: String = "",
    isGroup: Boolean,
    isHighlighted: Boolean = false,
    cornerDp: Int = 18,
    textScale: Float = 1.0f,
    chatFont: ChatFontOption = ChatFontOption.DEFAULT,
    gradientBubbles: Boolean = true,
    outStartColor: Color = MaterialTheme.colorScheme.primary,
    outEndColor: Color = MaterialTheme.colorScheme.primaryContainer,
    inColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    isPlayingAudio: Boolean = false,
    audioSpeed: Float = 1.0f,
    onPlayAudio: () -> Unit = {},
    onCycleAudioSpeed: () -> Unit = {},
    onVotePoll: (Int) -> Unit = {},
    onOpenViewOnce: () -> Unit = {},
    onOpenLocation: (Double, Double, String) -> Unit = { _, _, _ -> },
    onLongClick: () -> Unit
) {
    val alignment = if (isFromMe) Alignment.End else Alignment.Start
    val bubbleShape = if (isFromMe) {
        RoundedCornerShape(topStart = cornerDp.dp, topEnd = 4.dp, bottomEnd = cornerDp.dp, bottomStart = cornerDp.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = cornerDp.dp, bottomEnd = cornerDp.dp, bottomStart = cornerDp.dp)
    }

    val bubbleModifier = if (isFromMe && gradientBubbles) {
        Modifier.background(Brush.linearGradient(listOf(outStartColor, outEndColor)))
    } else {
        Modifier.background(if (isFromMe) outStartColor else inColor)
    }

    val contentColor = Color.White
    val fontFamily = when (chatFont) {
        ChatFontOption.DEFAULT -> FontFamily.Default
        ChatFontOption.ROUNDED -> FontFamily.SansSerif
        ChatFontOption.SERIF -> FontFamily.Serif
        ChatFontOption.MONOSPACE -> FontFamily.Monospace
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 304.dp)
                .clip(bubbleShape)
                .then(bubbleModifier)
                .then(if (isHighlighted) Modifier.border(2.dp, Color.Yellow, bubbleShape) else Modifier)
                .combinedClickable(onClick = {}, onLongClick = onLongClick)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (message.forwarded) {
                    Text("↪ Forwarded", style = MaterialTheme.typography.labelSmall, color = contentColor.copy(alpha = 0.7f))
                }
                if (isGroup && !isFromMe && message.senderName.isNotBlank()) {
                    Text(message.senderName, style = MaterialTheme.typography.labelSmall, color = OnlineBlue, fontWeight = FontWeight.Bold)
                }

                if (!message.replyToSnippet.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.22f))
                            .padding(8.dp)
                    ) {
                        Text(message.replyToSnippet, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.85f), maxLines = 2)
                    }
                }

                when (message.type) {
                    MessageType.TEXT -> {
                        Text(
                            text = message.content,
                            fontSize = (15 * textScale).sp,
                            fontFamily = fontFamily,
                            color = contentColor
                        )
                    }
                    MessageType.IMAGE -> {
                        if (message.viewOnce) {
                            val opened = message.viewedBy.contains(currentUserId)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.25f))
                                    .clickable(enabled = !opened) { onOpenViewOnce() }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = contentColor)
                                Text(
                                    text = if (opened) "Opened" else "View once photo · Tap to view",
                                    color = contentColor,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            val imageModel = remember(message.content) { mediaImageModel(message.content) }
                            SubcomposeAsyncImage(
                                model = imageModel,
                                contentDescription = "Image attachment",
                                modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp)),
                                loading = { PingRoomLoader(Modifier.fillMaxSize(), "Loading image…") },
                                error = { Text("Image unavailable", modifier = Modifier.padding(16.dp), color = contentColor) }
                            )
                        }
                    }
                    MessageType.AUDIO -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(onClick = onPlayAudio, modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.25f))) {
                                Icon(if (isPlayingAudio) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "Play", tint = contentColor)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Voice message", color = contentColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("${message.mediaDurationSec}s", color = contentColor.copy(alpha = 0.75f), fontSize = 11.sp)
                            }
                            Text(
                                text = "${audioSpeed}x",
                                color = contentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.25f))
                                    .clickable { onCycleAudioSpeed() }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    MessageType.POLL -> {
                        val totalVotes = message.pollVotes.values.sumOf { it.size }.coerceAtLeast(1)
                        Text(message.pollQuestion ?: message.content, color = contentColor, fontWeight = FontWeight.Bold)
                        message.pollOptions.forEachIndexed { idx, opt ->
                            val voters = message.pollVotes[idx.toString()].orEmpty()
                            val isSelected = voters.contains(currentUserId)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.Black.copy(alpha = 0.2f))
                                    .clickable { onVotePoll(idx) }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = isSelected, onCheckedChange = { onVotePoll(idx) }, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(opt, color = contentColor, modifier = Modifier.weight(1f))
                                    Text("${voters.size}", color = contentColor.copy(alpha = 0.8f), fontSize = 12.sp)
                                }
                                LinearProgressIndicator(
                                    progress = { voters.size.toFloat() / totalVotes.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                    MessageType.LOCATION -> {
                        val lat = message.locationLat ?: 0.0
                        val lng = message.locationLng ?: 0.0
                        val label = message.locationLabel ?: message.content
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black.copy(alpha = 0.22f))
                                .clickable { onOpenLocation(lat, lng, label) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = contentColor)
                            Column {
                                Text(label, color = contentColor, fontWeight = FontWeight.SemiBold)
                                Text("Tap to open in Maps", color = contentColor.copy(alpha = 0.75f), fontSize = 11.sp)
                            }
                        }
                    }
                    MessageType.CALL_LOG -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(if (message.callType == "VIDEO") Icons.Default.Videocam else Icons.Default.Call, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
                            Text(message.content, color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    MessageType.DOCUMENT -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = contentColor)
                            Text("Document (${message.mediaSize / 1024} KB)", color = contentColor, fontWeight = FontWeight.Medium)
                        }
                    }
                    else -> {
                        Text(message.content, color = contentColor)
                    }
                }
            }
        }

        // Reaction Pills
        if (message.reactions.isNotEmpty()) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 2.dp)) {
                grouped.forEach { (emoji, count) ->
                    Text(
                        text = if (count > 1) "$emoji $count" else emoji,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            if (message.starredBy.contains(currentUserId)) {
                Icon(Icons.Default.Star, contentDescription = "Starred", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
            }
            if (message.pinned) {
                Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(12.dp))
            }
            if (message.editedAt != null) {
                Text("Edited ·", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (message.expiresAt != null && message.expiresAt > 0) {
                Icon(Icons.Default.Timer, contentDescription = "Expiring", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(12.dp))
            }
            Text(DateUtils.formatTime(message.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (isFromMe) {
                val tickIcon = if (message.status == MessageStatus.READ) Icons.Default.DoneAll else Icons.Default.Done
                val tickTint = if (message.status == MessageStatus.READ) OnlineBlue else MaterialTheme.colorScheme.outline
                Icon(tickIcon, contentDescription = message.status.name, tint = tickTint, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble(partnerName: String) {
    val infiniteTransition = rememberInfiniteTransition(label = "typing")
    val dotAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "dotAlpha"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.clip(RoundedCornerShape(9999.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = dotAlpha)))
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = (dotAlpha + 0.3f).coerceAtMost(1f))))
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = (dotAlpha + 0.6f).coerceAtMost(1f))))
        }
        Text("$partnerName is typing…", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionBottomSheet(
    message: Message,
    currentUserId: String,
    canEdit: Boolean,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onPin: () -> Unit,
    onStar: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onReact: (String) -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        sheetState = rememberModalBottomSheetState()
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 28.sp,
                        modifier = Modifier.clip(CircleShape).clickable { onReact(emoji) }.padding(6.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            SheetMenuRow(Icons.AutoMirrored.Filled.Reply, "Reply", onReply)
            if (canEdit) SheetMenuRow(Icons.Default.Edit, "Edit", onEdit)
            SheetMenuRow(Icons.Default.PushPin, if (message.pinned) "Unpin" else "Pin", onPin)
            SheetMenuRow(if (message.starredBy.contains(currentUserId)) Icons.Default.Star else Icons.Default.StarBorder, if (message.starredBy.contains(currentUserId)) "Remove star" else "Star message", onStar)
            SheetMenuRow(Icons.AutoMirrored.Filled.Forward, "Forward", onForward)
            SheetMenuRow(Icons.Default.ContentCopy, "Copy", onCopy)
            SheetMenuRow(Icons.Default.Delete, "Delete for me", onDeleteForMe, isDestructive = true)
            if (message.senderId == currentUserId) {
                SheetMenuRow(Icons.Default.Delete, "Delete for everyone", onDeleteForEveryone, isDestructive = true)
            }
        }
    }
}

@Composable
private fun SheetMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
}

private fun exportChatAsText(context: Context, partnerName: String, messages: List<Message>) {
    val sb = StringBuilder("PingRoom chat with $partnerName\n\n")
    messages.forEach { m ->
        sb.append("[${DateUtils.formatChatListTimestamp(m.timestamp)}] ${m.senderName}: ${m.content}\n")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Chat with $partnerName")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
    }
    context.startActivity(Intent.createChooser(intent, "Export chat"))
}
