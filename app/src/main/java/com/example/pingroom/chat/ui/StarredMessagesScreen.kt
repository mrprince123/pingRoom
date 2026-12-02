package com.example.pingroom.chat.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pingroom.chat.data.ChatRepository
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.Message
import com.example.pingroom.ui.components.PingRoomLoader
import com.example.pingroom.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesScreen(
    currentUserId: String,
    chats: List<Chat>,
    chatRepository: ChatRepository,
    onNavigateBack: () -> Unit,
    onOpenChat: (Chat) -> Unit
) {
    var starred by remember { mutableStateOf<List<Pair<Chat, Message>>?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(chats, currentUserId) {
        val list = mutableListOf<Pair<Chat, Message>>()
        for (c in chats) {
            val msgs = runCatching { chatRepository.getMessages(c.id).first() }.getOrDefault(emptyList())
            msgs.filter { it.starredBy.contains(currentUserId) && !it.deletedForUids.contains(currentUserId) }
                .forEach { m -> list.add(c to m) }
        }
        starred = list.sortedByDescending { it.second.timestamp }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Starred messages") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val itemsList = starred
        if (itemsList == null) {
            PingRoomLoader(Modifier.fillMaxSize().padding(padding), "Loading starred messages…")
        } else if (itemsList.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.StarBorder, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
                    Text("No starred messages", style = MaterialTheme.typography.titleMedium)
                    Text("Long-press any message in a chat and tap Star.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(itemsList, key = { it.second.id }) { (chat, msg) ->
                    val otherUid = chat.participants.firstOrNull { it != currentUserId }.orEmpty()
                    val chatTitle = if (chat.isGroup) chat.groupName ?: "Group" else chat.participantNames[otherUid] ?: "Chat"
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable { onOpenChat(chat) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${msg.senderName} · $chatTitle", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        chatRepository.toggleStarMessage(chat.id, msg.id, currentUserId)
                                        starred = starred?.filterNot { it.second.id == msg.id }
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Star, contentDescription = "Remove star", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(msg.content, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(DateUtils.formatChatListTimestamp(msg.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
