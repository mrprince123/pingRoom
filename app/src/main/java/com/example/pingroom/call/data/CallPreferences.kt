package com.example.pingroom.call.data

import android.content.Context
import android.content.SharedPreferences
import com.example.pingroom.data.model.AudioRouteType
import com.example.pingroom.data.model.CallQualityPreset
import com.example.pingroom.data.model.GestureSensitivity
import com.example.pingroom.data.model.RingtoneMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CallSettingsState(
    val qualityPreset: CallQualityPreset = CallQualityPreset.AUTO,
    val adaptiveQuality: Boolean = true,
    val lowDataMode: Boolean = false,
    val defaultAudioRoute: AudioRouteType = AudioRouteType.SPEAKER,
    val ringtoneMode: RingtoneMode = RingtoneMode.APP,
    val ringTimeoutSec: Int = 45,
    val echoCancellation: Boolean = true,
    val noiseSuppression: Boolean = true,
    val allowAddedToCalls: Boolean = true,
    val backgroundBlurDefault: Boolean = false,
    val mirrorSelfView: Boolean = true,
    val autoPipOnLeave: Boolean = true,
    val allowCallRecordingWithConsent: Boolean = true,
    val gestureReactionsEnabled: Boolean = true,
    val gestureSensitivity: GestureSensitivity = GestureSensitivity.MEDIUM,
    val gestureCooldownSec: Int = 3,
    val reactionAnimationsEnabled: Boolean = true,
    val reactionSoundsEnabled: Boolean = true
)

class CallPreferencesStore private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("pingroom_call_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<CallSettingsState> = _state.asStateFlow()

    private fun loadState(): CallSettingsState {
        val presetName = prefs.getString("quality_preset", CallQualityPreset.AUTO.name)
        val preset = runCatching { CallQualityPreset.valueOf(presetName ?: "") }
            .getOrDefault(CallQualityPreset.AUTO)

        val routeName = prefs.getString("default_audio_route", AudioRouteType.SPEAKER.name)
        val route = runCatching { AudioRouteType.valueOf(routeName ?: "") }
            .getOrDefault(AudioRouteType.SPEAKER)

        val ringName = prefs.getString("ringtone_mode", RingtoneMode.APP.name)
        val ring = runCatching { RingtoneMode.valueOf(ringName ?: "") }
            .getOrDefault(RingtoneMode.APP)

        val sensName = prefs.getString("gesture_sensitivity", GestureSensitivity.MEDIUM.name)
        val sens = runCatching { GestureSensitivity.valueOf(sensName ?: "") }
            .getOrDefault(GestureSensitivity.MEDIUM)

        return CallSettingsState(
            qualityPreset = preset,
            adaptiveQuality = prefs.getBoolean("adaptive_quality", true),
            lowDataMode = prefs.getBoolean("low_data_mode", false),
            defaultAudioRoute = route,
            ringtoneMode = ring,
            ringTimeoutSec = prefs.getInt("ring_timeout_sec", 45),
            echoCancellation = prefs.getBoolean("echo_cancellation", true),
            noiseSuppression = prefs.getBoolean("noise_suppression", true),
            allowAddedToCalls = prefs.getBoolean("allow_added_to_calls", true),
            backgroundBlurDefault = prefs.getBoolean("background_blur_default", false),
            mirrorSelfView = prefs.getBoolean("mirror_self_view", true),
            autoPipOnLeave = prefs.getBoolean("auto_pip_on_leave", true),
            allowCallRecordingWithConsent = prefs.getBoolean("allow_call_recording", true),
            gestureReactionsEnabled = prefs.getBoolean("gesture_reactions_enabled", true),
            gestureSensitivity = sens,
            gestureCooldownSec = prefs.getInt("gesture_cooldown_sec", 3),
            reactionAnimationsEnabled = prefs.getBoolean("reaction_animations", true),
            reactionSoundsEnabled = prefs.getBoolean("reaction_sounds", true)
        )
    }

    fun update(transform: (CallSettingsState) -> CallSettingsState) {
        val next = transform(_state.value)
        _state.value = next
        prefs.edit()
            .putString("quality_preset", next.qualityPreset.name)
            .putBoolean("adaptive_quality", next.adaptiveQuality)
            .putBoolean("low_data_mode", next.lowDataMode)
            .putString("default_audio_route", next.defaultAudioRoute.name)
            .putString("ringtone_mode", next.ringtoneMode.name)
            .putInt("ring_timeout_sec", next.ringTimeoutSec)
            .putBoolean("echo_cancellation", next.echoCancellation)
            .putBoolean("noise_suppression", next.noiseSuppression)
            .putBoolean("allow_added_to_calls", next.allowAddedToCalls)
            .putBoolean("background_blur_default", next.backgroundBlurDefault)
            .putBoolean("mirror_self_view", next.mirrorSelfView)
            .putBoolean("auto_pip_on_leave", next.autoPipOnLeave)
            .putBoolean("allow_call_recording", next.allowCallRecordingWithConsent)
            .putBoolean("gesture_reactions_enabled", next.gestureReactionsEnabled)
            .putString("gesture_sensitivity", next.gestureSensitivity.name)
            .putInt("gesture_cooldown_sec", next.gestureCooldownSec)
            .putBoolean("reaction_animations", next.reactionAnimationsEnabled)
            .putBoolean("reaction_sounds", next.reactionSoundsEnabled)
            .apply()
    }

    fun effectivePreset(): CallQualityPreset {
        val current = _state.value
        return if (current.lowDataMode) CallQualityPreset.SAVER else current.qualityPreset
    }

    companion object {
        @Volatile
        private var instance: CallPreferencesStore? = null

        fun get(context: Context): CallPreferencesStore {
            return instance ?: synchronized(this) {
                instance ?: CallPreferencesStore(context).also { instance = it }
            }
        }
    }
}
