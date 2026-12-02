package com.example.pingroom.call.vision

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class GesturePackState(
    val isInstalled: Boolean = false,
    val isDownloading: Boolean = false,
    val progress: Float = 0f,
    val sizeBytes: Long = 0L,
    val error: String? = null
)

enum class ReactionEffectType {
    FLOATING_THUMBS_UP,
    THUMBS_CELEBRATION,
    FLOATING_THUMBS_DOWN,
    FLOATING_HEARTS,
    PEACE_SPARKLE,
    PEACE_BOTH_HANDS,
    CONFETTI_BURST,
    ROCK_LIGHTNING
}

enum class RecognizedHandGesture(
    val mediapipeName: String,
    val label: String,
    val emoji: String,
    val effect: ReactionEffectType
) {
    THUMBS_UP("Thumb_Up", "Thumbs up", "👍", ReactionEffectType.FLOATING_THUMBS_UP),
    TWO_THUMBS_UP("Two_Thumbs_Up", "Two thumbs up", "👍", ReactionEffectType.THUMBS_CELEBRATION),
    THUMBS_DOWN("Thumb_Down", "Thumbs down", "👎", ReactionEffectType.FLOATING_THUMBS_DOWN),
    TWO_THUMBS_DOWN("Two_Thumbs_Down", "Two thumbs down", "👎", ReactionEffectType.FLOATING_THUMBS_DOWN),
    PEACE("Victory", "Peace sign", "✌️", ReactionEffectType.PEACE_SPARKLE),
    DOUBLE_PEACE("Double_Peace", "Double peace", "✌️", ReactionEffectType.PEACE_BOTH_HANDS),
    LOVE("ILoveYou", "Love you", "🤟", ReactionEffectType.FLOATING_HEARTS),
    HEART_HANDS("Heart_Hands", "Heart hands", "🫶", ReactionEffectType.FLOATING_HEARTS),
    ROCK_ON("Rock_On", "Rock on", "🤘", ReactionEffectType.ROCK_LIGHTNING),
    FINGERS_CROSSED("Fingers_Crossed", "Fingers crossed", "🤞", ReactionEffectType.PEACE_SPARKLE),
    CLAPPING_HANDS("Clapping_Hands", "Clapping", "👏", ReactionEffectType.CONFETTI_BURST),
    BOTH_HANDS_OPEN("Both_Hands_Open", "Both hands open", "🙌", ReactionEffectType.CONFETTI_BURST),
    WAVE("Open_Palm", "Wave", "👋", ReactionEffectType.CONFETTI_BURST),
    FIST("Closed_Fist", "Fist bump", "✊", ReactionEffectType.THUMBS_CELEBRATION),
    POINT_UP("Pointing_Up", "Pointing up", "☝️", ReactionEffectType.PEACE_SPARKLE);

    companion object {
        fun fromMediaPipe(name: String): RecognizedHandGesture? =
            entries.firstOrNull {
                it.mediapipeName.equals(name, ignoreCase = true) ||
                    it.name.equals(name, ignoreCase = true)
            }
    }
}

/**
 * Manages the on-demand MediaPipe hand gesture recognizer model (~8 MB),
 * matching Velvet's gesture pack download & storage behaviour.
 */
object GesturePackManager {

    private const val MODEL_URL =
        "https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/latest/gesture_recognizer.task"
    private const val MODEL_FILENAME = "gesture_recognizer.task"
    private const val PART_FILENAME = "gesture_recognizer.task.part"

    private val _state = MutableStateFlow(GesturePackState())
    val state: StateFlow<GesturePackState> = _state.asStateFlow()

    fun modelFile(context: Context): File =
        File(context.applicationContext.filesDir, MODEL_FILENAME)

    fun refreshStatus(context: Context) {
        val f = modelFile(context)
        val ok = f.exists() && f.length() > 1_000_000L
        _state.value = _state.value.copy(
            isInstalled = ok,
            sizeBytes = if (ok) f.length() else 0L
        )
    }

    suspend fun downloadPack(context: Context): Result<File> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val target = modelFile(appCtx)
        if (target.exists() && target.length() > 1_000_000L) {
            refreshStatus(appCtx)
            return@withContext Result.success(target)
        }

        val partFile = File(appCtx.filesDir, PART_FILENAME)
        _state.value = GesturePackState(isInstalled = false, isDownloading = true, progress = 0f, error = null)

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            conn.connect()
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Download failed (HTTP ${conn.responseCode})")
            }
            val total = conn.contentLengthLong.coerceAtLeast(8_000_000L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        _state.value = _state.value.copy(
                            isDownloading = true,
                            progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
                        )
                    }
                }
            }
            if (target.exists()) target.delete()
            if (!partFile.renameTo(target)) {
                partFile.copyTo(target, overwrite = true)
                partFile.delete()
            }
            _state.value = GesturePackState(
                isInstalled = true,
                isDownloading = false,
                progress = 1f,
                sizeBytes = target.length(),
                error = null
            )
            Result.success(target)
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            _state.value = GesturePackState(
                isInstalled = false,
                isDownloading = false,
                progress = 0f,
                error = e.message ?: "Could not download gesture pack"
            )
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    fun removePack(context: Context) {
        val appCtx = context.applicationContext
        runCatching { modelFile(appCtx).delete() }
        runCatching { File(appCtx.filesDir, PART_FILENAME).delete() }
        _state.value = GesturePackState(isInstalled = false, isDownloading = false, progress = 0f, sizeBytes = 0L)
    }
}
