package com.example.pingroom.call.audio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Turns off the screen when the phone is held to the ear during earpiece audio calls.
 * Mirrors Velvet's ProximityControllerImpl.
 */
class ProximityController(context: Context) {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val proximitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

    private var wakeLock: PowerManager.WakeLock? = null
    private var enabled = false

    private val _isNear = MutableStateFlow(false)
    val isNear: StateFlow<Boolean> = _isNear.asStateFlow()

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val s = proximitySensor ?: return
            val distance = event?.values?.firstOrNull() ?: return
            val near = distance < s.maximumRange && distance < 5f
            _isNear.value = near
            if (near) acquireLock() else releaseLock()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    fun enable() {
        if (enabled || proximitySensor == null) return
        enabled = true
        sensorManager?.registerListener(listener, proximitySensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun disable() {
        if (!enabled) return
        enabled = false
        try {
            sensorManager?.unregisterListener(listener)
        } catch (_: Exception) {}
        _isNear.value = false
        releaseLock()
    }

    private fun acquireLock() {
        val pm = powerManager ?: return
        if (wakeLock == null) {
            if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                wakeLock = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "PingRoom:CallProximity")
                wakeLock?.setReferenceCounted(false)
            }
        }
        try {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(MAX_HOLD_MS)
            }
        } catch (_: Exception) {}
    }

    private fun releaseLock() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {}
    }

    companion object {
        private const val MAX_HOLD_MS = 2 * 60 * 60 * 1000L
    }
}
