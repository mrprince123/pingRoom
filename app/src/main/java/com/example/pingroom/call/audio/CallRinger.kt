package com.example.pingroom.call.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.pingroom.data.model.RingtoneMode

/**
 * Handles incoming call ringing/vibration, outgoing ringback tone, and soft gesture reaction chime.
 * Mirrors Velvet's CallRingerImpl.
 */
class CallRinger(context: Context) {

    enum class Mode { NONE, RING, BACK }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var mode = Mode.NONE
    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null
    private var ringbackRunnable: Runnable? = null

    private val vibrator: Vibrator? by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private val safetyStop = Runnable { stop() }

    fun startRinging(ringtoneMode: RingtoneMode = RingtoneMode.APP) {
        stop()
        if (ringtoneMode == RingtoneMode.SILENT) return
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        if (ringerMode == AudioManager.RINGER_MODE_SILENT) return

        mode = Mode.RING
        handler.postDelayed(safetyStop, MAX_RING_MS)

        vibratePattern()

        if (ringtoneMode != RingtoneMode.VIBRATE && ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    setDataSource(appContext, uri)
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                // Fallback tone if device lacks default ringtone
                startSoftToneLoop(ToneGenerator.TONE_PROP_BEEP2, 1600L)
            }
        }
    }

    fun startRingback() {
        stop()
        mode = Mode.BACK
        handler.postDelayed(safetyStop, MAX_RING_MS)
        startSoftToneLoop(ToneGenerator.TONE_SUP_RINGTONE, 3200L)
    }

    fun playReactionChime() {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 45)
            tg.startTone(ToneGenerator.TONE_PROP_ACK, 120)
            handler.postDelayed({ runCatching { tg.release() } }, 250L)
        } catch (_: Exception) {}
    }

    private fun startSoftToneLoop(toneType: Int, intervalMs: Long) {
        try {
            val stream = if (mode == Mode.BACK) AudioManager.STREAM_VOICE_CALL else AudioManager.STREAM_RING
            val volume = if (mode == Mode.BACK) 38 else 65
            toneGenerator = ToneGenerator(stream, volume)
            val runnable = object : Runnable {
                override fun run() {
                    if (mode == Mode.NONE) return
                    try {
                        toneGenerator?.startTone(toneType, 900)
                    } catch (_: Exception) {}
                    handler.postDelayed(this, intervalMs)
                }
            }
            ringbackRunnable = runnable
            handler.post(runnable)
        } catch (_: Exception) {}
    }

    private fun vibratePattern() {
        val v = vibrator ?: return
        val pattern = longArrayOf(0, 600, 900)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(pattern, 0)
            }
        } catch (_: Exception) {}
    }

    fun stop() {
        mode = Mode.NONE
        handler.removeCallbacks(safetyStop)
        ringbackRunnable?.let { handler.removeCallbacks(it) }
        ringbackRunnable = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        try {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        } catch (_: Exception) {}
        toneGenerator = null
        try {
            vibrator?.cancel()
        } catch (_: Exception) {}
    }

    companion object {
        private const val MAX_RING_MS = 65_000L
    }
}
