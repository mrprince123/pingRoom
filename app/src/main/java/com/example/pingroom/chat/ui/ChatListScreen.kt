package com.example.pingroom.chat.ui

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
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
    onOpenProfile: () -> Unit = onOpenSettings,
    onOpenStarredMessages: () -> Unit = {}
) {
    val context = LocalContext.current
    val appPrefs = remember { com.example.pingroom.settings.data.AppPreferencesStore.get(context) }
    val securityState by appPrefs.security.collectAsState()
    val drafts by appPrefs.drafts.collectAsState()
    val allChats by viewModel.allChats.collectAsState()
    val chats by viewModel.filteredChats.collectAsState()
    val isLoadingChats by viewModel.isLoadingChats.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val themeController = LocalThemeController.current
    val scope = rememberCoroutineScope()

    val hiddenChats = remember(allChats, viewModel.currentUserId) {
        allChats.filter { it.hiddenBy.contains(viewModel.currentUserId) }
    }
    val archivedChats = remember(allChats, viewModel.currentUserId) {
        allChats.filter { it.archivedBy.contains(viewModel.currentUserId) && !it.hiddenBy.contains(viewModel.currentUserId) }
    }

    val totalUnreadCount = chats.sumOf { it.unreadCounts[viewModel.currentUserId] ?: 0 }

    var selectedChatForActions by remember { mutableStateOf<Chat?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showHiddenPinDialog by remember { mutableStateOf(false) }
    var showHiddenChatsDialog by remember { mutableStateOf(false) }
    var showArchivedDialog by remember { mutableStateOf(false) }
    var showMuteOptionsDialog by remember { mutableStateOf<Chat?>(null) }
    var pendingHideChatId by remember { mutableStateOf<String?>(null) }
    var pinInput by remember { mutableStateOf("") }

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
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onOpenStarredMessages,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Starred messages",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (hiddenChats.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    pinInput = ""
                                    showHiddenPinDialog = true
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VisibilityOff,
                                    contentDescription = "Hidden chats",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // QR Scanner Button (Requirement 9)
                        IconButton(
                            onClick = { showQrScanner = true },
                            modifier = Modifier.size(40.dp)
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
                            modifier = Modifier.size(40.dp)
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

            if (archivedChats.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                            .clickable { showArchivedDialog = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Archive, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text("Archived", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text("${archivedChats.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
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
                        draftText = drafts[chat.id],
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
                    val isHidden = targetChat.hiddenBy.contains(viewModel.currentUserId)
                    val isMarkedUnread = targetChat.markedUnreadBy.contains(viewModel.currentUserId)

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
                                if (isMuted) {
                                    viewModel.muteChatFor(targetChat.id, null)
                                    selectedChatForActions = null
                                } else {
                                    showMuteOptionsDialog = targetChat
                                    selectedChatForActions = null
                                }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.NotificationsOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isMuted) "Unmute Notifications" else "Mute Notifications…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.toggleMarkUnread(targetChat.id)
                                selectedChatForActions = null
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.MarkChatUnread, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isMarkedUnread) "Mark as read" else "Mark as unread", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedChatForActions = null
                                if (isHidden) {
                                    viewModel.toggleHideChat(targetChat.id)
                                } else if (securityState.hiddenChatsPin.length >= 4) {
                                    viewModel.toggleHideChat(targetChat.id)
                                    Toast.makeText(context, "Chat hidden · opens with your PIN", Toast.LENGTH_SHORT).show()
                                } else {
                                    pendingHideChatId = targetChat.id
                                    pinInput = ""
                                    showHiddenPinDialog = true
                                }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = if (isHidden) "Unhide Chat" else "Hide Chat (PIN)", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // Mute Duration Picker
        showMuteOptionsDialog?.let { muteChat ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showMuteOptionsDialog = null },
                title = { Text("Mute notifications") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("For 8 hours" to 8 * 3600_000L, "For 1 week" to 7 * 86400_000L, "Mute always" to -1L).forEach { (label, ms) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        viewModel.muteChatFor(muteChat.id, ms)
                                        showMuteOptionsDialog = null
                                    }
                                    .padding(10.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = { androidx.compose.material3.TextButton(onClick = { showMuteOptionsDialog = null }) { Text("Cancel") } }
            )
        }

        // Hidden Chats PIN Entry / Setup Dialog
        if (showHiddenPinDialog) {
            val isSettingPin = securityState.hiddenChatsPin.length < 4
            androidx.compose.material3.AlertDialog(
                onDismissRequest = {
                    showHiddenPinDialog = false
                    pendingHideChatId = null
                },
                title = { Text(if (isSettingPin) "Set Hidden Chats PIN" else "Enter your PIN") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            if (isSettingPin) "This PIN opens your hidden chats. Choose 4 to 6 digits you will remember."
                            else "Enter your PIN to view hidden chats."
                        )
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) pinInput = it },
                            placeholder = { Text("4-6 digits") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    Button(
                        enabled = pinInput.length in 4..6,
                        onClick = {
                            if (isSettingPin) {
                                appPrefs.updateSecurity { it.copy(hiddenChatsPin = pinInput) }
                                pendingHideChatId?.let { viewModel.toggleHideChat(it) }
                                pendingHideChatId = null
                                showHiddenPinDialog = false
                                Toast.makeText(context, "PIN saved · chat hidden", Toast.LENGTH_SHORT).show()
                            } else if (pinInput == securityState.hiddenChatsPin) {
                                showHiddenPinDialog = false
                                showHiddenChatsDialog = true
                            } else {
                                Toast.makeText(context, "That PIN isn't right.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) { Text(if (isSettingPin) "Save PIN" else "Unlock") }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        showHiddenPinDialog = false
                        pendingHideChatId = null
                    }) { Text("Cancel") }
                }
            )
        }

        if (showHiddenChatsDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showHiddenChatsDialog = false },
                title = { Text("Hidden Chats") },
                text = {
                    LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(hiddenChats, key = { it.id }) { hc ->
                            val oUid = hc.participants.firstOrNull { it != viewModel.currentUserId }.orEmpty()
                            val name = if (hc.isGroup) hc.groupName ?: "Group" else hc.participantNames[oUid] ?: "Chat"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHiddenChatsDialog = false
                                        onChatClick(hc)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                androidx.compose.material3.TextButton(onClick = { viewModel.toggleHideChat(hc.id) }) {
                                    Text("Unhide")
                                }
                            }
                        }
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { showHiddenChatsDialog = false }) { Text("Close") } }
            )
        }

        if (showArchivedDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showArchivedDialog = false },
                title = { Text("Archived Chats") },
                text = {
                    LazyColumn(modifier = Modifier.height(240.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(archivedChats, key = { it.id }) { ac ->
                            val oUid = ac.participants.firstOrNull { it != viewModel.currentUserId }.orEmpty()
                            val name = if (ac.isGroup) ac.groupName ?: "Group" else ac.participantNames[oUid] ?: "Chat"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showArchivedDialog = false
                                        onChatClick(ac)
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                androidx.compose.material3.TextButton(onClick = { viewModel.toggleArchive(ac.id) }) {
                                    Text("Unarchive")
                                }
                            }
                        }
                    }
                },
                confirmButton = { androidx.compose.material3.TextButton(onClick = { showArchivedDialog = false }) { Text("Close") } }
            )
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun M3ConversationCard(
    chat: Chat,
    currentUserId: String,
    draftText: String? = null,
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
    val isMarkedUnread = chat.markedUnreadBy.contains(currentUserId)
    val hasUnread = unreadCount > 0 || isMarkedUnread
    val isPinned = chat.pinnedBy.contains(currentUserId)
    val isMuted = chat.mutedBy.contains(currentUserId)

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
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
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
                            text = when {
                                !draftText.isNullOrBlank() -> "Draft: $draftText"
                                lastMsgContent.isNotBlank() -> lastMsgContent
                                else -> "No messages yet"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                !draftText.isNullOrBlank() -> MaterialTheme.colorScheme.error
                                hasUnread -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isMuted) {
                            Icon(Icons.Default.NotificationsOff, contentDescription = "Muted", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(14.dp))
                        }
                        if (isPinned) {
                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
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
                                    text = if (unreadCount > 0) unreadCount.toString() else " ",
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
}


