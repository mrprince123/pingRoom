package com.example.pingroom

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.fragment.app.FragmentActivity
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
import com.example.pingroom.call.service.ActiveCallBridge
import com.example.pingroom.call.ui.CallActivity
import com.example.pingroom.call.ui.CallInfoScreen
import com.example.pingroom.call.ui.CallScreen
import com.example.pingroom.call.ui.CallSettingsScreen
import com.example.pingroom.call.ui.CallsHistoryScreen
import com.example.pingroom.call.ui.GestureReactionsScreen
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.example.pingroom.chat.ui.ChatListScreen
import com.example.pingroom.chat.ui.ChatMediaGalleryScreen
import com.example.pingroom.chat.ui.ChatScreen
import com.example.pingroom.chat.ui.ChatViewModel
import com.example.pingroom.chat.ui.StarredMessagesScreen
import com.example.pingroom.contacts.data.ContactsRepositoryImpl
import com.example.pingroom.contacts.ui.ContactsScreen
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallSignaling
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.StatusStory
import com.example.pingroom.data.model.User
import com.example.pingroom.friends.ui.CirclesScreen
import com.example.pingroom.group.ui.CreateGroupScreen
import com.example.pingroom.group.ui.GroupInfoScreen
import com.example.pingroom.profile.ui.ProfileScreen
import com.example.pingroom.settings.data.AppPreferencesStore
import com.example.pingroom.settings.ui.AppearanceScreen
import com.example.pingroom.settings.ui.PrivacySecurityScreen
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

class MainActivity : FragmentActivity() {

    private val authRepository = AuthRepositoryImpl()
    private val chatRepository = ChatRepositoryImpl()
    private val callRepository = CallRepositoryImpl()
    private val statusRepository = StatusRepositoryImpl()
    private val contactsRepository = ContactsRepositoryImpl()
    private val friendRepository = com.example.pingroom.friends.data.FriendRepositoryImpl()

    private val intentFlow = kotlinx.coroutines.flow.MutableStateFlow<Intent?>(null)
    private var appUnlocked by mutableStateOf(false)
    private var lastPausedAtMs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        intentFlow.value = intent

        val sec = AppPreferencesStore.get(this).security.value
        if (sec.blockScreenshots) {
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }
        appUnlocked = !sec.appLockEnabled

