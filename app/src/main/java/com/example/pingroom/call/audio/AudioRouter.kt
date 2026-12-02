package com.example.pingroom.call.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.example.pingroom.data.model.AudioRouteType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages call audio routing across Earpiece, Speakerphone, Wired Headset, and Bluetooth.
 * Mirrors Velvet's AudioRouterImpl architecture.
 */
class AudioRouter(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _availableRoutes = MutableStateFlow<List<AudioRouteType>>(listOf(AudioRouteType.EARPIECE, AudioRouteType.SPEAKER))
    val availableRoutes: StateFlow<List<AudioRouteType>> = _availableRoutes.asStateFlow()

    private val _currentRoute = MutableStateFlow(AudioRouteType.EARPIECE)
    val currentRoute: StateFlow<AudioRouteType> = _currentRoute.asStateFlow()

    private var active = false
    private var previousMode = AudioManager.MODE_NORMAL
    private var previousSpeaker = false
    private var userChosenRoute: AudioRouteType? = null
    private var defaultOnSpeaker = false
    private var focusRequest: AudioFocusRequest? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }
    }

    fun start(startOnSpeaker: Boolean, preferredRoute: AudioRouteType? = null) {
        val am = audioManager ?: return
        if (!active) {
            active = true
            previousMode = am.mode
            @Suppress("DEPRECATION")
            previousSpeaker = am.isSpeakerphoneOn
            defaultOnSpeaker = startOnSpeaker
            userChosenRoute = preferredRoute

            requestAudioFocus(am)
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            am.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }
        refreshRoutes()
    }

    fun setRoute(route: AudioRouteType) {
        userChosenRoute = route
        applyRoute(route)
    }

    fun toggleSpeaker() {
        val next = if (_currentRoute.value == AudioRouteType.SPEAKER) {
            val routes = _availableRoutes.value
            when {
                routes.contains(AudioRouteType.BLUETOOTH) -> AudioRouteType.BLUETOOTH
                routes.contains(AudioRouteType.WIRED_HEADSET) -> AudioRouteType.WIRED_HEADSET
                else -> AudioRouteType.EARPIECE
            }
        } else {
            AudioRouteType.SPEAKER
        }
        setRoute(next)
    }

    fun stop() {
        val am = audioManager ?: return
        if (!active) return
        active = false
        try {
            am.unregisterAudioDeviceCallback(deviceCallback)
        } catch (_: Exception) {}
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                am.clearCommunicationDevice()
            } catch (_: Exception) {}
        } else {
            @Suppress("DEPRECATION")
            try {
                am.stopBluetoothSco()
                am.isBluetoothScoOn = false
            } catch (_: Exception) {}
        }
        @Suppress("DEPRECATION")
        am.isSpeakerphoneOn = previousSpeaker
        am.mode = previousMode
        abandonAudioFocus(am)
        userChosenRoute = null
    }

    private fun refreshRoutes() {
        val am = audioManager ?: return
        val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val routes = mutableListOf<AudioRouteType>()

        val hasBluetooth = canUseBluetooth() && devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
        val hasWired = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val hasEarpiece = devices.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }

        if (hasBluetooth) routes.add(AudioRouteType.BLUETOOTH)
        if (hasWired) routes.add(AudioRouteType.WIRED_HEADSET)
        if (hasEarpiece) routes.add(AudioRouteType.EARPIECE)
        routes.add(AudioRouteType.SPEAKER)

        _availableRoutes.value = routes

        val target = when {
            userChosenRoute != null && routes.contains(userChosenRoute) -> userChosenRoute!!
            routes.contains(AudioRouteType.BLUETOOTH) -> AudioRouteType.BLUETOOTH
            routes.contains(AudioRouteType.WIRED_HEADSET) -> AudioRouteType.WIRED_HEADSET
            defaultOnSpeaker -> AudioRouteType.SPEAKER
            routes.contains(AudioRouteType.EARPIECE) -> AudioRouteType.EARPIECE
            else -> AudioRouteType.SPEAKER
        }
        applyRoute(target)
    }

    private fun applyRoute(route: AudioRouteType) {
        val am = audioManager ?: return
        _currentRoute.value = route

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val targetType = when (route) {
                AudioRouteType.BLUETOOTH -> AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                AudioRouteType.WIRED_HEADSET -> AudioDeviceInfo.TYPE_WIRED_HEADSET
                AudioRouteType.SPEAKER -> AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                AudioRouteType.EARPIECE -> AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            }
            val match = am.availableCommunicationDevices.firstOrNull {
                it.type == targetType ||
                    (route == AudioRouteType.BLUETOOTH && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET) ||
                    (route == AudioRouteType.WIRED_HEADSET && (it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_USB_HEADSET))
            }
            if (match != null) {
                try {
                    am.setCommunicationDevice(match)
                    return
                } catch (_: Exception) {}
            }
        }

        @Suppress("DEPRECATION")
        when (route) {
            AudioRouteType.BLUETOOTH -> {
                am.isSpeakerphoneOn = false
                if (canUseBluetooth()) {
                    try {
                        am.startBluetoothSco()
                        am.isBluetoothScoOn = true
                    } catch (_: Exception) {}
                }
            }
            AudioRouteType.SPEAKER -> {
                try {
                    am.stopBluetoothSco()
                    am.isBluetoothScoOn = false
                } catch (_: Exception) {}
                am.isSpeakerphoneOn = true
            }
            AudioRouteType.WIRED_HEADSET, AudioRouteType.EARPIECE -> {
                try {
                    am.stopBluetoothSco()
                    am.isBluetoothScoOn = false
                } catch (_: Exception) {}
                am.isSpeakerphoneOn = false
            }
        }
    }

    private fun canUseBluetooth(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun requestAudioFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .setOnAudioFocusChangeListener { }
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun abandonAudioFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }
}
