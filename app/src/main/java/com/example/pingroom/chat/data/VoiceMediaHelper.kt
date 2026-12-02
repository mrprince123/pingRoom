package com.example.pingroom.chat.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.util.Base64
import java.io.File

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            stopAndDiscard()
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            @Suppress("DEPRECATION")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(64000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            startMs = System.currentTimeMillis()
            true
        } catch (_: Exception) {
            stopAndDiscard()
            false
        }
    }

    fun stopAndGetFile(): Pair<File, Int>? {
        val file = outputFile ?: return null
        val durationSec = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(1)
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        return if (file.exists() && file.length() > 512L) file to durationSec else null
    }

    fun stopAndDiscard() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { outputFile?.delete() }
        outputFile = null
    }
}

object AudioPlayerHelper {
    private var player: MediaPlayer? = null
    private var currentPlayingId: String? = null
    private var currentSpeed: Float = 1.0f

    fun playOrToggle(
        context: Context,
        messageId: String,
        source: String,
        speed: Float = currentSpeed,
        onCompletion: () -> Unit = {}
    ): Boolean {
        if (currentPlayingId == messageId && player?.isPlaying == true) {
            stop()
            return false
        }
        stop()
        return try {
            val dataSourcePath: String = if (source.startsWith("data:")) {
                val base64Part = source.substringAfter("base64,", "")
                val bytes = Base64.decode(base64Part, Base64.DEFAULT)
                val temp = File(context.cacheDir, "play_$messageId.m4a")
                temp.writeBytes(bytes)
                temp.absolutePath
            } else {
                source
            }
            val mp = MediaPlayer().apply {
                setDataSource(dataSourcePath)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    playbackParams = PlaybackParams().setSpeed(speed)
                }
                setOnCompletionListener {
                    currentPlayingId = null
                    runCatching { release() }
                    player = null
                    onCompletion()
                }
                start()
            }
            player = mp
            currentPlayingId = messageId
            currentSpeed = speed
            true
        } catch (_: Exception) {
            stop()
            false
        }
    }

    fun setSpeed(speed: Float) {
        currentSpeed = speed
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                player?.let {
                    if (it.isPlaying) {
                        it.playbackParams = PlaybackParams().setSpeed(speed)
                    }
                }
            }
        }
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        currentPlayingId = null
    }
}
