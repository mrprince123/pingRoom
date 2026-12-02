package com.example.pingroom.call.service

import com.example.pingroom.data.model.AudioRouteType
import com.example.pingroom.data.model.CallType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ActiveCallSummary(
    val callId: String = "",
    val partnerName: String = "",
    val callType: CallType = CallType.VIDEO,
    val isConnected: Boolean = false,
    val durationSeconds: Int = 0,
    val isMuted: Boolean = false,
    val audioRoute: AudioRouteType = AudioRouteType.SPEAKER,
    val isActive: Boolean = false
)

/**
 * Coordinates active call state and actions between CallActivity, CallService,
 * CallActionReceiver, and MainActivity's in-app mini-call banner.
 */
object ActiveCallBridge {

    private val _summary = MutableStateFlow(ActiveCallSummary())
    val summary: StateFlow<ActiveCallSummary> = _summary.asStateFlow()

    var onToggleMuteAction: (() -> Unit)? = null
    var onToggleSpeakerAction: (() -> Unit)? = null
    var onHangupAction: (() -> Unit)? = null

    fun update(transform: (ActiveCallSummary) -> ActiveCallSummary) {
        _summary.value = transform(_summary.value)
    }

    fun clear() {
        _summary.value = ActiveCallSummary()
        onToggleMuteAction = null
        onToggleSpeakerAction = null
        onHangupAction = null
    }
}
