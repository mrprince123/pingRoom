package com.example.pingroom.chat.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pingroom.chat.data.ChatRepository
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.data.model.User
import com.example.pingroom.presence.data.FirebasePresenceManager
import com.example.pingroom.presence.data.PresenceManager
import com.example.pingroom.presence.data.UserPresence
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(
    private val chatRepository: ChatRepository,
    val currentUserId: String,
    val currentUserName: String,
    private val presenceManager: PresenceManager = FirebasePresenceManager()
) : ViewModel() {

    private val _isLoadingChats = MutableStateFlow(true)
    val isLoadingChats = _isLoadingChats.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _rawChats = chatRepository.getChats(currentUserId)
        .onEach { _isLoadingChats.value = false }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val allChats: StateFlow<List<Chat>> = _rawChats

    val filteredChats: StateFlow<List<Chat>> = combine(_rawChats, _searchQuery) { chats, query ->
        val visible = chats.filterNot { it.hiddenBy.contains(currentUserId) || it.archivedBy.contains(currentUserId) }
        if (query.isBlank()) {
            visible.sortedWith(
                compareByDescending<Chat> { it.pinnedBy.contains(currentUserId) }
                    .thenByDescending { it.updatedAt }
            )
        } else {
            visible.filter {
                (it.groupName?.contains(query, ignoreCase = true) == true) ||
                    it.participantNames.values.any { n -> n.contains(query, ignoreCase = true) } ||
                    it.participants.any { p -> p.contains(query, ignoreCase = true) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Chat in ChatScreen
    private val _currentChatId = MutableStateFlow<String?>(null)
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages = _messages.asStateFlow()
    private val _isLoadingMessages = MutableStateFlow(false)
    val isLoadingMessages = _isLoadingMessages.asStateFlow()
    private val _isSendingMedia = MutableStateFlow(false)
    val isSendingMedia = _isSendingMedia.asStateFlow()
    private val _isSendingText = MutableStateFlow(false)
    val isSendingText = _isSendingText.asStateFlow()

    private val _chatPartner = MutableStateFlow<User?>(null)
    val chatPartner = _chatPartner.asStateFlow()

    private val _typingUsers = MutableStateFlow<List<String>>(emptyList())
    val typingUsers = _typingUsers.asStateFlow()

    private var messagesJob: Job? = null
    private var partnerJob: Job? = null
    private var typingListenJob: Job? = null
    private var typingJob: Job? = null

    fun selectChat(chat: Chat) {
        _currentChatId.value = chat.id
        _messages.value = emptyList()
        _isLoadingMessages.value = true
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            chatRepository.getMessages(chat.id).collect { msgs ->
                _messages.value = msgs.filterNot { it.deletedForUids.contains(currentUserId) }
                _isLoadingMessages.value = false
                if (msgs.any { it.senderId != currentUserId && it.status != com.example.pingroom.data.model.MessageStatus.READ }) {
                    chatRepository.markChatAsRead(chat.id, currentUserId)
                }
            }
        }

        // Mark as read
        viewModelScope.launch {
            chatRepository.markChatAsRead(chat.id, currentUserId)
        }

        // Client-side best-effort garbage collection for disappearing messages
        viewModelScope.launch {
            chatRepository.cleanupExpiredMessages(chat.id)
        }

        // Realtime Database Typing Listeners (Spark Free Tier)
        typingListenJob?.cancel()
        typingListenJob = viewModelScope.launch {
            presenceManager.getTypingUsers(chat.id).collect { list ->
                _typingUsers.value = list.filter { it != currentUserId }
            }
        }

        // If direct chat, observe partner user status
        if (!chat.isGroup) {
            val partnerId = chat.participants.firstOrNull { it != currentUserId }
            if (partnerId != null) {
                partnerJob?.cancel()
                partnerJob = viewModelScope.launch {
                    chatRepository.getUser(partnerId).collect { user ->
                        _chatPartner.value = user
                    }
                }
            }
        } else {
            _chatPartner.value = null
        }
    }

    fun getUserPresence(userId: String): Flow<UserPresence> {
        return presenceManager.getUserPresence(userId)
    }

    fun onSearchQueryChanged(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun sendTextMessage(chatId: String, text: String, replyToId: String? = null, replyToSnippet: String? = null) {
        if (text.isBlank() || _isSendingText.value) return
        viewModelScope.launch {
            _isSendingText.value = true
            try {
                chatRepository.sendTextMessage(
                    chatId = chatId,
                    senderId = currentUserId,
                    senderName = currentUserName,
                    text = text.trim(),
                    replyToId = replyToId,
                    replyToSnippet = replyToSnippet
                )
                presenceManager.setTyping(chatId, currentUserId, false)
            } finally {
                _isSendingText.value = false
            }
        }
    }

    fun sendMediaMessage(
        chatId: String,
        mediaUri: Uri,
        type: MessageType,
        context: Context,
        replyToId: String? = null,
        replyToSnippet: String? = null,
        viewOnce: Boolean = false
    ) {
        viewModelScope.launch {
            _isSendingMedia.value = true
            try {
                val result = chatRepository.sendMediaMessage(
                    chatId = chatId,
                    senderId = currentUserId,
                    senderName = currentUserName,
                    mediaUri = mediaUri,
                    type = type,
                    context = context,
                    replyToId = replyToId,
                    replyToSnippet = replyToSnippet,
                    viewOnce = viewOnce
                )
                result.onFailure { err ->
                    android.widget.Toast.makeText(
                        context,
                        err.message ?: "Failed to send media",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                _isSendingMedia.value = false
            }
        }
    }

    fun sendVoiceMessage(
        chatId: String,
        audioFile: java.io.File,
        durationSec: Int,
        context: Context,
        replyToId: String? = null,
        replyToSnippet: String? = null
    ) {
        viewModelScope.launch {
            _isSendingMedia.value = true
            try {
                chatRepository.sendVoiceMessage(
                    chatId = chatId,
                    senderId = currentUserId,
                    senderName = currentUserName,
                    audioFile = audioFile,
                    durationSec = durationSec,
                    replyToId = replyToId,
                    replyToSnippet = replyToSnippet
                ).onFailure { err ->
                    android.widget.Toast.makeText(context, err.message ?: "Failed to send voice note", android.widget.Toast.LENGTH_SHORT).show()
                }
            } finally {
                _isSendingMedia.value = false
            }
        }
    }

    fun sendPollMessage(chatId: String, question: String, options: List<String>, multiSelect: Boolean) {
        viewModelScope.launch {
            chatRepository.sendPollMessage(chatId, currentUserId, currentUserName, question, options, multiSelect)
        }
    }

    fun votePoll(chatId: String, messageId: String, optionIndex: Int, multiSelect: Boolean) {
        viewModelScope.launch {
            chatRepository.votePoll(chatId, messageId, optionIndex, currentUserId, multiSelect)
        }
    }

    fun sendLocationMessage(chatId: String, lat: Double, lng: Double, label: String) {
        viewModelScope.launch {
            chatRepository.sendLocationMessage(chatId, currentUserId, currentUserName, lat, lng, label)
        }
    }

    fun markViewOnceOpened(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.markViewOnceOpened(chatId, messageId, currentUserId)
        }
    }

    fun editMessage(chatId: String, messageId: String, newText: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            chatRepository.editMessage(chatId, messageId, currentUserId, newText)
                .onSuccess { onResult(true, null) }
                .onFailure { onResult(false, it.message) }
        }
    }

    fun togglePinMessage(chatId: String, messageId: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            chatRepository.togglePinMessage(chatId, messageId)
                .onSuccess { onResult(true, null) }
                .onFailure { onResult(false, it.message) }
        }
    }

    fun toggleStarMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.toggleStarMessage(chatId, messageId, currentUserId)
        }
    }

    fun forwardMessage(targetChatId: String, source: Message, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            chatRepository.forwardMessage(targetChatId, currentUserId, currentUserName, source)
            onDone()
        }
    }

    fun onUserTyping(chatId: String) {
        typingJob?.cancel()
        typingJob = viewModelScope.launch {
            presenceManager.setTyping(chatId, currentUserId, true)
            delay(3000)
            presenceManager.setTyping(chatId, currentUserId, false)
        }
    }

    fun setDisappearingDuration(chatId: String, durationMillis: Long?) {
        viewModelScope.launch {
            chatRepository.setDisappearingDuration(chatId, durationMillis)
        }
    }

    fun setChatWallpaper(chatId: String, wallpaper: String) {
        viewModelScope.launch {
            chatRepository.setChatWallpaper(chatId, wallpaper)
        }
    }

    fun addReaction(chatId: String, messageId: String, emoji: String) {
        viewModelScope.launch {
            chatRepository.addReaction(chatId, messageId, currentUserId, emoji)
        }
    }

    fun deleteForMe(chatId: String, messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteForMe(chatId, messageId, currentUserId)
        }
    }

    fun deleteForEveryone(chatId: String, messageId: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val result = chatRepository.deleteForEveryone(chatId, messageId, currentUserId)
            result.onSuccess { onResult(true, null) }
                .onFailure { onResult(false, it.localizedMessage) }
        }
    }

    fun togglePin(chatId: String) {
        viewModelScope.launch { chatRepository.togglePinChat(chatId, currentUserId) }
    }

    fun toggleMute(chatId: String) {
        viewModelScope.launch { chatRepository.toggleMuteChat(chatId, currentUserId) }
    }

    fun muteChatFor(chatId: String, durationMs: Long?) {
        viewModelScope.launch { chatRepository.muteChatFor(chatId, currentUserId, durationMs) }
    }

    fun toggleArchive(chatId: String) {
        viewModelScope.launch { chatRepository.toggleArchiveChat(chatId, currentUserId) }
    }

    fun toggleHideChat(chatId: String) {
        viewModelScope.launch { chatRepository.toggleHideChat(chatId, currentUserId) }
    }

    fun toggleMarkUnread(chatId: String) {
        viewModelScope.launch { chatRepository.toggleMarkUnread(chatId, currentUserId) }
    }

    fun clearChatForMe(chatId: String, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = chatRepository.clearChatForMe(chatId, currentUserId).getOrDefault(0)
            onDone(count)
        }
    }
}
