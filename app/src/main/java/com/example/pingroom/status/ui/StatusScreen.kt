package com.example.pingroom.status.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.pingroom.data.model.StatusPrivacy
import com.example.pingroom.data.model.StatusStory
import com.example.pingroom.friends.data.FriendRepository
import com.example.pingroom.status.data.StatusRepository
import com.example.pingroom.ui.components.NavTab
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.components.PingRoomBottomNav
import com.example.pingroom.ui.theme.LocalThemeController
import com.example.pingroom.ui.theme.OnlineGreen
import com.example.pingroom.util.DateUtils
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun StatusScreen(
    currentUserId: String,
    currentUserName: String,
    currentUserPhotoUrl: String = "",
    statusRepository: StatusRepository,
    friendRepository: FriendRepository? = null,
    onOpenStatusViewer: (List<StatusStory>, Int) -> Unit,
    onChatsTabClick: () -> Unit = {},
    onCallsTabClick: () -> Unit = {},
    onSettingsTabClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themeController = LocalThemeController.current

    val friends by (friendRepository?.getFriends(currentUserId) ?: flowOf(emptyList()))
        .collectAsState(initial = emptyList())
    val friendUids = remember(friends) { friends.map { it.friendUid }.toSet() }

    val allStatuses by statusRepository.getActiveStatuses().collectAsState(initial = emptyList())
    val myStatuses = allStatuses.filter { it.userUid == currentUserId }
    // Only display status updates from accepted friends (or all if user has no friends yet)
    val othersStatuses = allStatuses.filter { it.userUid != currentUserId && (friendUids.isEmpty() || friendUids.contains(it.userUid)) }
    val groupedOthers = othersStatuses.groupBy { it.userUid }

    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    var imageCaption by remember { mutableStateOf("") }
    var isPostingStatus by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            pendingImageUri = uri
            imageCaption = ""
        }
    }

    var showTextStatusDialog by remember { mutableStateOf(false) }
    var textStatusContent by remember { mutableStateOf("") }
    var selectedColorHex by remember { mutableStateOf("#00546D") }

    val colorsList = listOf("#00546D", "#0A7E8C", "#4A148C", "#1B5E20", "#B71C1C", "#263238")

    // Image Status Confirmation & Caption Dialog
    if (pendingImageUri != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                if (!isPostingStatus) pendingImageUri = null
            },
            title = {
                Text(
                    "New Photo Status (24h)",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = pendingImageUri,
                            contentDescription = "Status Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        if (isPostingStatus) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.5f)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color.White)
                            }
                        }
                    }

                    androidx.compose.material3.OutlinedTextField(
                        value = imageCaption,
                        onValueChange = { imageCaption = it },
                        placeholder = { Text("Add a caption…") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        enabled = !isPostingStatus,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val uri = pendingImageUri ?: return@Button
                        isPostingStatus = true
                        scope.launch {
                            val res = statusRepository.postMediaStatus(
                                userId = currentUserId,
                                userName = currentUserName,
                                mediaUri = uri,
                                caption = imageCaption.trim(),
                                context = context,
                                privacy = StatusPrivacy.ALL_CONTACTS,
                                userPhotoUrl = currentUserPhotoUrl
                            )
                            isPostingStatus = false
                            pendingImageUri = null
                            if (res.isSuccess) {
                                Toast.makeText(context, "Status posted", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to post status", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = !isPostingStatus,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isPostingStatus) "Posting…" else "Post")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { pendingImageUri = null },
                    enabled = !isPostingStatus
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showTextStatusDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTextStatusDialog = false },
            title = {
                Text(
                    "New Status (24h)",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Type what's on your mind. This status will disappear after 24 hours.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = textStatusContent,
                        onValueChange = { textStatusContent = it },
                        placeholder = { Text("What's on your mind?") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text("Select Background Color:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        colorsList.forEach { colorHex ->
                            val isSelected = selectedColorHex == colorHex
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(colorHex)))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = colorHex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (textStatusContent.isNotBlank()) {
                            scope.launch {
                                statusRepository.postTextStatus(
                                    userId = currentUserId,
                                    userName = currentUserName,
                                    text = textStatusContent.trim(),
                                    bgColorHex = selectedColorHex,
                                    privacy = StatusPrivacy.ALL_CONTACTS,
                                    userPhotoUrl = currentUserPhotoUrl
                                )
                                textStatusContent = ""
                                showTextStatusDialog = false
                            }
                        }
                    },
                    enabled = textStatusContent.isNotBlank(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Post Status")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showTextStatusDialog = false }) {
                    Text("Cancel")
                }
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
                        text = "Status",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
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
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FloatingActionButton(
                    onClick = { showTextStatusDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = "Text Status", modifier = Modifier.size(20.dp))
                }

                FloatingActionButton(
                    onClick = { photoPickerLauncher.launch("image/*") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(imageVector = Icons.Default.CameraAlt, contentDescription = "Add Photo Status", modifier = Modifier.size(24.dp))
                }
            }
        },
        bottomBar = {
            PingRoomBottomNav(
                currentTab = "status",
                onTabSelected = { tab ->
                    when (tab) {
                        NavTab.CHATS -> onChatsTabClick()
                        NavTab.CALLS -> onCallsTabClick()
                        NavTab.STATUS -> { /* Already here */ }
                        NavTab.SETTINGS -> onSettingsTabClick()
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // My Status Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                        .clickable {
                            if (myStatuses.isNotEmpty()) {
                                onOpenStatusViewer(myStatuses, 0)
                            } else {
                                photoPickerLauncher.launch("image/*")
                            }
                        }
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(52.dp)) {
                            PingAvatar(
                                photoUrl = currentUserPhotoUrl,
                                displayName = currentUserName,
                                size = 52.dp
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                    .align(Alignment.BottomEnd),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Status",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (myStatuses.isNotEmpty()) "${myStatuses.size} update(s)" else "Tap to add status update",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Recent Updates
            if (groupedOthers.isNotEmpty()) {
                item {
                    Text(
                        text = "RECENT UPDATES",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(groupedOthers.entries.toList()) { (_, stories) ->
                    val posterName = stories.firstOrNull()?.userName ?: "Friend"
                    val posterPhoto = stories.firstOrNull()?.userPhotoUrl.orEmpty()

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable { onOpenStatusViewer(stories, 0) }
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PingAvatar(
                                photoUrl = posterPhoto,
                                displayName = posterName,
                                size = 52.dp
                            )

                            Spacer(modifier = Modifier.width(14.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = posterName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = DateUtils.formatTime(stories.firstOrNull()?.timestamp ?: 0L),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
