package com.example.pingroom.chat.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.pingroom.chat.data.ChatRepositoryImpl
import com.example.pingroom.settings.data.AppPreferencesStore
import com.example.pingroom.settings.data.ScheduledMessageItem
import java.util.concurrent.TimeUnit

class ScheduledMessageWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        val chatId = inputData.getString("chatId") ?: return Result.failure()
        val senderId = inputData.getString("senderId") ?: return Result.failure()
        val senderName = inputData.getString("senderName") ?: "User"
        val text = inputData.getString("text") ?: return Result.failure()

        val store = AppPreferencesStore.get(applicationContext)
        // Check if user cancelled the scheduled message before it fired
        if (store.scheduledMessages.value.none { it.id == id }) {
            return Result.success()
        }

        val res = ChatRepositoryImpl().sendTextMessage(
            chatId = chatId,
            senderId = senderId,
            senderName = senderName,
            text = text
        )
        return if (res.isSuccess) {
            store.removeScheduledMessage(id)
            Result.success()
        } else {
            Result.retry()
        }
    }

    companion object {
        fun schedule(context: Context, item: ScheduledMessageItem) {
            AppPreferencesStore.get(context).addScheduledMessage(item)
            val delayMs = (item.scheduledAt - System.currentTimeMillis()).coerceAtLeast(1_000L)
            val data = Data.Builder()
                .putString("id", item.id)
                .putString("chatId", item.chatId)
                .putString("senderId", item.senderId)
                .putString("senderName", item.senderName)
                .putString("text", item.text)
                .build()
            val req = OneTimeWorkRequestBuilder<ScheduledMessageWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork("sched_${item.id}", ExistingWorkPolicy.REPLACE, req)
        }

        fun cancel(context: Context, id: String) {
            AppPreferencesStore.get(context).removeScheduledMessage(id)
            WorkManager.getInstance(context).cancelUniqueWork("sched_$id")
        }
    }
}
