package com.example.pingroom.contacts.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pingroom.contacts.data.ContactsRepository
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.friends.ui.AddFriendByCodeDialog
import com.example.pingroom.friends.ui.FriendRequestItem
import com.example.pingroom.friends.ui.MyFriendCodeDialog
import com.example.pingroom.friends.ui.QrScannerDialog
import com.example.pingroom.profile.ui.UserProfileDetailDialog
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.ui.theme.OnlineGreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    currentUserId: String,
    currentUser: User?,
    contactsRepository: ContactsRepository,
    friendRepository: FriendRepository,
    onNavigateBack: () -> Unit,
    onStartChatWithUser: (User) -> Unit,
    onStartCallWithUser: (User, CallType) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allUsersState by produceState<List<User>?>(null, contactsRepository) {
        contactsRepository.getAllRegisteredUsers().collect { value = it }
    }
    val allUsers = allUsersState.orEmpty()
    val incomingRequests by friendRepository.getIncomingFriendRequests(currentUserId).collectAsState(initial = emptyList())
    val outgoingRequests by friendRepository.getOutgoingFriendRequests(currentUserId).collectAsState(initial = emptyList())
    val friendsList by friendRepository.getFriends(currentUserId).collectAsState(initial = emptyList())

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showMyCodeDialog by remember { mutableStateOf(false) }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var processingRequestFor by remember { mutableStateOf<String?>(null) }

    val currentUid = currentUserId.ifBlank { currentUser?.uid.orEmpty() }.ifBlank {
        try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty() } catch (_: Exception) { "" }
    }
    val currentEmail = currentUser?.email.orEmpty().ifBlank {
        try { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty() } catch (_: Exception) { "" }
    }

    val filteredUsers = allUsers.filter { user ->
        user.uid != currentUid &&
        (currentEmail.isBlank() || !user.email.equals(currentEmail, ignoreCase = true)) &&
        (searchQuery.isBlank() ||
         user.name.contains(searchQuery, ignoreCase = true) ||
         user.email.contains(searchQuery, ignoreCase = true) ||
         user.friendCode.contains(searchQuery, ignoreCase = true))
    }

    if (showQrScanner && currentUser != null) {
        QrScannerDialog(
            currentUser = currentUser,
            friendRepository = friendRepository,
            onDismiss = { showQrScanner = false },
            onFriendRequestSent = { showQrScanner = false }
        )
    }

    if (inspectedUser != null && currentUser != null) {
        UserProfileDetailDialog(
            user = inspectedUser!!,
            currentUser = currentUser,
            friendRepository = friendRepository,
            onDismiss = { inspectedUser = null },
            onStartChat = { targetUser ->
                inspectedUser = null
                onStartChatWithUser(targetUser)
            },
            onStartCall = { targetUser, type ->
                inspectedUser = null
                onStartCallWithUser(targetUser, type)
            }
        )
    }

    if (showMyCodeDialog && currentUser != null) {
        MyFriendCodeDialog(
            user = currentUser,
            onDismiss = { showMyCodeDialog = false }
        )
    }

    if (showAddFriendDialog && currentUser != null) {
        AddFriendByCodeDialog(
            currentUser = currentUser,
            friendRepository = friendRepository,
            onDismiss = { showAddFriendDialog = false },
            onRequestSent = { showAddFriendDialog = false }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Contacts & Friends",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${filteredUsers.size} users available",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showQrScanner = true }) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Scan QR Code",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showAddFriendDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = "Add by Code",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showMyCodeDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.QrCode,
                            contentDescription = "My Code & QR",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tabs: Friends vs All Users vs Requests
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        color = MaterialTheme.colorScheme.primary,
                        height = 3.dp
                    )
                }
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Text(
                            "Friends (${friendsList.size})",
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedTabIndex == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Text(
                            "All Users (${filteredUsers.size})",
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedTabIndex == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
                Tab(
                    selected = selectedTabIndex == 2,
                    onClick = { selectedTabIndex = 2 },
                    text = {
                        BadgedBox(
                            badge = {
                                if (incomingRequests.isNotEmpty()) {
                                    Badge(containerColor = MaterialTheme.colorScheme.primary) {
                                        Text("${incomingRequests.size}", color = MaterialTheme.colorScheme.onPrimary)
                                    }
                                }
                            }
                        ) {
                            Text(
                                "Requests",
                                fontWeight = FontWeight.SemiBold,
                                color = if (selectedTabIndex == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    scope.launch {
                        isRefreshing = true
                        kotlinx.coroutines.delay(800)
                        isRefreshing = false
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                if (selectedTabIndex == 0) {
                // Friends Tab
                if (friendsList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp)
                            )
                            Text(
                                text = "No friends connected yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Switch to 'All Users' to send a friend request, or use the QR scanner above to add contacts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(friendsList, key = { it.friendUid }) { friend ->
                            val matchedUser = allUsers.firstOrNull { it.uid == friend.friendUid }
                                ?: User(uid = friend.friendUid, name = friend.name, email = friend.email, friendCode = friend.friendCode)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { inspectedUser = matchedUser }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = friend.name.take(1).uppercase().ifBlank { "U" },
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = friend.name.ifBlank { "User" },
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (friend.friendCode.isNotBlank()) friend.friendCode else friend.email,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onStartCallWithUser(matchedUser, CallType.AUDIO) }) {
                                        Icon(Icons.Default.Call, contentDescription = "Audio Call", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onStartCallWithUser(matchedUser, CallType.VIDEO) }) {
                                        Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onStartChatWithUser(matchedUser) }) {
                                        Icon(Icons.Default.Chat, contentDescription = "Chat", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(start = 78.dp)
                            )
                        }
                    }
                }
            } else if (selectedTabIndex == 1) {
                Column(modifier = Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by name, email, or code...", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    )

                    if (allUsersState == null) {
                        PingRoomLoader(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            message = "Loading users…"
                        )
                    } else LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                    ) {
                    items(filteredUsers, key = { it.uid }) { contact ->
                        val isBlocked = currentUser?.blockedUsers?.contains(contact.uid) == true
                        val isFriend = friendsList.any { it.friendUid == contact.uid }
                        val isOutgoingPending = outgoingRequests.any { it.receiverId == contact.uid }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { inspectedUser = contact }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Avatar
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable { inspectedUser = contact }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = contact.initials,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                }

                                if (contact.online) {
                                    Box(
                                        modifier = Modifier
                                            .size(13.dp)
                                            .clip(CircleShape)
                                            .background(OnlineGreen)
                                            .align(Alignment.BottomEnd)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = contact.name.ifBlank { "User" },
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (contact.friendCode.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = contact.friendCode,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.secondaryContainer, shape = CircleShape)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isFriend) {
                                        Text(
                                            text = "Friend",
                                            color = MaterialTheme.colorScheme.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    } else if (isOutgoingPending) {
                                        Text(
                                            text = "Request Sent",
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                                    }
                                    Text(
                                        text = if (isBlocked) "Blocked" else contact.about,
                                        color = if (isBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        maxLines = 1
                                    )
                                }
                            }

                            // Action buttons
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (!isFriend && !isOutgoingPending && currentUser != null) {
                                    IconButton(
                                        enabled = processingRequestFor == null,
                                        onClick = {
                                            scope.launch {
                                                processingRequestFor = contact.uid
                                                try {
                                                    val res = friendRepository.sendFriendRequest(currentUser, contact.uid)
                                                    res.onSuccess {
                                                        Toast.makeText(context, "Friend request sent to ${contact.name}!", Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(context, err.message ?: "Failed to send request", Toast.LENGTH_SHORT).show()
                                                    }
                                                } finally {
                                                    processingRequestFor = null
                                                }
                                            }
                                        }
                                    ) {
                                        if (processingRequestFor == contact.uid) {
                                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Send Friend Request", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                                IconButton(onClick = { onStartCallWithUser(contact, CallType.AUDIO) }) {
                                    Icon(imageVector = Icons.Default.Call, contentDescription = "Call", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onStartCallWithUser(contact, CallType.VIDEO) }) {
                                    Icon(imageVector = Icons.Default.Videocam, contentDescription = "Video", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onStartChatWithUser(contact) }) {
                                    Icon(imageVector = Icons.Default.Chat, contentDescription = "Chat", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                            modifier = Modifier.padding(start = 78.dp)
                        )
                    }
                    }
                }
            } else {
                // Incoming Friend Requests Tab
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    if (incomingRequests.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No pending friend requests",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    } else {
                        items(incomingRequests, key = { it.id }) { req ->
                            if (currentUser != null) {
                                FriendRequestItem(
                                    request = req,
                                    currentUser = currentUser,
                                    friendRepository = friendRepository,
                                    onProcessed = {}
                                )
                                Spacer(modifier = Modifier.size(10.dp))
                            }
                        }
                    }
                }
            }
            }
        }
    }
}
