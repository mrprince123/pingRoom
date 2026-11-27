package com.example.pingroom.chat.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import com.example.pingroom.data.model.CallType
import com.example.pingroom.friends.ui.QrScannerDialog
import com.example.pingroom.profile.ui.UserProfileDetailDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.MessageStatus
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.friends.domain.FriendRequest
import com.example.pingroom.presence.data.UserPresence
import com.example.pingroom.ui.components.NavTab
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomLogoMark
import com.example.pingroom.ui.components.PingRoomBottomNav
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.ui.theme.OnlineGreen
import com.example.pingroom.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    viewModel: ChatViewModel,
    incomingRequests: List<FriendRequest> = emptyList(),
    friendRepository: FriendRepository? = null,
    currentUser: User? = null,
    onChatClick: (Chat) -> Unit,
    onStartNewChat: () -> Unit,
    onCreateGroup: () -> Unit,
    onOpenSettings: () -> Unit,
    onStatusTabClick: () -> Unit,
    onCallsTabClick: () -> Unit,
    onOpenProfile: () -> Unit = onOpenSettings
) {
    val chats by viewModel.filteredChats.collectAsState()
    val isLoadingChats by viewModel.isLoadingChats.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val themeController = LocalThemeController.current
    val scope = rememberCoroutineScope()

    val totalUnreadCount = chats.sumOf { it.unreadCounts[viewModel.currentUserId] ?: 0 }

    var selectedChatForActions by remember { mutableStateOf<Chat?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }

    if (showQrScanner) {
        QrScannerDialog(
            currentUser = currentUser ?: User(uid = viewModel.currentUserId, name = viewModel.currentUserName),
            friendRepository = friendRepository ?: com.example.pingroom.friends.data.FriendRepositoryImpl(),
            onDismiss = { showQrScanner = false },
            onFriendRequestSent = { showQrScanner = false }
        )
    }

    if (inspectedUser != null) {
        UserProfileDetailDialog(
            user = inspectedUser!!,
            currentUser = currentUser ?: User(uid = viewModel.currentUserId, name = viewModel.currentUserName),
            friendRepository = friendRepository ?: com.example.pingroom.friends.data.FriendRepositoryImpl(),
            onDismiss = { inspectedUser = null },
            onStartChat = { targetUser ->
                inspectedUser = null
                val targetChat = chats.firstOrNull { it.participants.contains(targetUser.uid) }
                if (targetChat != null) {
                    onChatClick(targetChat)
                } else {
                    onStartNewChat()
                }
            },
            onStartCall = { _, _ ->
                inspectedUser = null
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
                // Top Header Row with Title, Unread Counter Badge, and Action Icons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PingRoomLogoMark(size = 36.dp)
                        Text(
                            text = "Chats",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        // WhatsApp-style unread counter badge on top
                        if (totalUnreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .padding(horizontal = 9.dp, vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$totalUnreadCount",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // QR Scanner Button (Requirement 9)
                        IconButton(
                            onClick = { showQrScanner = true },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan QR Code",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Dark / Light Theme Toggle
                        IconButton(
                            onClick = { themeController.toggleTheme() },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Contrast,
                                contentDescription = "Toggle dark theme",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Profile Avatar
                        PingAvatar(
                            photoUrl = currentUser?.photoUrl,
                            displayName = viewModel.currentUserName,
                            size = 38.dp,
                            onClick = onOpenProfile
                        )
                    }
                }

                // Search Input Box - Visible on the Top at ALL TIMES (Requirement 6)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChanged(it) },
                        placeholder = { Text("Search chats or messages…", color = MaterialTheme.colorScheme.outline) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(9999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onStartNewChat,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BadgedBox(
                        badge = {
                            if (incomingRequests.isNotEmpty()) {
                                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                    Text("${incomingRequests.size}", color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddComment,
                            contentDescription = "New chat",
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "New chat",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        },
        bottomBar = {
            PingRoomBottomNav(
                currentTab = "chats",
                unreadChatCount = totalUnreadCount,
                onTabSelected = { tab ->
                    when (tab) {
                        NavTab.CHATS -> { /* Already here */ }
                        NavTab.CALLS -> onCallsTabClick()
                        NavTab.STATUS -> onStatusTabClick()
                        NavTab.SETTINGS -> onOpenSettings()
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
                    kotlinx.coroutines.delay(800)
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isLoadingChats) {
                PingRoomLoader(
                    modifier = Modifier.fillMaxSize(),
                    message = "Loading chats…"
                )
            } else LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            // Incoming Friend Requests Banner
            if (incomingRequests.isNotEmpty()) {
                item {
                    val firstRequest = incomingRequests.first()
                    var isProcessing by remember { mutableStateOf(false) }
                    val scope = rememberCoroutineScope()
                    val context = LocalContext.current

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onStartNewChat() }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Friend Request (${incomingRequests.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 15.sp
                                )
                                Text(
                                    text = "${firstRequest.senderName} wants to connect",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }

                            if (friendRepository != null && currentUser != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                isProcessing = true
                                                friendRepository.acceptFriendRequest(firstRequest, currentUser)
                                                isProcessing = false
                                                Toast.makeText(context, "Accepted ${firstRequest.senderName}!", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !isProcessing
                                    ) {
                                        if (isProcessing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                        else Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Accept",
                                            tint = CallAccept
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                isProcessing = true
                                                friendRepository.rejectFriendRequest(firstRequest.id)
                                                isProcessing = false
                                                Toast.makeText(context, "Declined request", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        enabled = !isProcessing
                                    ) {
                                        if (isProcessing) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                        else Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Decline",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Conversation List: Real chats
            if (chats.isNotEmpty()) {
                items(chats, key = { it.id }) { chat ->
                    val otherUid = chat.participants.firstOrNull { it != viewModel.currentUserId }.orEmpty()
                    val partnerName = chat.participantNames[otherUid]?.ifBlank { "User" } ?: "User"
                    M3ConversationCard(
                        chat = chat,
                        currentUserId = viewModel.currentUserId,
                        onClick = { onChatClick(chat) },
                        onLongClick = { selectedChatForActions = chat },
                        onAvatarClick = {
                            inspectedUser = User(uid = otherUid, name = partnerName)
                        }
                    )
                }
            } else {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Chat,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No active chats yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Start a chat with registered users or connect using Friend Codes.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onStartNewChat,
                                shape = RoundedCornerShape(20.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Find Users & Friends", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Bottom spacing for FAB
            item {
                Spacer(modifier = Modifier.height(72.dp))
            }
        }
        }

        // Long-press Actions Bottom Sheet
        selectedChatForActions?.let { targetChat ->
            ModalBottomSheet(
                onDismissRequest = { selectedChatForActions = null },
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                sheetState = rememberModalBottomSheetState()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val isPinned = targetChat.pinnedBy.contains(viewModel.currentUserId)
                    val isMuted = targetChat.mutedBy.contains(viewModel.currentUserId)
                    val isArchived = targetChat.archivedBy.contains(viewModel.currentUserId)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.togglePin(targetChat.id)
                                selectedChatForActions = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.PushPin, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isPinned) "Unpin Chat" else "Pin Chat", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.toggleMute(targetChat.id)
                                selectedChatForActions = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isMuted) "Unmute Notifications" else "Mute Notifications", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.toggleArchive(targetChat.id)
                                selectedChatForActions = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isArchived) "Unarchive Chat" else "Archive Chat", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
fun OnlineContactsRow(
    chats: List<Chat>,
    currentUserId: String,
    onChatClick: (Chat) -> Unit,
    onAvatarClick: (User) -> Unit = {}
) {
    if (chats.isEmpty()) {
        Text(
            text = "No active contacts online right now",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(vertical = 8.dp)
        )
    } else {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(chats) { chat ->
                val otherUid = chat.participants.firstOrNull { it != currentUserId }.orEmpty()
                val partnerName = if (chat.isGroup) {
                    chat.groupName ?: "Group"
                } else {
                    val resolvedName = chat.participantNames[otherUid]
                    if (!resolvedName.isNullOrBlank()) resolvedName else "PingRoom User"
                }
                val firstName = partnerName.split(" ").firstOrNull() ?: partnerName

                val photoUrl = chat.participantPhotos[otherUid]

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable { onChatClick(chat) }
                ) {
                    PingAvatar(
                        photoUrl = photoUrl,
                        displayName = firstName,
                        size = 56.dp,
                        showOnlineBadge = true,
                        isOnline = true,
                        onClick = {
                            onAvatarClick(User(uid = otherUid, name = partnerName, photoUrl = photoUrl.orEmpty()))
                        }
                    )
                    Text(
                        text = firstName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun M3ConversationCard(
    chat: Chat,
    currentUserId: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAvatarClick: () -> Unit = {}
) {
    val otherUid = chat.participants.firstOrNull { it != currentUserId }.orEmpty()
    val displayName = if (chat.isGroup) {
        chat.groupName ?: "Group"
    } else {
        val resolvedName = chat.participantNames[otherUid]
        if (!resolvedName.isNullOrBlank()) resolvedName else "PingRoom User"
    }

    val unreadCount = chat.unreadCounts[currentUserId] ?: 0
    val hasUnread = unreadCount > 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (hasUnread) {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                }
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 48.dp Avatar with Online Dot
            val otherPhoto = chat.participantPhotos[otherUid]
            PingAvatar(
                photoUrl = otherPhoto,
                displayName = displayName,
                size = 48.dp,
                showOnlineBadge = !chat.isGroup,
                isOnline = true,
                onClick = onAvatarClick
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Title & Snippet
            Column(modifier = Modifier.weight(1f)) {
                val lastMsgTime = chat.lastMessage?.timestamp ?: chat.updatedAt
                val lastMsgSender = chat.lastMessage?.senderId
                val lastMsgContent = chat.lastMessage?.content ?: ""

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (lastMsgTime > 0) DateUtils.formatTime(lastMsgTime) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(3.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (lastMsgSender == currentUserId) {
                            Icon(
                                imageVector = Icons.Default.DoneAll,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (lastMsgContent.isNotBlank()) lastMsgContent else "No messages yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (hasUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Numeric pill badge
                    if (hasUnread) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}