        setContent {
            PingRoomTheme {
                val appPrefs = remember { AppPreferencesStore.get(this) }
                val secState by appPrefs.security.collectAsState()
                if (secState.appLockEnabled && !appUnlocked) {
                    AppLockOverlay(
                        onUnlock = { triggerBiometricUnlock() }
                    )
                    LaunchedEffect(Unit) {
                        triggerBiometricUnlock()
                    }
                } else {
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
    }

    override fun onStop() {
        super.onStop()
        lastPausedAtMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        val sec = AppPreferencesStore.get(this).security.value
        if (sec.appLockEnabled && lastPausedAtMs > 0L) {
            val elapsedSec = (System.currentTimeMillis() - lastPausedAtMs) / 1000L
            if (elapsedSec >= sec.appLockTimeoutSec) {
                appUnlocked = false
            }
        }
    }

    private fun triggerBiometricUnlock() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    appUnlocked = true
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("PingRoom is locked")
            .setSubtitle("Use your fingerprint, face or screen lock to open PingRoom")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        runCatching { prompt.authenticate(info) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentFlow.value = intent
    }
}

@Composable
private fun AppLockOverlay(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(36.dp))
            }
            Text("App is locked", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Verify your identity to open PingRoom.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onUnlock) {
                Text("Unlock PingRoom")
            }
        }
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
                        val mutedUntil = chat.mutedUntil[uid] ?: 0L
                        val isCurrentlyMuted = chat.mutedBy.contains(uid) && (mutedUntil == 0L || mutedUntil > System.currentTimeMillis())
                        if (!isCurrentlyMuted) {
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
            context.startActivity(
                CallActivity.createIntent(
                    context = context,
                    callId = callId,
                    targetUid = targetUid,
                    partnerName = partnerName,
                    callType = callType,
                    isCaller = isCaller,
                    currentUserName = currentUser?.name.orEmpty(),
                    currentUserPhoto = currentUser?.photoUrl.orEmpty()
                )
            )
            it.removeExtra("callId")
        }

        val openTab = it.getStringExtra("open_tab")
        if (openTab == "calls") {
            navController.navigate("calls") { launchSingleTop = true }
            it.removeExtra("open_tab")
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
                    Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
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
        } else if (authState is AuthState.EmailNotVerified) {
            com.example.pingroom.call.service.PingCallListenerService.stop(context)
            val currentRoute = navController.currentDestination?.route
            if (currentRoute != null && !currentRoute.startsWith("verify_email")) {
                navController.navigate("verify_email/${(authState as AuthState.EmailNotVerified).email}") {
                    popUpTo(0) { inclusive = true }
                }
            }
        } else if (authState is AuthState.Unauthenticated) {
            com.example.pingroom.call.service.PingCallListenerService.stop(context)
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
                    onOpenProfile = { navController.navigate("profile") },
                    onOpenStarredMessages = { navController.navigate("starred") }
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
                            context.startActivity(
                                CallActivity.createIntent(
                                    context = context,
                                    callId = callId,
                                    targetUid = targetUid,
                                    partnerName = partnerName,
                                    callType = CallType.AUDIO.name,
                                    isCaller = true,
                                    currentUserName = currentUser?.name.orEmpty(),
                                    currentUserPhoto = currentUser?.photoUrl.orEmpty()
                                )
                            )
                        },
                        onStartVideoCall = { targetUid, partnerName ->
                            val callId = UUID.randomUUID().toString()
                            context.startActivity(
                                CallActivity.createIntent(
                                    context = context,
                                    callId = callId,
                                    targetUid = targetUid,
                                    partnerName = partnerName,
                                    callType = CallType.VIDEO.name,
                                    isCaller = true,
                                    currentUserName = currentUser?.name.orEmpty(),
                                    currentUserPhoto = currentUser?.photoUrl.orEmpty()
                                )
                            )
                        },
                        onOpenGroupInfo = { chatId ->
                            navController.navigate("group_info/$chatId")
                        },
                        onOpenMediaGallery = { title ->
                            navController.navigate("chat_media/${android.net.Uri.encode(title)}")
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
                        context.startActivity(
                            CallActivity.createIntent(
                                context = context,
                                callId = callId,
                                targetUid = targetUid,
                                partnerName = partnerName,
                                callType = type.name,
                                isCaller = true,
                                currentUserName = currentUser?.name.orEmpty(),
                                currentUserPhoto = currentUser?.photoUrl.orEmpty()
                            )
                        )
                    },
                    onNewCallClick = { navController.navigate("contacts") },
                    onOpenCallInfo = { callId ->
                        navController.navigate("call_info/$callId")
                    },
                    onOpenCallSettings = {
                        navController.navigate("call_settings")
                    },
                    onChatsTabClick = { navController.navigate("chat_list") { launchSingleTop = true } },
                    onStatusTabClick = { navController.navigate("status") { launchSingleTop = true } },
                    onSettingsTabClick = { navController.navigate("settings") { launchSingleTop = true } }
                )
            }

            composable(
                route = "call_info/{callId}",
                arguments = listOf(navArgument("callId") { type = NavType.StringType })
            ) { backStackEntry ->
                val cid = backStackEntry.arguments?.getString("callId").orEmpty()
                CallInfoScreen(
                    callId = cid,
                    currentUserId = currentUser?.uid.orEmpty(),
                    callRepository = callRepository,
                    onNavigateBack = { navController.popBackStack() },
                    onCallBack = { targetUid, partnerName, type ->
                        val newCallId = UUID.randomUUID().toString()
                        context.startActivity(
                            CallActivity.createIntent(
                                context = context,
                                callId = newCallId,
                                targetUid = targetUid,
                                partnerName = partnerName,
                                callType = type.name,
                                isCaller = true,
                                currentUserName = currentUser?.name.orEmpty(),
                                currentUserPhoto = currentUser?.photoUrl.orEmpty()
                            )
                        )
                    },
                    onOpenChat = { targetUid ->
                        val myUid = currentUser?.uid.orEmpty()
                        coroutineScope.launch {
                            val chat = chatRepository.getOrCreateDirectChat(myUid, targetUid).getOrNull()
                            if (chat != null) {
                                activeChat = chat
                                chatViewModel.selectChat(chat)
                                navController.navigate("chat")
                            }
                        }
                    }
                )
            }

            composable("call_settings") {
                CallSettingsScreen(
                    onNavigateBack = { navController.popBackStack() },
                    onOpenGestureReactions = { navController.navigate("gesture_reactions") },
                    onAllowAddedToCallsChanged = { allowed ->
                        currentUser?.let { u ->
                            coroutineScope.launch {
                                authRepository.updateUserPreferences(
                                    u.uid,
                                    u.preferences.copy(allowAddedToCalls = allowed)
                                )
                            }
                        }
                    }
                )
            }

            composable("gesture_reactions") {
                GestureReactionsScreen(onNavigateBack = { navController.popBackStack() })
            }

            composable("privacy_security") {
                currentUser?.let { u ->
                    PrivacySecurityScreen(
                        currentUser = u,
                        authRepository = authRepository,
                        friendRepository = friendRepository,
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable("appearance") {
                AppearanceScreen(onNavigateBack = { navController.popBackStack() })
            }

            composable("circles") {
                currentUser?.let { u ->
                    CirclesScreen(currentUser = u, onNavigateBack = { navController.popBackStack() })
                }
            }

            composable("starred") {
                val allChats by chatViewModel.allChats.collectAsState()
                StarredMessagesScreen(
                    currentUserId = currentUser?.uid.orEmpty(),
                    chats = allChats,
                    chatRepository = chatRepository,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenChat = { chat ->
                        activeChat = chat
                        chatViewModel.selectChat(chat)
                        navController.navigate("chat")
                    }
                )
            }

            composable(
                route = "chat_media/{chatTitle}",
                arguments = listOf(navArgument("chatTitle") { type = NavType.StringType })
            ) { backStackEntry ->
                val title = backStackEntry.arguments?.getString("chatTitle").orEmpty()
                val chatMsgs by chatViewModel.messages.collectAsState()
                ChatMediaGalleryScreen(
                    chatTitle = title,
                    messages = chatMsgs,
                    onNavigateBack = { navController.popBackStack() }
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
                        context.startActivity(
                            CallActivity.createIntent(
                                context = context,
                                callId = callId,
                                targetUid = targetUser.uid,
                                partnerName = targetUser.name.ifBlank { "User" },
                                partnerPhoto = targetUser.photoUrl,
                                callType = type.name,
                                isCaller = true,
                                currentUserName = currentUser?.name.orEmpty(),
                                currentUserPhoto = currentUser?.photoUrl.orEmpty()
                            )
                        )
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
                        onOpenCallSettings = { navController.navigate("call_settings") },
                        onOpenGestureReactions = { navController.navigate("gesture_reactions") },
                        onOpenPrivacySecurity = { navController.navigate("privacy_security") },
                        onOpenAppearance = { navController.navigate("appearance") },
                        onOpenCircles = { navController.navigate("circles") },
                        onOpenStarredMessages = { navController.navigate("starred") },
                        onChatsTabClick = { navController.navigate("chat_list") { launchSingleTop = true } },
                        onCallsTabClick = { navController.navigate("calls") { launchSingleTop = true } },
                        onStatusTabClick = { navController.navigate("status") { launchSingleTop = true } }
                    )
                }
            }
        }

        // --- In-App Return-To-Call Mini Banner (Velvet Minimise Call) ---
        val activeCall by ActiveCallBridge.summary.collectAsState()
        val handledCallIds = remember { androidx.compose.runtime.mutableStateListOf<String>() }
        if (activeCall.isActive) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(9999.dp))
                    .background(CallAccept)
                    .clickable {
                        context.startActivity(
                            Intent(context, CallActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            }
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Tap to return to call · ${activeCall.partnerName}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                val m = activeCall.durationSeconds / 60
                val s = activeCall.durationSeconds % 60
                Text(
                    text = String.format("%02d:%02d", m, s),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // --- Real-time Incoming Call Overlay (Triggered on any screen, deduplicated with CallActivity) ---
        val incCall = incomingCall
        if (incCall != null &&
            incCall.status == CallSessionStatus.CALLING &&
            incCall.callId != activeCall.callId &&
            !handledCallIds.contains(incCall.callId)
        ) {
            IncomingCallOverlay(
                call = incCall,
                onAccept = {
                    handledCallIds.add(incCall.callId)
                    context.startActivity(
                        CallActivity.createIntent(
                            context = context,
                            callId = incCall.callId,
                            targetUid = incCall.callerUid,
                            partnerName = incCall.callerName,
                            partnerPhoto = incCall.callerPhotoUrl,
                            callType = incCall.type.name,
                            isCaller = false,
                            currentUserName = currentUser?.name.orEmpty(),
                            currentUserPhoto = currentUser?.photoUrl.orEmpty()
                        )
                    )
                },
                onDecline = {
                    handledCallIds.add(incCall.callId)
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        callRepository.declineCall(incCall.callId)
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
