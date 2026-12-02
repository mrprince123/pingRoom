package com.example.pingroom.chat.data

import android.content.Context
import android.net.Uri
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.Chat
import com.example.pingroom.data.model.Message
import com.example.pingroom.data.model.MessageType
import com.example.pingroom.data.model.User
import kotlinx.coroutines.flow.Flow
import java.io.File

interface ChatRepository {
    fun getChats(userId: String): Flow<List<Chat>>
    fun getMessages(chatId: String): Flow<List<Message>>
    fun getUser(userId: String): Flow<User?>

    suspend fun getOrCreateDirectChat(currentUserId: String, targetUserId: String): Result<Chat>
    suspend fun createGroupChat(name: String, description: String, photoUri: Uri?, adminId: String, memberIds: List<String>, context: Context): Result<Chat>

    suspend fun sendTextMessage(chatId: String, senderId: String, senderName: String, text: String, replyToId: String? = null, replyToSnippet: String? = null, forwarded: Boolean = false): Result<Message>
    suspend fun sendMediaMessage(chatId: String, senderId: String, senderName: String, mediaUri: Uri, type: MessageType, context: Context, replyToId: String? = null, replyToSnippet: String? = null, viewOnce: Boolean = false): Result<Message>
    suspend fun sendVoiceMessage(chatId: String, senderId: String, senderName: String, audioFile: File, durationSec: Int, replyToId: String? = null, replyToSnippet: String? = null): Result<Message>
    suspend fun sendPollMessage(chatId: String, senderId: String, senderName: String, question: String, options: List<String>, multiSelect: Boolean): Result<Message>
    suspend fun votePoll(chatId: String, messageId: String, optionIndex: Int, userId: String, multiSelect: Boolean): Result<Unit>
    suspend fun sendLocationMessage(chatId: String, senderId: String, senderName: String, lat: Double, lng: Double, label: String): Result<Message>
    suspend fun sendCallLogMessage(chatId: String, senderId: String, senderName: String, callType: CallType, durationSec: Long, callResult: String): Result<Message>
    suspend fun markViewOnceOpened(chatId: String, messageId: String, userId: String)

    suspend fun editMessage(chatId: String, messageId: String, senderId: String, newText: String): Result<Unit>
    suspend fun togglePinMessage(chatId: String, messageId: String): Result<Unit>
    suspend fun toggleStarMessage(chatId: String, messageId: String, userId: String)
    suspend fun forwardMessage(targetChatId: String, senderId: String, senderName: String, source: Message): Result<Message>

    suspend fun markChatAsRead(chatId: String, currentUserId: String)
    suspend fun addReaction(chatId: String, messageId: String, userId: String, emoji: String)
    suspend fun deleteForMe(chatId: String, messageId: String, userId: String)
    suspend fun deleteForEveryone(chatId: String, messageId: String, senderId: String): Result<Unit>
    suspend fun setTyping(chatId: String, userId: String, isTyping: Boolean)

    suspend fun setChatWallpaper(chatId: String, wallpaper: String): Result<Unit>
    suspend fun setDisappearingDuration(chatId: String, durationMillis: Long?): Result<Unit>
    suspend fun cleanupExpiredMessages(chatId: String): Result<Int>
    suspend fun clearChatForMe(chatId: String, userId: String): Result<Int>

    suspend fun togglePinChat(chatId: String, userId: String)
    suspend fun toggleMuteChat(chatId: String, userId: String)
    suspend fun muteChatFor(chatId: String, userId: String, durationMs: Long?)
    suspend fun toggleArchiveChat(chatId: String, userId: String)
    suspend fun toggleHideChat(chatId: String, userId: String)
    suspend fun toggleMarkUnread(chatId: String, userId: String)

    suspend fun updateGroupInfo(chatId: String, name: String, description: String): Result<Unit>
    suspend fun addGroupMembers(chatId: String, newMemberIds: List<String>): Result<Unit>
    suspend fun removeGroupMember(chatId: String, memberId: String): Result<Unit>
    suspend fun leaveGroup(chatId: String, memberId: String): Result<Unit>
}
