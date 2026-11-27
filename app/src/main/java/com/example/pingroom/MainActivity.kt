package com.example.pingroom

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pingroom.notification.PingNotificationManager
import com.example.pingroom.auth.data.AuthRepositoryImpl
import com.example.pingroom.auth.domain.AuthEvent
import com.example.pingroom.auth.domain.AuthState
import com.example.pingroom.auth.ui.AuthViewModel
import com.example.pingroom.auth.ui.ForgotPasswordScreen
import com.example.pingroom.auth.ui.LoginScreen
import com.example.pingroom.auth.ui.RegisterScreen
import com.example.pingroom.auth.ui.VerifyEmailScreen
import com.example.pingroom.call.data.CallRepositoryImpl
import com.example.pingroom.call.ui.CallScreen
import com.example.pingroom.call.ui.CallsHistoryScreen
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.example.pingroom.chat.ui.ChatListScreen
import com.example.pingroom.chat.ui.ChatScreen
import com.example.pingroom.chat.ui.ChatViewModel
import com.example.pingroom.contacts.data.ContactsRepositoryImpl
import com.example.pingroom.contacts.ui.ContactsScreen
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.StatusStory
import com.example.pingroom.data.model.User
import com.example.pingroom.group.ui.CreateGroupScreen
import com.example.pingroom.group.ui.GroupInfoScreen
import com.example.pingroom.profile.ui.ProfileScreen
import com.example.pingroom.settings.ui.SettingsScreen
import com.example.pingroom.status.data.StatusRepositoryImpl
import com.example.pingroom.status.ui.StatusScreen
import com.example.pingroom.status.ui.StatusViewerScreen
import com.example.pingroom.ui.SplashScreen
import com.example.pingroom.ui.theme.CallAccept
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.OnCallDecline
import com.example.pingroom.ui.theme.PingRoomTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.UUID

class MainActivity : ComponentActivity() {

    private val authRepository = AuthRepositoryImpl()
    private val chatRepository = ChatRepositoryImpl()
    private val callRepository = CallRepositoryImpl()
    private val statusRepository = StatusRepositoryImpl()
    private val contactsRepository = ContactsRepositoryImpl()
    private val friendRepository = com.example.pingroom.friends.data.FriendRepositoryImpl()

    private val intentFlow = kotlinx.coroutines.flow.MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intentFlow.value = intent

