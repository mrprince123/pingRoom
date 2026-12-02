package com.example.pingroom.call.audio

import android.content.ContentValues
import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local consented call audio recorder saving recordings to Music/PingRoom.
 * Mirrors Velvet's consented call recording feature.
 */
class CallRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    var isRecording: Boolean = false
        private set
    var isPaused: Boolean = false
        private set

    fun start(partnerName: String): Result<String> {
        return try {
            stop()
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safeName = partnerName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "Call" }
            val fileName = "PingRoom_${safeName}_$timestamp.m4a"
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
                "PingRoom"
            ).apply { mkdirs() }
            val file = File(dir, fileName)
            outputFile = file

            @Suppress("DEPRECATION")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(96000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            isRecording = true
            isPaused = false
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            cleanup()
            Result.failure(e)
        }
    }

    fun pause() {
        if (!isRecording || isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                recorder?.pause()
                isPaused = true
            }
        }
    }

    fun resume() {
        if (!isRecording || !isPaused) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                recorder?.resume()
                isPaused = false
            }
        }
    }

    fun stop(): String? {
        if (!isRecording && recorder == null) return null
        val path = outputFile?.absolutePath
        runCatching { recorder?.stop() }
        cleanup()
        if (path != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            exportToMusicCollection(File(path))
        }
        return path
    }

    private fun exportToMusicCollection(file: File) {
        if (!file.exists() || file.length() == 0L) return
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/PingRoom")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { inp -> inp.copyTo(out) }
            }
        }
    }

    private fun cleanup() {
        runCatching { recorder?.release() }
        recorder = null
        isRecording = false
        isPaused = false
    }
}
