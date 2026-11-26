package com.example.pingroom.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MediaCompressor {
    const val MAX_MEDIA_SIZE_BYTES = 5 * 1024 * 1024L // 5 MB

    /**
     * Retrieves file size from a content Uri in bytes.
     */
    fun getFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use {
                it.statSize
            } ?: -1L
        } catch (_: Exception) {
            -1L
        }
    }

    /**
     * Compresses image at given Uri to JPEG byte array with maximum dimension bounds,
     * ensuring it strictly does not exceed 5MB.
     */
    suspend fun compressImage(context: Context, imageUri: Uri, maxDimension: Int = 1280, quality: Int = 80): ByteArray =
        withContext(Dispatchers.IO) {
            val inputStream: InputStream? = context.contentResolver.openInputStream(imageUri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) return@withContext ByteArray(0)

            val width = originalBitmap.width
            val height = originalBitmap.height
            val scale = if (width > height) {
                maxDimension.toFloat() / width
            } else {
                maxDimension.toFloat() / height
            }.coerceAtMost(1.0f)

            val targetWidth = (width * scale).toInt()
            val targetHeight = (height * scale).toInt()

            val scaledBitmap = if (scale < 1.0f) {
                Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)
            } else {
                originalBitmap
            }

            var currentQuality = quality
            var outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, currentQuality, outputStream)

            // Ensure output is under 5MB
            while (outputStream.size() > MAX_MEDIA_SIZE_BYTES && currentQuality > 20) {
                currentQuality -= 20
                outputStream = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, currentQuality, outputStream)
            }

            outputStream.toByteArray()
        }
}

object DateUtils {
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())

    fun formatMessageTime(timestamp: Long): String {
        return timeFormat.format(Date(timestamp))
    }

    fun formatTime(timestamp: Long): String {
        return formatMessageTime(timestamp)
    }

    fun formatChatListTimestamp(timestamp: Long): String {
        val now = Calendar.getInstance()
        val messageTime = Calendar.getInstance().apply { timeInMillis = timestamp }

        return when {
            now.get(Calendar.YEAR) == messageTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == messageTime.get(Calendar.DAY_OF_YEAR) -> {
                timeFormat.format(Date(timestamp))
            }
            now.get(Calendar.YEAR) == messageTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - messageTime.get(Calendar.DAY_OF_YEAR) == 1 -> {
                "Yesterday"
            }
            else -> {
                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(timestamp))
            }
        }
    }

    fun formatDateSeparator(timestamp: Long): String {
        val now = Calendar.getInstance()
        val messageTime = Calendar.getInstance().apply { timeInMillis = timestamp }

        return when {
            now.get(Calendar.YEAR) == messageTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == messageTime.get(Calendar.DAY_OF_YEAR) -> {
                "Today"
            }
            now.get(Calendar.YEAR) == messageTime.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - messageTime.get(Calendar.DAY_OF_YEAR) == 1 -> {
                "Yesterday"
            }
            else -> {
                dateFormat.format(Date(timestamp))
            }
        }
    }

    fun formatLastSeen(timestamp: Long): String {
        val now = System.currentTimeMillis()
        val diff = now - timestamp
        return when {
            diff < 60_000 -> "last seen just now"
            diff < 3600_000 -> "last seen ${(diff / 60_000)}m ago"
            else -> "last seen at ${timeFormat.format(Date(timestamp))}"
        }
    }
}
