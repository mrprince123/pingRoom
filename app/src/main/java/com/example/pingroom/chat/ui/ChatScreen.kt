package com.example.pingroom.chat.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageStatus
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.presence.data.UserPresence
import com.example.pingroom.profile.ui.UserProfileDetailDialog
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.components.PingRoomLoadingOverlay
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.graphics.Brush
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.ui.theme.OnlineBlue
import com.example.pingroom.ui.theme.OnlineGreen
import com.example.pingroom.util.DateUtils
import com.example.pingroom.util.mediaImageModel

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
    onOpenGroupInfo: (String) -> Unit
) {
    val context = LocalContext.current
    val messages by viewModel.messages.collectAsState()
    val isLoadingMessages by viewModel.isLoadingMessages.collectAsState()
    val isSendingMedia by viewModel.isSendingMedia.collectAsState()
    val isSendingText by viewModel.isSendingText.collectAsState()
    val partner by viewModel.chatPartner.collectAsState()
    val typingUsers by viewModel.typingUsers.collectAsState()
    val partnerPresence by viewModel.getUserPresence(partner?.uid.orEmpty()).collectAsState(initial = UserPresence())
    val themeController = LocalThemeController.current

    var inputText by remember { mutableStateOf("") }
    var replyingToMessage by remember { mutableStateOf<Message?>(null) }
    var selectedMessageForMenu by remember { mutableStateOf<Message?>(null) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showWallpaperDialog by remember { mutableStateOf(false) }
    var showProfileDetail by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var currentWallpaper by remember(chat.id) {
        mutableStateOf(chat.wallpaper ?: currentUser?.preferences?.wallpaper ?: "DEFAULT")
    }

    val listState = rememberLazyListState()

    // Auto-scroll on new message
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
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
                replyToSnippet = replyingToMessage?.content
            )
            replyingToMessage = null
        }
    }

    val isOnline = partnerPresence.isOnline
    val isTyping = typingUsers.isNotEmpty()

    if (showProfileDetail) {
        val targetUser = partner ?: User(
            uid = otherUid,
            name = partnerName
        )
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
            // Contextual Chat Header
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to chats",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // 40.dp partner avatar with online badge
                        val partnerPhoto = partner?.photoUrl?.ifBlank { chat.participantPhotos[otherUid] } ?: chat.participantPhotos[otherUid]
                        PingAvatar(
                            photoUrl = partnerPhoto,
                            displayName = partnerName,
                            size = 40.dp,
                            showOnlineBadge = true,
                            isOnline = isOnline,
                            onClick = {
                                if (!chat.isGroup) {
                                    showProfileDetail = true
                                }
                            }
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (!chat.isGroup) {
                                        showProfileDetail = true
                                    }
                                }
                        ) {
                            Text(
                                text = partnerName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )

                            val statusText = when {
                                isTyping -> "typing…"
                                chat.isGroup -> "${chat.participants.size} members"
                                isOnline -> "Online"
                                partnerPresence.lastSeen > 0L -> DateUtils.formatLastSeen(partnerPresence.lastSeen)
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

                    // Header Action Buttons
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val targetUid = if (chat.isGroup) "" else otherUid
                        if (!chat.isGroup && targetUid.isNotBlank()) {
                            IconButton(onClick = { onStartVideoCall(targetUid, partnerName) }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Videocam,
                                    contentDescription = "Start video call",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(onClick = { onStartVoiceCall(targetUid, partnerName) }, modifier = Modifier.size(40.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Call,
                                    contentDescription = "Start audio call",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(onClick = { themeController.toggleTheme() }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Default.Contrast,
                                contentDescription = "Toggle dark theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        IconButton(onClick = { showOptionsMenu = true }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "Options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        DropdownMenu(
                            expanded = showOptionsMenu,
                            onDismissRequest = { showOptionsMenu = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            DropdownMenuItem(
                                text = { Text("Disappearing Messages", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showOptionsMenu = false
                                    showDisappearingDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Wallpaper", color = MaterialTheme.colorScheme.onSurface) },
                                leadingIcon = { Icon(Icons.Default.Wallpaper, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = {
                                    showOptionsMenu = false
                                    showWallpaperDialog = true
                                }
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            // Reply Preview + Composer Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Reply Preview Bar
                replyingToMessage?.let { replyMsg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(32.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Replying to ${if (replyMsg.senderId == viewModel.currentUserId) "yourself" else replyMsg.senderName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = replyMsg.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        IconButton(onClick = { replyingToMessage = null }, modifier = Modifier.size(32.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cancel reply",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Emoji Picker Row
                if (showEmojiPicker) {
                    val emojis = listOf(
                        "😀", "😂", "🤣", "😍", "🥰", "😎", "🥳", "🤔",
                        "👍", "👏", "🙌", "🔥", "✨", "💯", "❤️", "💖",
                        "🎉", "🚀", "💬", "👀", "🙏", "🥺", "😢", "😴"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(emojis) { emoji ->
                                Text(
                                    text = emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            inputText += emoji
                                            viewModel.onUserTyping(chat.id)
                                        }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                }

                // Composer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        enabled = !isSendingMedia,
                        onClick = { mediaPickerLauncher.launch("image/*") },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = "Add attachment",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Rounded pill input container
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9999.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(9999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = {
                                inputText = it
                                viewModel.onUserTyping(chat.id)
                            },
                            placeholder = {
                                Text(
                                    "Message $partnerName…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.outline
                                )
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

                        IconButton(
                            onClick = { showEmojiPicker = !showEmojiPicker },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mood,
                                contentDescription = "Insert emoji",
                                tint = if (showEmojiPicker) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Circular send button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(enabled = inputText.isNotBlank() && !isSendingText) {
                                if (inputText.isNotBlank()) {
                                    val textToSend = inputText.trim()
                                    viewModel.sendTextMessage(
                                        chatId = chat.id,
                                        text = textToSend,
                                        replyToId = replyingToMessage?.id,
                                        replyToSnippet = replyingToMessage?.content
                                    )
                                    inputText = ""
                                    replyingToMessage = null
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSendingText) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send message",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        val wallpaperBrush = when (currentWallpaper) {
            "OCEAN" -> Brush.verticalGradient(
                colors = listOf(Color(0xFF071927), Color(0xFF0F2B48), Color(0xFF0A1B2A))
            )
            "AZURE" -> Brush.verticalGradient(
                colors = listOf(Color(0xFF0B1E36), Color(0xFF103A60), Color(0xFF071526))
            )
            "CHARCOAL" -> Brush.verticalGradient(
                colors = listOf(Color(0xFF18181B), Color(0xFF27272A), Color(0xFF121215))
            )
            "EMERALD" -> Brush.verticalGradient(
                colors = listOf(Color(0xFF081C15), Color(0xFF1B4332), Color(0xFF0D281E))
            )
            else -> null
        }

        val canvasModifier = if (wallpaperBrush != null) {
            Modifier.fillMaxSize().padding(padding).background(wallpaperBrush)
        } else {
            Modifier.fillMaxSize().padding(padding).background(MaterialTheme.colorScheme.surface)
        }

        Column(
            modifier = canvasModifier
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isLoadingMessages) {
                    PingRoomLoader(
                        modifier = Modifier.fillMaxSize(),
                        message = "Loading messages…"
                    )
                } else LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Today Date Divider
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Disappearing banner if active
                if (chat.disappearingDuration != null && chat.disappearingDuration > 0) {
                    item {
                        val durationText = when (chat.disappearingDuration) {
                            86400000L -> "24 hours"
                            604800000L -> "7 days"
                            7776000000L -> "90 days"
                            else -> "selected duration"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "⏱️ Messages expire in $durationText. Client-side cleanup is best-effort (Spark Plan).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Messages
                items(messages, key = { it.id }) { message ->
                    StitchMessageBubble(
                        message = message,
                        isFromMe = message.senderId == viewModel.currentUserId,
                        isGroup = chat.isGroup,
                        onLongClick = { selectedMessageForMenu = message }
                    )
                }
            }
                PingRoomLoadingOverlay(isSendingMedia, "Sending image…")
            }
        }

        // Options Dialogs
        if (showDisappearingDialog) {
            val options = listOf(
                "Off" to 0L,
                "24 Hours" to 86400000L,
                "7 Days" to 604800000L,
                "90 Days" to 7776000000L
            )
            AlertDialog(
                onDismissRequest = { showDisappearingDialog = false },
                title = { Text("Disappearing Messages", color = MaterialTheme.colorScheme.onSurface) },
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
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(label, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showDisappearingDialog = false }) {
                        Text("Done", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        if (showWallpaperDialog) {
            val wallpapers = listOf("DEFAULT", "OCEAN", "AZURE", "CHARCOAL", "EMERALD")
            AlertDialog(
                onDismissRequest = { showWallpaperDialog = false },
                title = { Text("Chat Wallpaper", color = MaterialTheme.colorScheme.onSurface) },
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
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(wp, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showWallpaperDialog = false }) {
                        Text("Close", color = MaterialTheme.colorScheme.primary)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }

        // Long Press Context Menu Bottom Sheet
        selectedMessageForMenu?.let { message ->
            MessageActionBottomSheet(
                message = message,
                currentUserId = viewModel.currentUserId,
                onDismiss = { selectedMessageForMenu = null },
                onReply = {
                    replyingToMessage = message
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
                        if (!success) {
                            Toast.makeText(context, err ?: "Cannot delete for everyone", Toast.LENGTH_SHORT).show()
                        }
                    }
                    selectedMessageForMenu = null
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StitchMessageBubble(
    message: Message,
    isFromMe: Boolean,
    isGroup: Boolean,
    onLongClick: () -> Unit
) {
    val alignment = if (isFromMe) Alignment.End else Alignment.Start

    // Asymmetric corners matching Stitch HTML:
    // Received: rounded-xl rounded-tl-sm (topStart=4dp, topEnd=20dp, bottomEnd=20dp, bottomStart=20dp)
    // Sent: rounded-xl rounded-tr-sm (topStart=20dp, topEnd=4dp, bottomEnd=20dp, bottomStart=20dp)
    val bubbleShape = if (isFromMe) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 4.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)
    }

    val bubbleBg = if (isFromMe) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    val contentColor = if (isFromMe) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalAlignment = alignment
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(bubbleShape)
                .background(bubbleBg)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongClick
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isGroup && !isFromMe && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!message.replyToSnippet.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isFromMe) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.15f)
                                else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                            )
                            .padding(8.dp)
                    ) {
                        Text(
                            text = message.replyToSnippet,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.85f),
                            maxLines = 2
                        )
                    }
                }

                when (message.type) {
                    MessageType.TEXT -> {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor
                        )
                    }
                    MessageType.IMAGE -> {
                        val imageModel = remember(message.content) { mediaImageModel(message.content) }
                        SubcomposeAsyncImage(
                            model = imageModel,
                            contentDescription = "Image attachment",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            loading = {
                                PingRoomLoader(Modifier.fillMaxSize(), "Loading image…")
                            },
                            error = {
                                Text(
                                    "Image unavailable",
                                    modifier = Modifier.padding(16.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        )
                    }
                    else -> {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor
                        )
                    }
                }
            }
        }

        // Metadata row below bubble (Timestamp + checkmarks)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            if (message.expiresAt != null && message.expiresAt > 0) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Expiring",
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(12.dp)
                )
            }

            Text(
                text = DateUtils.formatTime(message.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isFromMe) {
                val tickIcon = if (message.status == MessageStatus.READ) Icons.Default.DoneAll else Icons.Default.Done
                val tickTint = if (message.status == MessageStatus.READ) OnlineBlue else MaterialTheme.colorScheme.outline
                Icon(
                    imageVector = tickIcon,
                    contentDescription = message.status.name,
                    tint = tickTint,
                    modifier = Modifier.size(16.dp)
                )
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
        animationSpec = infiniteRepeatable(
            animation = tween(600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(9999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = dotAlpha)))
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = (dotAlpha + 0.3f).coerceAtMost(1f))))
            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline.copy(alpha = (dotAlpha + 0.6f).coerceAtMost(1f))))
        }
        Text(
            text = "$partnerName is typing…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionBottomSheet(
    message: Message,
    currentUserId: String,
    onDismiss: () -> Unit,
    onReply: () -> Unit,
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
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Reaction strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { emoji ->
                    Text(
                        text = emoji,
                        fontSize = 28.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onReact(emoji) }
                            .padding(6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onReply() }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(16.dp))
                Text("Reply", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCopy() }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(16.dp))
                Text("Copy", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDeleteForMe() }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.width(16.dp))
                Text("Delete for me", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }

            if (message.senderId == currentUserId) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDeleteForEveryone() }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(16.dp))
                    Text("Delete for everyone", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