        setContent {
            PingRoomTheme {
                MainAppNavHost(
                    authRepository = authRepository,
                    chatRepository = chatRepository,
                    callRepository = callRepository,
                    statusRepository = statusRepository,
                    contactsRepository = contactsRepository,
                    friendRepository = friendRepository,
                    intentFlow = intentFlow
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentFlow.value = intent
    }
}

@Composable
fun MainAppNavHost(
    authRepository: AuthRepositoryImpl,
    chatRepository: ChatRepositoryImpl,
    callRepository: CallRepositoryImpl,
    statusRepository: StatusRepositoryImpl,
    contactsRepository: ContactsRepositoryImpl,
    friendRepository: com.example.pingroom.friends.data.FriendRepository = com.example.pingroom.friends.data.FriendRepositoryImpl(),
    intentFlow: kotlinx.coroutines.flow.StateFlow<Intent?> = kotlinx.coroutines.flow.MutableStateFlow(null)
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val authViewModel = remember { AuthViewModel(authRepository) }
    val authState by authRepository.authState.collectAsState()
    val currentUser by authRepository.currentUserFlow.collectAsState(initial = null)
    val coroutineScope = rememberCoroutineScope()

    // Request notification permission at runtime on Android 13+ (API 33+)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val notifLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { /* granted */ }
        LaunchedEffect(Unit) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Real-time Incoming Calls & Incoming Friend Requests
    val incomingCall by remember(currentUser?.uid) {
        callRepository.listenToIncomingCalls(currentUser?.uid.orEmpty())
    }.collectAsState(initial = null)
    val incomingRequests by remember(currentUser?.uid) {
        friendRepository.getIncomingFriendRequests(currentUser?.uid.orEmpty())
    }.collectAsState(initial = emptyList())

    // Real-time notification observer for incoming messages across all chats
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (!uid.isNullOrBlank()) {
            com.example.pingroom.call.service.PingCallListenerService.start(context, uid)
            val seenMessageIds = mutableSetOf<String>()
            var isInitial = true
            chatRepository.getChats(uid).collect { chatList ->
                for (chat in chatList) {
                    val lastMsg = chat.lastMessage ?: continue
                    if (isInitial) {
                        seenMessageIds.add(lastMsg.id)
                    } else if (lastMsg.senderId != uid && !seenMessageIds.contains(lastMsg.id)) {
                        seenMessageIds.add(lastMsg.id)
                        val otherUid = chat.participants.firstOrNull { it != uid }.orEmpty()
                        val senderName = if (chat.isGroup) {
                            "${lastMsg.senderName} (${chat.groupName ?: "Group"})"
                        } else {
                            chat.participantNames[otherUid]?.ifBlank { lastMsg.senderName } ?: lastMsg.senderName
                        }
                        PingNotificationManager.showMessageNotification(
                            context = context,
                            chatId = chat.id,
                            title = senderName.ifBlank { "New Message" },
                            content = lastMsg.content,
                            isOutbound = false
                        )
                    }
                }
                isInitial = false
            }
        }
    }

    var activeChat by remember { mutableStateOf<Chat?>(null) }
    var activeViewerStories by remember { mutableStateOf<List<StatusStory>>(emptyList()) }
    var activeViewerIndex by remember { mutableStateOf(0) }

    val chatViewModel = remember(currentUser?.uid) {
        ChatViewModel(
            chatRepository = chatRepository,
            currentUserId = currentUser?.uid.orEmpty(),
            currentUserName = currentUser?.name.orEmpty()
        )
    }

    // Handle incoming call / chat intent delivery
    val currentIntent by intentFlow.collectAsState()
    LaunchedEffect(currentIntent) {
        val it = currentIntent ?: return@LaunchedEffect
        val callId = it.getStringExtra("callId")
        if (!callId.isNullOrBlank()) {
            val targetUid = it.getStringExtra("targetUid").orEmpty()
            val partnerName = it.getStringExtra("partnerName") ?: "User"
            val callType = it.getStringExtra("callType") ?: "VIDEO"
            val isCaller = it.getBooleanExtra("isCaller", false)
            navController.navigate("call/$callId/$targetUid/$partnerName/$callType/$isCaller")
            it.removeExtra("callId")
        }

        val testNotif = it.getStringExtra("test_notif")
        if (!testNotif.isNullOrBlank()) {
            com.example.pingroom.notification.PingNotificationManager.showMessageNotification(
                context = context,
                chatId = "test_chat_id",
                title = it.getStringExtra("test_title") ?: "Sarah Connor",
                content = testNotif,
                isOutbound = false
            )
            it.removeExtra("test_notif")
        }
    }
    LaunchedEffect(Unit) {
        authViewModel.eventFlow.collectLatest { event ->
            when (event) {
                is AuthEvent.ShowToast -> {
                    // Handled in composable or Toast
                }
                is AuthEvent.NavigateToHome -> {
                    navController.navigate("chat_list") {
                        popUpTo(0) { inclusive = true }
                    }
                }
                is AuthEvent.NavigateToVerifyEmail -> {
                    navController.navigate("verify_email/${event.email}")
                }
                is AuthEvent.NavigateToLogin -> {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }
        }
    }

    // Determine initial route based on session: if logged in, go directly to chat_list
    val isAlreadyLoggedIn = remember {
        try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null
        } catch (_: Exception) {
            false
        }
    }
    val initialRoute = remember {
        if (isAlreadyLoggedIn) "chat_list" else "splash"
    }

    LaunchedEffect(authState) {
        if (authState is AuthState.Authenticated) {
            val currentRoute = navController.currentDestination?.route
            if (currentRoute in listOf("splash", "login", null)) {
                navController.navigate("chat_list") {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                }
            }
        } else if (authState is AuthState.Unauthenticated) {
            val currentRoute = navController.currentDestination?.route
            if (currentRoute !in listOf("splash", "login", "register", "forgot_password", null)) {
                navController.navigate("login") {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = initialRoute
        ) {
            // --- Splash Screen ---
            composable("splash") {
                SplashScreen(
                    onSplashFinished = {
                        val target = when (authState) {
                            is AuthState.Authenticated -> "chat_list"
                            is AuthState.EmailNotVerified -> "verify_email/${(authState as AuthState.EmailNotVerified).email}"
                            else -> "login"
                        }
                        navController.navigate(target) {
                            popUpTo("splash") { inclusive = true }
                        }
                    }
                )
            }

            // --- Authentication Flow ---
            composable("login") {
                LoginScreen(
                    viewModel = authViewModel,
                    onNavigateToRegister = { navController.navigate("register") },
                    onNavigateToForgotPassword = { navController.navigate("forgot_password") }
                )
            }

            composable("register") {
                RegisterScreen(
                    viewModel = authViewModel,
                    onNavigateToLogin = { navController.popBackStack() }
                )
            }

            composable("forgot_password") {
                ForgotPasswordScreen(
                    viewModel = authViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(
                route = "verify_email/{email}",
                arguments = listOf(navArgument("email") { type = NavType.StringType })
            ) { backStackEntry ->
                val email = backStackEntry.arguments?.getString("email").orEmpty()
                VerifyEmailScreen(
                    email = email,
                    viewModel = authViewModel,
                    onNavigateToLogin = {
                        authViewModel.logout()
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }

            // --- Main Chat List (Tabs: Chats, Calls, Status, Settings) ---
            composable("chat_list") {
                ChatListScreen(
                    viewModel = chatViewModel,
                    incomingRequests = incomingRequests,
                    friendRepository = friendRepository,
                    currentUser = currentUser,
                    onChatClick = { chat ->
                        activeChat = chat
                        chatViewModel.selectChat(chat)
                        navController.navigate("chat")
                    },
                    onStartNewChat = { navController.navigate("contacts") },
                    onCreateGroup = { navController.navigate("create_group") },
                    onOpenSettings = {
                        navController.navigate("settings") { launchSingleTop = true }
                    },
                    onStatusTabClick = {
                        navController.navigate("status") { launchSingleTop = true }
                    },
                    onCallsTabClick = {
                        navController.navigate("calls") { launchSingleTop = true }
                    },
                    onOpenProfile = { navController.navigate("profile") }
                )
            }

            // --- One-to-One & Group Chat ---
            composable("chat") {
                activeChat?.let { chat ->
                    ChatScreen(
                        chat = chat,
                        viewModel = chatViewModel,
                        currentUser = currentUser,
                        friendRepository = friendRepository,
                        onNavigateBack = { navController.popBackStack() },
                        onStartVoiceCall = { targetUid, partnerName ->
                            val callId = UUID.randomUUID().toString()
                            navController.navigate("call/$callId/$targetUid/$partnerName/AUDIO/true")
                        },
                        onStartVideoCall = { targetUid, partnerName ->
                            val callId = UUID.randomUUID().toString()
                            navController.navigate("call/$callId/$targetUid/$partnerName/VIDEO/true")
                        },
                        onOpenGroupInfo = { chatId ->
                            navController.navigate("group_info/$chatId")
                        }
                    )
                }
            }

            // --- Group Info Screen ---
            composable(
                route = "group_info/{chatId}",
                arguments = listOf(navArgument("chatId") { type = NavType.StringType })
            ) {
                activeChat?.let { chat ->
                    GroupInfoScreen(
                        chat = chat,
                        currentUserId = currentUser?.uid.orEmpty(),
                        chatRepository = chatRepository,
                        onNavigateBack = { navController.popBackStack() },
                        onLeftGroup = {
                            navController.navigate("chat_list") { popUpTo("chat_list") { inclusive = true } }
                        }
                    )
                }
            }

            // --- Create Group ---
            composable("create_group") {
                val contacts by contactsRepository.getAllRegisteredUsers().collectAsState(initial = emptyList())
                CreateGroupScreen(
                    currentUserId = currentUser?.uid.orEmpty(),
                    availableContacts = contacts,
                    chatRepository = chatRepository,
                    onNavigateBack = { navController.popBackStack() },
                    onGroupCreated = { newChatId ->
                        navController.navigate("chat_list") { popUpTo("chat_list") { inclusive = true } }
                    }
                )
            }

            // --- Status Stories Screen ---
            composable("status") {
                StatusScreen(
                    currentUserId = currentUser?.uid.orEmpty(),
                    currentUserName = currentUser?.name.orEmpty().ifBlank { "You" },
                    currentUserPhotoUrl = currentUser?.photoUrl.orEmpty(),
                    statusRepository = statusRepository,
                    friendRepository = friendRepository,
                    onOpenStatusViewer = { stories, index ->
                        activeViewerStories = stories
                        activeViewerIndex = index
                        navController.navigate("status_viewer")
                    },
                    onChatsTabClick = { navController.navigate("chat_list") { launchSingleTop = true } },
                    onCallsTabClick = { navController.navigate("calls") { launchSingleTop = true } },
                    onSettingsTabClick = { navController.navigate("settings") { launchSingleTop = true } }
                )
            }

            // --- Status Viewer Fullscreen ---
            composable("status_viewer") {
                StatusViewerScreen(
                    stories = activeViewerStories,
                    initialIndex = activeViewerIndex,
                    currentUserId = currentUser?.uid.orEmpty(),
                    currentUserName = currentUser?.name.orEmpty(),
                    statusRepository = statusRepository,
                    onSendReplyMessage = { targetUid, replyMsg ->
                        // send direct message
                    },
                    onClose = { navController.popBackStack() }
                )
            }

            // --- Calls Tab Screen ---
            composable("calls") {
                CallsHistoryScreen(
                    currentUserId = currentUser?.uid.orEmpty(),
                    callRepository = callRepository,
                    onStartCall = { targetUid, partnerName, type ->
                        val callId = UUID.randomUUID().toString()
                        navController.navigate("call/$callId/$targetUid/$partnerName/${type.name}/true")
                    },
                    onNewCallClick = { navController.navigate("contacts") },
                    onChatsTabClick = { navController.navigate("chat_list") { launchSingleTop = true } },
                    onStatusTabClick = { navController.navigate("status") { launchSingleTop = true } },
                    onSettingsTabClick = { navController.navigate("settings") { launchSingleTop = true } }
                )
            }

            // --- WebRTC Active Call Screen ---
            composable(
                route = "call/{callId}/{targetUid}/{partnerName}/{callType}/{isCaller}",
                arguments = listOf(
                    navArgument("callId") { type = NavType.StringType },
                    navArgument("targetUid") { type = NavType.StringType },
                    navArgument("partnerName") { type = NavType.StringType },
                    navArgument("callType") { type = NavType.StringType },
                    navArgument("isCaller") { type = NavType.BoolType }
                )
            ) { backStackEntry ->
                val callId = backStackEntry.arguments?.getString("callId").orEmpty()
                val targetUid = backStackEntry.arguments?.getString("targetUid").orEmpty()
                val partnerName = backStackEntry.arguments?.getString("partnerName").orEmpty()
                val callTypeStr = backStackEntry.arguments?.getString("callType").orEmpty()
                val isCaller = backStackEntry.arguments?.getBoolean("isCaller") ?: true
                val callType = if (callTypeStr == "AUDIO") CallType.AUDIO else CallType.VIDEO

                CallScreen(
                    callId = callId,
                    targetUid = targetUid,
                    partnerName = partnerName,
                    callType = callType,
                    isCaller = isCaller,
                    currentUserId = currentUser?.uid.orEmpty(),
                    currentUserName = currentUser?.name.orEmpty().ifBlank { "User" },
                    callerPhotoUrl = currentUser?.photoUrl.orEmpty(),
                    callRepository = callRepository,
                    onCallEnded = { navController.popBackStack() }
                )
            }

            // --- Contacts / User Discovery ---
            composable("contacts") {
                ContactsScreen(
                    currentUserId = currentUser?.uid.orEmpty(),
                    currentUser = currentUser,
                    contactsRepository = contactsRepository,
                    friendRepository = friendRepository,
                    onNavigateBack = { navController.popBackStack() },
                    onStartChatWithUser = { targetUser ->
                        val myUid = currentUser?.uid.orEmpty()
                        val myName = currentUser?.name.orEmpty().ifBlank { "You" }
                        val targetUid = targetUser.uid
                        val targetName = targetUser.name.ifBlank { "User" }

                        val sorted = listOf(myUid, targetUid).sorted()
                        val canonicalId = "direct_${sorted[0]}_${sorted[1]}"
                        val directChat = Chat(
                            id = canonicalId,
                            isGroup = false,
                            participants = listOf(myUid, targetUid),
                            participantNames = mapOf(myUid to myName, targetUid to targetName),
                            participantPhotos = mapOf(myUid to currentUser?.photoUrl.orEmpty(), targetUid to targetUser.photoUrl.orEmpty()),
                            updatedAt = System.currentTimeMillis()
                        )
                        coroutineScope.launch {
                            chatRepository.getOrCreateDirectChat(myUid, targetUid)
                        }
                        activeChat = directChat
                        chatViewModel.selectChat(directChat)
                        navController.navigate("chat") {
                            popUpTo("contacts") { inclusive = true }
                        }
                    },
                    onStartCallWithUser = { targetUser, type ->
                        val callId = UUID.randomUUID().toString()
                        navController.navigate("call/$callId/${targetUser.uid}/${targetUser.name.ifBlank { "User" }}/${type.name}/true")
                    }
                )
            }

            // --- Profile Screen ---
            composable("profile") {
                currentUser?.let { user ->
                    ProfileScreen(
                        currentUser = user,
                        authRepository = authRepository,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            // --- Settings Screen ---
            composable("settings") {
                currentUser?.let { user ->
                    SettingsScreen(
                        currentUser = user,
                        authRepository = authRepository,
                        friendRepository = friendRepository,
                        onNavigateBack = { navController.popBackStack() },
                        onOpenProfile = { navController.navigate("profile") },
                        onLoggedOut = {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onChatsTabClick = { navController.navigate("chat_list") { launchSingleTop = true } },
                        onCallsTabClick = { navController.navigate("calls") { launchSingleTop = true } },
                        onStatusTabClick = { navController.navigate("status") { launchSingleTop = true } }
                    )
                }
            }
        }

        // --- Real-time Incoming Call Overlay (Triggered on any screen) ---
        if (incomingCall != null && incomingCall?.status == CallSessionStatus.CALLING) {
            val call = incomingCall!!
            IncomingCallOverlay(
                call = call,
                onAccept = {
                    navController.navigate(
                        "call/${call.callId}/${call.callerUid}/${call.callerName}/${call.type.name}/false"
                    )
                },
                onDecline = {
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        callRepository.declineCall(call.callId)
                    }
                }
            )
        }
    }
}

@Composable
fun IncomingCallOverlay(
    call: CallSignaling,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 8.dp,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Pulsing avatar
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = call.callerName.take(2).uppercase().ifBlank { "PR" },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = call.callerName.ifBlank { "PingRoom Contact" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Incoming ${if (call.type == CallType.VIDEO) "Video" else "Audio"} Call…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(28.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Decline
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FloatingActionButton(
                            onClick = onDecline,
                            containerColor = CallDecline,
                            contentColor = OnCallDecline,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = "Decline")
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Decline",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Accept
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        FloatingActionButton(
                            onClick = onAccept,
                            containerColor = CallAccept,
                            contentColor = Color.White,
                            shape = CircleShape,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                if (call.type == CallType.VIDEO) Icons.Default.Videocam else Icons.Default.Call,
                                contentDescription = "Accept"
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Accept",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {}
    )
}
