package com.example.pingroom.call.ui

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddReaction
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PresentToAll
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WavingHand
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.pingroom.call.audio.CallRecorder
import com.example.pingroom.call.audio.CallRinger
import com.example.pingroom.call.data.CallPreferencesStore
import com.example.pingroom.call.data.CallRepository
import com.example.pingroom.call.data.RemoteCallEvent
import com.example.pingroom.call.data.WebRtcClient
import com.example.pingroom.call.service.ActiveCallBridge
import com.example.pingroom.call.service.CallService
import com.example.pingroom.call.vision.GesturePackManager
import com.example.pingroom.call.vision.ReactionEffectType
import com.example.pingroom.call.vision.RecognizedHandGesture
import com.example.pingroom.chat.data.ChatRepository
import com.example.pingroom.contacts.data.ContactsRepository
import com.example.pingroom.contacts.data.ContactsRepositoryImpl
import com.example.pingroom.data.model.AudioRouteType
import com.example.pingroom.data.model.CallQualityPreset
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.User
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.DarkSurfaceContainerHigh
import com.example.pingroom.ui.theme.OnlineBlue
import com.example.pingroom.ui.theme.OnlineGreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.PeerConnection
import org.webrtc.RendererCommon
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallScreen(
    callId: String,
    targetUid: String = "",
    partnerName: String,
    callType: CallType,
    isCaller: Boolean = true,
    currentUserId: String = "",
    currentUserName: String = "",
    callerPhotoUrl: String = "",
    receiverPhotoUrl: String = "",
    callRepository: CallRepository,
    chatRepository: ChatRepository? = null,
    contactsRepository: ContactsRepository = ContactsRepositoryImpl(),
    inPipMode: Boolean = false,
    onMinimizeCall: (() -> Unit)? = null,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefsStore = remember { CallPreferencesStore.get(context) }
    val callSettings by prefsStore.state.collectAsState()
    val gesturePackState by GesturePackManager.state.collectAsState()

    LaunchedEffect(Unit) {
        GesturePackManager.refreshStatus(context)
    }

    var activeCallType by remember { mutableStateOf(callType) }
    var callDurationSeconds by remember { mutableIntStateOf(0) }
    var isCallConnected by remember { mutableStateOf(false) }
    var callStatusText by remember { mutableStateOf(if (isCaller) "Calling…" else "Connecting…") }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    var hasSetRemoteAnswer by remember { mutableStateOf(false) }
    var hasAnsweredCall by remember { mutableStateOf(false) }
    var isCallTerminated by remember { mutableStateOf(false) }
    var isPeerInitialized by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(false) }
    var remoteMuted by remember { mutableStateOf(false) }
    var remoteVideoPaused by remember { mutableStateOf(false) }

    // Sheet & Dialog states
    var showMoreSheet by remember { mutableStateOf(false) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showReactionBar by remember { mutableStateOf(false) }
    var showAddParticipantSheet by remember { mutableStateOf(false) }
    var incomingVideoSwitchPrompt by remember { mutableStateOf(false) }
    var waitingForVideoSwitch by remember { mutableStateOf(false) }

    // Consented Recording state
    var incomingRecordingConsent by remember { mutableStateOf(false) }
    var waitingForRecordingConsent by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var remoteRecordingNotice by remember { mutableStateOf<String?>(null) }

    // Draggable PiP offset
    var selfPipOffsetX by remember { mutableFloatStateOf(0f) }
    var selfPipOffsetY by remember { mutableFloatStateOf(0f) }

    // Floating reactions
    val floatingReactions = remember { mutableStateListOf<ActiveReactionBurst>() }
    val callRinger = remember { CallRinger(context) }
    val callRecorder = remember { CallRecorder(context) }

    fun pushFloatingReaction(
        emoji: String,
        label: String,
        effect: ReactionEffectType = ReactionEffectType.FLOATING_THUMBS_UP,
        playSound: Boolean
    ) {
        floatingReactions.add(ActiveReactionBurst(emoji = emoji, label = label, effect = effect))
        if (playSound && callSettings.reactionSoundsEnabled) {
            callRinger.playReactionChime()
        }
    }

    var webRtcClientRef by remember { mutableStateOf<WebRtcClient?>(null) }
    var isSessionReadyInFirestore by remember(callId) { mutableStateOf(!isCaller) }
    val pendingOutgoingCandidates = remember(callId) { mutableListOf<IceCandidate>() }
    var lastLocalOfferSdp by remember(callId) { mutableStateOf<String?>(null) }
    var lastLocalAnswerSdp by remember(callId) { mutableStateOf<String?>(null) }

    val handleEndCall: (String) -> Unit = { reason ->
        if (!isCallTerminated) {
            isCallTerminated = true
            callRinger.stop()
            val savedPath = callRecorder.stop()
            if (savedPath != null) {
                Toast.makeText(context, "Recording saved to Music/PingRoom", Toast.LENGTH_SHORT).show()
            }
            val finalMetrics = webRtcClientRef?.qualityMetrics?.value
            CoroutineScope(Dispatchers.IO).launch {
                if (!isCallConnected && isCaller && reason == "TIMEOUT") {
                    callRepository.markMissed(callId)
                } else {
                    callRepository.endCall(
                        callId = callId,
                        durationSeconds = callDurationSeconds.toLong(),
                        metrics = finalMetrics,
                        endReason = reason
                    )
                }
                if (chatRepository != null && currentUserId.isNotBlank() && targetUid.isNotBlank()) {
                    val chatRes = chatRepository.getOrCreateDirectChat(currentUserId, targetUid)
                    val chat = chatRes.getOrNull()
                    if (chat != null) {
                        val resultLabel = when {
                            reason == "TIMEOUT" || reason == "MISSED" -> "Missed"
                            callDurationSeconds > 0 -> "Ended"
                            else -> "Cancelled"
                        }
                        chatRepository.sendCallLogMessage(
                            chatId = chat.id,
                            senderId = currentUserId,
                            senderName = currentUserName.ifBlank { "PingRoom User" },
                            callType = activeCallType,
                            durationSec = callDurationSeconds.toLong(),
                            callResult = resultLabel
                        )
                    }
                }
            }
            ActiveCallBridge.clear()
            onCallEnded()
        }
    }

    BackHandler {
        if (onMinimizeCall != null && isCallConnected) {
            onMinimizeCall()
        } else {
            handleEndCall("ENDED")
        }
    }

    val webRtcClient = remember {
        WebRtcClient(
            context = context,
            onIceCandidateGenerated = { iceCandidate ->
                coroutineScope.launch {
                    if (isSessionReadyInFirestore) {
                        callRepository.addCandidate(
                            callId = callId,
                            isCaller = isCaller,
                            sdpMid = iceCandidate.sdpMid ?: "",
                            sdpMLineIndex = iceCandidate.sdpMLineIndex,
                            sdp = iceCandidate.sdp
                        )
                    } else {
                        synchronized(pendingOutgoingCandidates) {
                            pendingOutgoingCandidates.add(iceCandidate)
                        }
                    }
                }
            },
            onGestureDetected = { gesture ->
                coroutineScope.launch(Dispatchers.Main) {
                    if (callSettings.reactionAnimationsEnabled) {
                        pushFloatingReaction(gesture.emoji, gesture.label, gesture.effect, playSound = true)
                    }
                    val payload = "${gesture.emoji}|${gesture.label}|${gesture.effect.name}"
                    webRtcClientRef?.sendCallEvent("REACTION", payload, currentUserName)
                    launch(Dispatchers.IO) {
                        callRepository.sendCallReaction(callId, payload, currentUserId)
                    }
                }
            },
            onRemoteEvent = { evt: RemoteCallEvent ->
                coroutineScope.launch(Dispatchers.Main) {
                    when (evt.type) {
                        "REACTION" -> {
                            val parts = evt.payload.split("|")
                            val emoji = parts.firstOrNull().orEmpty()
                            val label = parts.getOrNull(1).orEmpty()
                            val effect = parts.getOrNull(2)?.let { runCatching { ReactionEffectType.valueOf(it) }.getOrNull() }
                                ?: ReactionEffectType.FLOATING_THUMBS_UP
                            if (emoji.isNotBlank() && callSettings.reactionAnimationsEnabled) {
                                pushFloatingReaction(emoji, label, effect, playSound = true)
                            }
                        }
                        "MUTE_STATE" -> remoteMuted = evt.payload.toBoolean()
                        "VIDEO_STATE" -> remoteVideoPaused = !evt.payload.toBoolean()
                        "SWITCH_TO_VIDEO_REQ" -> incomingVideoSwitchPrompt = true
                        "SWITCH_TO_VIDEO_ACCEPT" -> {
                            waitingForVideoSwitch = false
                            activeCallType = CallType.VIDEO
                            webRtcClientRef?.enableVideoMidCall()
                            coroutineScope.launch {
                                val offer = webRtcClientRef?.createOffer()
                                if (offer != null) {
                                    lastLocalOfferSdp = offer.description
                                    callRepository.updateOfferSdp(callId, offer.description)
                                }
                                callRepository.updateCallType(callId, CallType.VIDEO)
                            }
                        }
                        "SWITCH_TO_VIDEO_DECLINE" -> {
                            waitingForVideoSwitch = false
                            Toast.makeText(context, "$partnerName declined video switch", Toast.LENGTH_SHORT).show()
                        }
                        "RECORD_REQ" -> incomingRecordingConsent = true
                        "RECORD_ACCEPT" -> {
                            waitingForRecordingConsent = false
                            val started = callRecorder.start(partnerName)
                            if (started.isSuccess) {
                                isRecording = true
                                isRecordingPaused = false
                                recordingSeconds = 0
                                webRtcClientRef?.sendCallEvent("RECORD_STATE", "ACTIVE", currentUserName)
                                coroutineScope.launch { callRepository.setRecordingActive(callId, currentUserId) }
                            } else {
                                Toast.makeText(context, "Couldn't start recording", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "RECORD_DECLINE" -> {
                            waitingForRecordingConsent = false
                            Toast.makeText(context, "$partnerName declined recording", Toast.LENGTH_SHORT).show()
                        }
                        "RECORD_STATE" -> {
                            remoteRecordingNotice = when (evt.payload) {
                                "ACTIVE" -> "${evt.senderName.ifBlank { partnerName }} is recording"
                                else -> null
                            }
                        }
                    }
                }
            }
        ).also { webRtcClientRef = it }
    }

    val isMuted by webRtcClient.isMuted.collectAsState()
    val isVideoEnabled by webRtcClient.isVideoEnabled.collectAsState()
    val isSpeakerOn by webRtcClient.isSpeakerOn.collectAsState()
    val hasRemoteVideo by webRtcClient.hasRemoteVideo.collectAsState()
    val isScreenSharing by webRtcClient.isScreenSharing.collectAsState()
    val isBlurEnabled by webRtcClient.isBlurEnabled.collectAsState()
    val isMirrored by webRtcClient.isMirrored.collectAsState()
    val availableRoutes by webRtcClient.availableAudioRoutes.collectAsState()
    val currentRoute by webRtcClient.currentAudioRoute.collectAsState()
    val qualityMetrics by webRtcClient.qualityMetrics.collectAsState()

    // Register notification / PiP control callbacks
    LaunchedEffect(Unit) {
        ActiveCallBridge.onHangupAction = { handleEndCall("ENDED") }
        ActiveCallBridge.onToggleMuteAction = { webRtcClient.toggleMute() }
        ActiveCallBridge.onToggleSpeakerAction = { webRtcClient.toggleSpeaker() }
    }

    // Permissions
    var hasMediaPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
                (callType == CallType.AUDIO ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        )
    }

    // Sync ActiveCallBridge & CallService ongoing notification
    LaunchedEffect(hasMediaPermissions, isCallConnected, callDurationSeconds, isMuted, currentRoute, activeCallType, isCallTerminated) {
        val mins = callDurationSeconds / 60
        val secs = callDurationSeconds % 60
        val timeText = String.format("%02d:%02d", mins, secs)
        val statusText = if (isCallConnected) timeText else callStatusText
        ActiveCallBridge.update {
            it.copy(
                callId = callId,
                partnerName = partnerName,
                callType = activeCallType,
                isConnected = isCallConnected,
                durationSeconds = callDurationSeconds,
                isMuted = isMuted,
                audioRoute = currentRoute,
                isActive = !isCallTerminated
            )
        }
        if (hasMediaPermissions && !isCallTerminated) {
            updateCallForegroundNotification(context, partnerName, activeCallType, statusText, isMuted, isSpeakerOn)
        }
    }

    // Screen share launcher
    val screenShareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val intent = Intent(context, CallService::class.java).apply {
                action = CallService.ACTION_ENABLE_SCREEN_SHARE
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
                else context.startService(intent)
            }
            if (!webRtcClient.startScreenShare(res.data!!)) {
                Toast.makeText(context, "Could not start screen sharing", Toast.LENGTH_SHORT).show()
            }
        }
    }

    var pendingVideoUpgradeOnCameraGrant by remember { mutableStateOf<(() -> Unit)?>(null) }
    val cameraUpgradeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingVideoUpgradeOnCameraGrant
        pendingVideoUpgradeOnCameraGrant = null
        if (granted) {
            action?.invoke()
        } else {
            Toast.makeText(context, "Camera permission is required for video", Toast.LENGTH_SHORT).show()
        }
    }

    fun runWithCameraPermission(onGranted: () -> Unit) {
        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (hasCam) {
            onGranted()
        } else {
            pendingVideoUpgradeOnCameraGrant = onGranted
            cameraUpgradeLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Media permission launcher
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val cameraGranted = grants[Manifest.permission.CAMERA]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
        val audioGranted = grants[Manifest.permission.RECORD_AUDIO]
            ?: (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
        val grantedForCall = audioGranted && (activeCallType == CallType.AUDIO || cameraGranted)
        if (grantedForCall) {
            hasMediaPermissions = true
            startForegroundService(context, partnerName, activeCallType)
        } else {
            Toast.makeText(context, "Camera and Microphone permissions are required", Toast.LENGTH_LONG).show()
            handleEndCall("CANCELLED")
        }
    }

    LaunchedEffect(Unit) {
        if (!isCaller) {
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.cancel(3001)
        }
        if (!hasMediaPermissions) {
            showPermissionRationale = true
        } else {
            startForegroundService(context, partnerName, activeCallType)
        }
    }

    // Initialize WebRTC Peer Connection & Signaling (waits for required permissions)
    LaunchedEffect(callId, hasMediaPermissions) {
        if (!hasMediaPermissions || isPeerInitialized) return@LaunchedEffect
        webRtcClient.initLocalMedia(activeCallType)
        webRtcClient.createPeerConnection(
            onPeerDisconnected = {
                handleEndCall("ENDED")
            }
        )
        isPeerInitialized = true

        if (isCaller) {
            if (targetUid.isBlank() || currentUserId.isBlank()) {
                Toast.makeText(context, "Unable to place call: missing account or recipient", Toast.LENGTH_SHORT).show()
                callStatusText = "Call Failed"
                handleEndCall("FAILED")
                return@LaunchedEffect
            }
            callRinger.startRingback()
            val offer = webRtcClient.createOffer()
            if (offer == null) {
                callStatusText = "Could not start call"
                handleEndCall("FAILED")
                return@LaunchedEffect
            }
            lastLocalOfferSdp = offer.description
            val result = callRepository.initiateCall(
                callId = callId,
                callerUid = currentUserId,
                callerName = currentUserName.ifBlank { "PingRoom User" },
                callerPhotoUrl = callerPhotoUrl,
                receiverUid = targetUid,
                receiverName = partnerName,
                receiverPhotoUrl = receiverPhotoUrl,
                type = activeCallType,
                offerSdp = offer.description
            )
            if (result.isFailure) {
                Toast.makeText(
                    context,
                    result.exceptionOrNull()?.localizedMessage ?: "Could not connect call signaling",
                    Toast.LENGTH_LONG
                ).show()
                callStatusText = "Call Failed"
                delay(1200)
                handleEndCall("FAILED")
            } else {
                isSessionReadyInFirestore = true
                val buffered = synchronized(pendingOutgoingCandidates) {
                    pendingOutgoingCandidates.toList().also { pendingOutgoingCandidates.clear() }
                }
                buffered.forEach { candidate ->
                    coroutineScope.launch {
                        if (!isCallTerminated) {
                            callRepository.addCandidate(
                                callId = callId,
                                isCaller = isCaller,
                                sdpMid = candidate.sdpMid ?: "",
                                sdpMLineIndex = candidate.sdpMLineIndex,
                                sdp = candidate.sdp
                            )
                        }
                    }
                }
            }
        }
    }

    // Reflect transient ICE disconnects / recoveries in the top status banner
    val iceConnectionState by webRtcClient.iceConnectionState.collectAsState()
    LaunchedEffect(iceConnectionState, isCallConnected) {
        if (isCallConnected) {
            callStatusText = when (iceConnectionState) {
                PeerConnection.IceConnectionState.DISCONNECTED -> "Reconnecting…"
                PeerConnection.IceConnectionState.CONNECTED,
                PeerConnection.IceConnectionState.COMPLETED -> "Connected"
                else -> callStatusText
            }
        }
    }

    // Outgoing Ring Timeout (Velvet Ring Timeout feature)
    LaunchedEffect(isCaller, isCallConnected, callSettings.ringTimeoutSec) {
        if (isCaller && !isCallConnected) {
            delay(callSettings.ringTimeoutSec * 1000L)
            if (!isCallConnected && !isCallTerminated) {
                callStatusText = "No answer"
                handleEndCall("TIMEOUT")
            }
        }
    }

    val session by remember(callId, isSessionReadyInFirestore) {
        if (isSessionReadyInFirestore) {
            callRepository.listenToCallSession(callId)
        } else {
            kotlinx.coroutines.flow.flowOf(null)
        }
    }.collectAsState(initial = null)

    // Handle Answer & Renegotiation SDP updates
    var lastRemoteAnswer by remember(callId) { mutableStateOf<String?>(null) }
    LaunchedEffect(session?.answerSdp, isPeerInitialized) {
        if (!isPeerInitialized) return@LaunchedEffect
        val answerSdp = session?.answerSdp
        if (!answerSdp.isNullOrBlank() && answerSdp != lastRemoteAnswer && answerSdp != lastLocalAnswerSdp) {
            lastRemoteAnswer = answerSdp
            hasSetRemoteAnswer = true
            if (!webRtcClient.setRemoteDescription(answerSdp, SessionDescription.Type.ANSWER)) {
                callStatusText = "Could not connect call"
                handleEndCall("FAILED")
            }
        }
    }

    // Handle Offer & Mid-call Renegotiation Offer (strictly after peerConnection is ready)
    var lastRemoteOffer by remember(callId) { mutableStateOf<String?>(null) }
    LaunchedEffect(session?.offerSdp, isPeerInitialized) {
        if (!isPeerInitialized) return@LaunchedEffect
        val offerSdp = session?.offerSdp
        if (!offerSdp.isNullOrBlank() && offerSdp != lastRemoteOffer && offerSdp != lastLocalOfferSdp) {
            lastRemoteOffer = offerSdp
            if (!hasAnsweredCall && !isCaller) {
                hasAnsweredCall = true
                webRtcClient.initLocalMedia(activeCallType)
            }
            if (!webRtcClient.setRemoteDescription(offerSdp, SessionDescription.Type.OFFER)) {
                callStatusText = "Could not answer call"
                handleEndCall("FAILED")
                return@LaunchedEffect
            }
            val answer = webRtcClient.createAnswer()
            if (answer == null) {
                callStatusText = "Could not answer call"
                handleEndCall("FAILED")
            } else {
                lastLocalAnswerSdp = answer.description
                if (!isCaller && !isCallConnected) {
                    if (callRepository.answerCall(callId, answer.description).isFailure) {
                        handleEndCall("FAILED")
                    }
                } else {
                    callRepository.updateAnswerSdp(callId, answer.description)
                }
            }
        }
    }

    // Firestore reaction fallback listener (ensures reactions render even if DataChannel is still connecting)
    var lastSyncedReactionAt by remember { mutableStateOf(0L) }
    LaunchedEffect(session?.lastReactionAt) {
        val ts = session?.lastReactionAt ?: 0L
        val payload = session?.lastReaction
        val by = session?.lastReactionBy
        if (ts > lastSyncedReactionAt && !payload.isNullOrBlank() && by != currentUserId) {
            lastSyncedReactionAt = ts
            val parts = payload.split("|")
            val emoji = parts.firstOrNull().orEmpty()
            val label = parts.getOrNull(1).orEmpty()
            val effect = parts.getOrNull(2)?.let { runCatching { ReactionEffectType.valueOf(it) }.getOrNull() }
                ?: ReactionEffectType.FLOATING_THUMBS_UP
            if (emoji.isNotBlank() && callSettings.reactionAnimationsEnabled) {
                pushFloatingReaction(emoji, label, effect, playSound = true)
            }
        }
    }

    // Sync call type upgrades from Firestore
    LaunchedEffect(session?.type) {
        val remoteType = session?.type ?: return@LaunchedEffect
        if (remoteType != activeCallType) {
            activeCallType = remoteType
            if (remoteType == CallType.VIDEO && !isVideoEnabled) {
                webRtcClient.enableVideoMidCall()
            }
        }
    }

    // Remote ICE Candidates
    val remoteCandidatesFlow = remember(callId, isCaller) {
        if (isCaller) callRepository.listenToReceiverCandidates(callId)
        else callRepository.listenToCallerCandidates(callId)
    }
    val remoteCandidates by remoteCandidatesFlow.collectAsState(initial = emptyList())
    val addedCandidates = remember { mutableSetOf<String>() }

    LaunchedEffect(remoteCandidates) {
        for (candidateMap in remoteCandidates) {
            val sdp = candidateMap["sdp"] as? String ?: continue
            val sdpMid = candidateMap["sdpMid"] as? String ?: ""
            val sdpMLineIndex = (candidateMap["sdpMLineIndex"] as? Number)?.toInt() ?: 0
            val key = "$sdpMid:$sdpMLineIndex:$sdp"
            if (!addedCandidates.contains(key)) {
                addedCandidates.add(key)
                webRtcClient.addIceCandidate(IceCandidate(sdpMid, sdpMLineIndex, sdp))
            }
        }
    }

    // Synchronize call status
    LaunchedEffect(session?.status) {
        when (session?.status) {
            CallSessionStatus.CALLING -> {
                callStatusText = if (isCaller) "Calling…" else "Incoming…"
            }
            CallSessionStatus.RINGING -> {
                callStatusText = "Ringing…"
            }
            CallSessionStatus.CONNECTED -> {
                callRinger.stop()
                callStatusText = "Connected"
                isCallConnected = true
            }
            CallSessionStatus.DECLINED -> {
                callRinger.stop()
                callStatusText = "Call Declined"
                isCallConnected = false
                isCallTerminated = true
                delay(300)
                ActiveCallBridge.clear()
                onCallEnded()
            }
            CallSessionStatus.MISSED -> {
                callRinger.stop()
                callStatusText = "Missed Call"
                isCallConnected = false
                isCallTerminated = true
                delay(300)
                ActiveCallBridge.clear()
                onCallEnded()
            }
            CallSessionStatus.ENDED -> {
                callRinger.stop()
                callStatusText = "Call Ended"
                isCallConnected = false
                isCallTerminated = true
                delay(300)
                ActiveCallBridge.clear()
                onCallEnded()
            }
            CallSessionStatus.RECONNECTING -> {
                callStatusText = "Reconnecting…"
            }
            else -> {}
        }
    }

    // Call Duration Timer + Stats Polling (every 2 seconds, matching Velvet)
    LaunchedEffect(isCallConnected) {
        if (isCallConnected) {
            var tick = 0
            while (true) {
                delay(1000)
                callDurationSeconds++
                if (isRecording && !isRecordingPaused) recordingSeconds++
                tick++
                if (tick % 2 == 0) {
                    webRtcClient.pollStats()
                }
            }
        }
    }

    // Expire floating reactions after 2.4s
    LaunchedEffect(floatingReactions.size) {
        if (floatingReactions.isNotEmpty()) {
            delay(2400)
            if (floatingReactions.isNotEmpty()) {
                floatingReactions.removeAt(0)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            callRinger.stop()
            callRecorder.stop()
            if (!isCallTerminated) {
                CoroutineScope(Dispatchers.IO).launch {
                    callRepository.endCall(callId, callDurationSeconds.toLong())
                }
            }
            webRtcClient.close()
            stopForegroundService(context)
            ActiveCallBridge.clear()
        }
    }

    val mins = callDurationSeconds / 60
    val secs = callDurationSeconds % 60
    val timerString = String.format("%02d:%02d", mins, secs)

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "scale1"
    )
    val pulseAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "alpha1"
    )
    val pulseScale2 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(1800, delayMillis = 400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "scale2"
    )
    val pulseAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(1800, delayMillis = 400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "alpha2"
    )

    // Root Call UI
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF061419))
            .clickable(enabled = !inPipMode) { controlsVisible = !controlsVisible }
    ) {
        if (activeCallType == CallType.VIDEO && (isVideoEnabled || hasRemoteVideo)) {
            if (isGridView && !inPipMode) {
                // Split Grid View (Partner top half, Self bottom half)
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).apply {
                                    init(webRtcClient.eglBase.eglBaseContext, null)
                                    setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                    setEnableHardwareScaler(true)
                                    webRtcClient.setRemoteRenderer(this)
                                }
                            },
                            onRelease = { webRtcClient.detachRemoteRenderer(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).apply {
                                    init(webRtcClient.eglBase.eglBaseContext, null)
                                    setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                    setEnableHardwareScaler(true)
                                    setZOrderMediaOverlay(true)
                                    webRtcClient.setLocalRenderer(this)
                                }
                            },
                            onRelease = { webRtcClient.detachLocalRenderer(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                // Speaker View (Full-screen remote + Draggable Self-View PiP)
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(webRtcClient.eglBase.eglBaseContext, null)
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            setEnableHardwareScaler(true)
                            webRtcClient.setRemoteRenderer(this)
                        }
                    },
                    onRelease = { webRtcClient.detachRemoteRenderer(it) },
                    modifier = Modifier.fillMaxSize()
                )

                if (!isCallConnected || !hasRemoteVideo || remoteVideoPaused) {
                    CallConnectingOverlay(
                        partnerName = partnerName,
                        partnerPhoto = receiverPhotoUrl,
                        isCallConnected = isCallConnected,
                        statusLabel = when {
                            remoteVideoPaused && isCallConnected -> "Their video is paused"
                            isCallConnected -> "Connecting video feed…"
                            else -> callStatusText
                        },
                        pulseScale1 = pulseScale1,
                        pulseAlpha1 = pulseAlpha1,
                        pulseScale2 = pulseScale2,
                        pulseAlpha2 = pulseAlpha2,
                        compact = inPipMode
                    )
                }

                if (!inPipMode && isVideoEnabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 64.dp, end = 16.dp)
                            .offset { IntOffset(selfPipOffsetX.roundToInt(), selfPipOffsetY.roundToInt()) }
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    selfPipOffsetX = (selfPipOffsetX + dragAmount.x).coerceIn(-650f, 40f)
                                    selfPipOffsetY = (selfPipOffsetY + dragAmount.y).coerceIn(-40f, 950f)
                                }
                            }
                            .size(width = 114.dp, height = 162.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(2.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .clickable { webRtcClient.toggleMirror() }
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                SurfaceViewRenderer(ctx).apply {
                                    init(webRtcClient.eglBase.eglBaseContext, null)
                                    setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                    setEnableHardwareScaler(true)
                                    setZOrderMediaOverlay(true)
                                    webRtcClient.setLocalRenderer(this)
                                }
                            },
                            onRelease = { webRtcClient.detachLocalRenderer(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(9999.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("You")
                                    if (isBlurEnabled) append(" · Blur")
                                    if (callSettings.gestureReactionsEnabled && gesturePackState.isInstalled) append(" · 👋")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Audio Call Experience
            CallAudioBackground(
                partnerName = partnerName,
                partnerPhoto = receiverPhotoUrl,
                isCallConnected = isCallConnected,
                statusText = if (isCallConnected) timerString else callStatusText,
                pulseScale1 = pulseScale1,
                pulseAlpha1 = pulseAlpha1,
                pulseScale2 = pulseScale2,
                pulseAlpha2 = pulseAlpha2,
                compact = inPipMode
            )
        }

        // Rich Animated Reaction Particle Overlay
        ReactionEffectsOverlay(reactions = floatingReactions)

        // Everything below is hidden when in native Android PiP mode
        if (!inPipMode) {
            // Top Gradient Scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)))
            )

            // Top Call Header Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (onMinimizeCall != null) onMinimizeCall() else handleEndCall("ENDED")
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Minimise call",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    // Top Status Pill
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Color.Black.copy(alpha = 0.6f))
                            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(9999.dp))
                            .clickable { showStatsSheet = true }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isCallConnected) OnlineGreen else Color(0xFFFFB74D))
                        )
                        Text(
                            text = if (isCallConnected) "$partnerName · $timerString" else "$partnerName · $callStatusText",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (isRecording) {
                            val rMin = recordingSeconds / 60
                            val rSec = recordingSeconds % 60
                            Text(
                                text = "● REC ${String.format("%02d:%02d", rMin, rSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFF5252),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeCallType == CallType.VIDEO) {
                            IconButton(
                                onClick = { isGridView = !isGridView },
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (isGridView) OnlineBlue.copy(alpha = 0.7f) else Color.Black.copy(alpha = 0.5f))
                            ) {
                                Icon(Icons.Default.GridView, contentDescription = "Grid / Speaker view", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(
                            onClick = { controlsVisible = !controlsVisible },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = "Toggle controls", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                // Weak Connection / Screen Sharing / Recording Banners
                if (qualityMetrics.isWeakConnection && isCallConnected) {
                    StatusChipBanner(
                        text = "Your connection is weak (${qualityMetrics.rttMs} ms · ${qualityMetrics.packetLossPct.toInt()}% loss)",
                        containerColor = Color(0xFFD97706).copy(alpha = 0.9f)
                    )
                }
                if (isScreenSharing) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(9999.dp))
                            .background(Color(0xFF0284C7))
                            .clickable { webRtcClient.stopScreenShare() }
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.StopScreenShare, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("You are sharing your screen · Tap to stop", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                remoteRecordingNotice?.let { notice ->
                    StatusChipBanner(text = "● $notice", containerColor = Color(0xFFDC2626).copy(alpha = 0.9f))
                }
                if (remoteMuted && isCallConnected) {
                    StatusChipBanner(text = "$partnerName is muted", containerColor = Color.Black.copy(alpha = 0.65f))
                }
                if (gesturePackState.isDownloading) {
                    StatusChipBanner(
                        text = "Downloading gesture pack… ${(gesturePackState.progress * 100).toInt()}%",
                        containerColor = Color(0xFF0B6E8C)
                    )
                }
                if (waitingForVideoSwitch) {
                    StatusChipBanner(text = "Asking $partnerName to switch to video…", containerColor = Color(0xFF0B6E8C))
                }
                if (waitingForRecordingConsent) {
                    StatusChipBanner(text = "Asking $partnerName to allow recording…", containerColor = Color(0xFF0B6E8C))
                }
            }

            // Bottom Gradient Scrim
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
            )

            // Bottom Quick Reaction Picker + Controls Dock
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(visible = showReactionBar) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(Color(0xFF16252B).copy(alpha = 0.95f))
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(9999.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(
                                RecognizedHandGesture.THUMBS_UP,
                                RecognizedHandGesture.LOVE,
                                RecognizedHandGesture.PEACE,
                                RecognizedHandGesture.TWO_THUMBS_UP,
                                RecognizedHandGesture.CLAPPING_HANDS,
                                RecognizedHandGesture.ROCK_ON,
                                RecognizedHandGesture.THUMBS_DOWN
                            ).forEach { gesture ->
                                Text(
                                    text = gesture.emoji,
                                    fontSize = 24.sp,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            pushFloatingReaction(gesture.emoji, gesture.label, gesture.effect, playSound = true)
                                            val payload = "${gesture.emoji}|${gesture.label}|${gesture.effect.name}"
                                            webRtcClient.sendCallEvent("REACTION", payload, currentUserName)
                                            coroutineScope.launch(Dispatchers.IO) {
                                                callRepository.sendCallReaction(callId, payload, currentUserId)
                                            }
                                            showReactionBar = false
                                        }
                                        .padding(4.dp)
                                )
                            }
                        }
                    }

                    // Streamlined Quick Effect Pills (Blur, Reactions, Gestures)
                    if (activeCallType == CallType.VIDEO) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickPillChip(
                                icon = Icons.Default.BlurOn,
                                label = if (isBlurEnabled) "Blur On" else "Blur",
                                active = isBlurEnabled,
                                onClick = { webRtcClient.toggleBackgroundBlur() }
                            )
                            QuickPillChip(
                                icon = Icons.Default.AddReaction,
                                label = "React",
                                active = showReactionBar,
                                onClick = { showReactionBar = !showReactionBar }
                            )
                            QuickPillChip(
                                icon = Icons.Default.WavingHand,
                                label = when {
                                    gesturePackState.isDownloading -> "${(gesturePackState.progress * 100).toInt()}%"
                                    callSettings.gestureReactionsEnabled && gesturePackState.isInstalled -> "Gestures On"
                                    else -> "Gestures"
                                },
                                active = callSettings.gestureReactionsEnabled && gesturePackState.isInstalled,
                                onClick = {
                                    if (!gesturePackState.isInstalled && !gesturePackState.isDownloading) {
                                        prefsStore.update { it.copy(gestureReactionsEnabled = true) }
                                        coroutineScope.launch {
                                            val res = GesturePackManager.downloadPack(context)
                                            if (res.isSuccess) {
                                                webRtcClient.refreshGesturePack()
                                                webRtcClient.setGestureDetectionEnabled(true, callSettings.gestureSensitivity, callSettings.gestureCooldownSec)
                                                Toast.makeText(context, "Gesture pack ready!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } else if (gesturePackState.isInstalled) {
                                        val next = !callSettings.gestureReactionsEnabled
                                        prefsStore.update { it.copy(gestureReactionsEnabled = next) }
                                        webRtcClient.setGestureDetectionEnabled(next, callSettings.gestureSensitivity, callSettings.gestureCooldownSec)
                                    }
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(32.dp))
                            .background(Color(0xFF16252B).copy(alpha = 0.95f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(32.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Mute Mic
                        CallDockButton(
                            icon = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            label = "Mute",
                            containerColor = if (isMuted) CallDecline else DarkSurfaceContainerHigh,
                            onClick = { webRtcClient.toggleMute() }
                        )

                        // Audio Route (Bluetooth / Speaker / Earpiece / Wired)
                        val routeIcon = when (currentRoute) {
                            AudioRouteType.BLUETOOTH -> Icons.Default.BluetoothAudio
                            AudioRouteType.WIRED_HEADSET -> Icons.Default.Headset
                            AudioRouteType.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
                            AudioRouteType.EARPIECE -> Icons.Default.PhoneInTalk
                        }
                        CallDockButton(
                            icon = routeIcon,
                            label = currentRoute.label.substringBefore(" "),
                            containerColor = if (currentRoute == AudioRouteType.SPEAKER || currentRoute == AudioRouteType.BLUETOOTH) MaterialTheme.colorScheme.primary else DarkSurfaceContainerHigh,
                            onClick = { showAudioRouteSheet = true }
                        )

                        // Video Toggle / Switch to Video
                        if (activeCallType == CallType.VIDEO) {
                            CallDockButton(
                                icon = if (isVideoEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                label = "Video",
                                containerColor = if (!isVideoEnabled) CallDecline else DarkSurfaceContainerHigh,
                                onClick = { webRtcClient.toggleVideo() }
                            )
                            CallDockButton(
                                icon = Icons.Default.FlipCameraAndroid,
                                label = "Flip",
                                containerColor = DarkSurfaceContainerHigh,
                                onClick = { webRtcClient.flipCamera() }
                            )
                        } else {
                            CallDockButton(
                                icon = Icons.Default.Videocam,
                                label = "Video",
                                containerColor = DarkSurfaceContainerHigh,
                                onClick = {
                                    if (!isCallConnected) {
                                        Toast.makeText(context, "Wait until call connects", Toast.LENGTH_SHORT).show()
                                    } else {
                                        runWithCameraPermission {
                                            val sent = webRtcClient.sendCallEvent("SWITCH_TO_VIDEO_REQ", "", currentUserName)
                                            if (sent) {
                                                waitingForVideoSwitch = true
                                            } else {
                                                activeCallType = CallType.VIDEO
                                                webRtcClient.enableVideoMidCall()
                                                coroutineScope.launch {
                                                    val offer = webRtcClient.createOffer()
                                                    if (offer != null) {
                                                        lastLocalOfferSdp = offer.description
                                                        callRepository.updateOfferSdp(callId, offer.description)
                                                    }
                                                    callRepository.updateCallType(callId, CallType.VIDEO)
                                                }
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        // More Features Sheet (Blur, Screen Share, Gestures, Record, Stats, Add Person)
                        CallDockButton(
                            icon = Icons.Default.MoreHoriz,
                            label = "More",
                            containerColor = if (isBlurEnabled || isScreenSharing || isRecording) MaterialTheme.colorScheme.primary else DarkSurfaceContainerHigh,
                            onClick = { showMoreSheet = true }
                        )

                        // End Call
                        IconButton(
                            onClick = { handleEndCall("ENDED") },
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(CallDecline)
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }

        // --- Dialogs & Bottom Sheets ---

        if (showMoreSheet) {
            ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("In-Call Features", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))

                    MoreCallActionRow(
                        icon = Icons.Default.AddReaction,
                        title = "Send reaction",
                        subtitle = "Show floating reactions on both screens",
                        onClick = {
                            showMoreSheet = false
                            showReactionBar = !showReactionBar
                        }
                    )

                    if (activeCallType == CallType.VIDEO) {
                        MoreCallActionRow(
                            icon = Icons.Default.BlurOn,
                            title = if (isBlurEnabled) "Background blur: On" else "Background blur: Off",
                            subtitle = "Blur your surroundings in real time",
                            onClick = {
                                webRtcClient.toggleBackgroundBlur()
                                showMoreSheet = false
                            }
                        )

                        MoreCallActionRow(
                            icon = Icons.Default.WavingHand,
                            title = if (callSettings.gestureReactionsEnabled && gesturePackState.isInstalled) "Gesture reactions: On" else "Gesture reactions: Off",
                            subtitle = if (gesturePackState.isInstalled) "Auto-react to 1 & 2 hand camera gestures" else "Tap to download ~8 MB gesture pack & enable",
                            onClick = {
                                if (!gesturePackState.isInstalled && !gesturePackState.isDownloading) {
                                    prefsStore.update { it.copy(gestureReactionsEnabled = true) }
                                    coroutineScope.launch {
                                        val res = GesturePackManager.downloadPack(context)
                                        if (res.isSuccess) {
                                            webRtcClient.refreshGesturePack()
                                            webRtcClient.setGestureDetectionEnabled(true, callSettings.gestureSensitivity, callSettings.gestureCooldownSec)
                                        }
                                    }
                                } else if (gesturePackState.isInstalled) {
                                    val next = !callSettings.gestureReactionsEnabled
                                    prefsStore.update { it.copy(gestureReactionsEnabled = next) }
                                    webRtcClient.setGestureDetectionEnabled(next, callSettings.gestureSensitivity, callSettings.gestureCooldownSec)
                                }
                                showMoreSheet = false
                            }
                        )
                    }

                    MoreCallActionRow(
                        icon = if (isScreenSharing) Icons.Default.StopScreenShare else Icons.Default.PresentToAll,
                        title = if (isScreenSharing) "Stop sharing screen" else "Share screen",
                        subtitle = "Broadcast your screen to $partnerName",
                        onClick = {
                            showMoreSheet = false
                            if (isScreenSharing) {
                                webRtcClient.stopScreenShare()
                            } else {
                                val mpm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenShareLauncher.launch(mpm.createScreenCaptureIntent())
                            }
                        }
                    )

                    if (callSettings.allowCallRecordingWithConsent) {
                        MoreCallActionRow(
                            icon = if (isRecording) Icons.Default.Stop else Icons.Default.FiberManualRecord,
                            title = if (isRecording) "Stop call recording" else "Record call (with consent)",
                            subtitle = if (isRecording) "Recording audio locally to Music/PingRoom" else "Asks $partnerName before recording starts",
                            onClick = {
                                showMoreSheet = false
                                if (isRecording) {
                                    val path = callRecorder.stop()
                                    isRecording = false
                                    isRecordingPaused = false
                                    webRtcClient.sendCallEvent("RECORD_STATE", "STOPPED", currentUserName)
                                    coroutineScope.launch { callRepository.setRecordingActive(callId, null) }
                                    if (path != null) Toast.makeText(context, "Recording saved", Toast.LENGTH_SHORT).show()
                                } else if (isCallConnected) {
                                    val sent = webRtcClient.sendCallEvent("RECORD_REQ", "", currentUserName)
                                    if (sent) {
                                        waitingForRecordingConsent = true
                                    } else {
                                        Toast.makeText(context, "Wait for call connection to request consent", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                        if (isRecording) {
                            MoreCallActionRow(
                                icon = if (isRecordingPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                title = if (isRecordingPaused) "Resume recording" else "Pause recording",
                                subtitle = "Pause/resume local audio capture",
                                onClick = {
                                    if (isRecordingPaused) {
                                        callRecorder.resume()
                                        isRecordingPaused = false
                                    } else {
                                        callRecorder.pause()
                                        isRecordingPaused = true
                                    }
                                    showMoreSheet = false
                                }
                            )
                        }
                    }

                    MoreCallActionRow(
                        icon = Icons.Default.PersonAdd,
                        title = "Add to this call",
                        subtitle = "Invite another contact to join",
                        onClick = {
                            showMoreSheet = false
                            showAddParticipantSheet = true
                        }
                    )

                    MoreCallActionRow(
                        icon = Icons.Default.QueryStats,
                        title = "Call statistics & quality",
                        subtitle = "${qualityMetrics.avgBitrateKbps} kbps · ${qualityMetrics.rttMs} ms · ${qualityMetrics.codec}",
                        onClick = {
                            showMoreSheet = false
                            showStatsSheet = true
                        }
                    )
                }
            }
        }

        if (showAudioRouteSheet) {
            ModalBottomSheet(onDismissRequest = { showAudioRouteSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Audio Output", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    availableRoutes.forEach { route ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    webRtcClient.setAudioRoute(route)
                                    showAudioRouteSheet = false
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = currentRoute == route, onClick = {
                                webRtcClient.setAudioRoute(route)
                                showAudioRouteSheet = false
                            })
                            Spacer(Modifier.width(8.dp))
                            Text(route.label, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        if (showStatsSheet) {
            ModalBottomSheet(onDismissRequest = { showStatsSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Call Statistics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Updates every 2 seconds", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    StatRow("Bitrate", "${qualityMetrics.avgBitrateKbps} kbps (Video ${qualityMetrics.videoBitrateKbps} / Audio ${qualityMetrics.audioBitrateKbps})")
                    StatRow("Delay (round trip)", "${qualityMetrics.rttMs} ms")
                    StatRow("Packet loss", String.format("%.2f%%", qualityMetrics.packetLossPct))
                    StatRow("Resolution & FPS", if (qualityMetrics.resolution.isNotBlank()) "${qualityMetrics.resolution} @ ${qualityMetrics.fps} fps" else "Audio only")
                    StatRow("Codec", qualityMetrics.codec.ifBlank { "Opus" })
                    Spacer(Modifier.height(6.dp))
                    Text("Switch Quality Preset", style = MaterialTheme.typography.labelLarge)
                    CallQualityPreset.entries.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    prefsStore.update { it.copy(qualityPreset = preset, lowDataMode = (preset == CallQualityPreset.SAVER)) }
                                    webRtcClient.applyQualityPreset(preset)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = prefsStore.effectivePreset() == preset,
                                onClick = {
                                    prefsStore.update { it.copy(qualityPreset = preset, lowDataMode = (preset == CallQualityPreset.SAVER)) }
                                    webRtcClient.applyQualityPreset(preset)
                                }
                            )
                            Column {
                                Text(preset.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(preset.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (showAddParticipantSheet) {
            val allUsers by contactsRepository.getAllRegisteredUsers().collectAsState(initial = emptyList())
            val candidates = allUsers.filter { it.uid != currentUserId && it.uid != targetUid && it.preferences.allowAddedToCalls }
            ModalBottomSheet(onDismissRequest = { showAddParticipantSheet = false }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Add to this call", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (candidates.isEmpty()) {
                        Text("No other contacts available right now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp)) {
                            items(candidates) { user: User ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            coroutineScope.launch {
                                                callRepository.inviteParticipant(callId, user.uid)
                                                Toast.makeText(context, "Invited ${user.name} to call", Toast.LENGTH_SHORT).show()
                                            }
                                            showAddParticipantSheet = false
                                        }
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PingAvatar(photoUrl = user.photoUrl, displayName = user.name, size = 40.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text(user.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    Text("Invite", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (incomingVideoSwitchPrompt) {
            AlertDialog(
                onDismissRequest = {
                    incomingVideoSwitchPrompt = false
                    webRtcClient.sendCallEvent("SWITCH_TO_VIDEO_DECLINE", "", currentUserName)
                },
                title = { Text("Switch to video?") },
                text = { Text("$partnerName wants to switch this call to video. Your camera will turn on if you accept.") },
                confirmButton = {
                    Button(onClick = {
                        incomingVideoSwitchPrompt = false
                        runWithCameraPermission {
                            activeCallType = CallType.VIDEO
                            webRtcClient.enableVideoMidCall()
                            webRtcClient.sendCallEvent("SWITCH_TO_VIDEO_ACCEPT", "", currentUserName)
                        }
                    }) { Text("Accept") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        incomingVideoSwitchPrompt = false
                        webRtcClient.sendCallEvent("SWITCH_TO_VIDEO_DECLINE", "", currentUserName)
                    }) { Text("Decline") }
                }
            )
        }

        if (incomingRecordingConsent) {
            AlertDialog(
                onDismissRequest = {
                    incomingRecordingConsent = false
                    webRtcClient.sendCallEvent("RECORD_DECLINE", "", currentUserName)
                },
                title = { Text("Allow call recording?") },
                text = { Text("$partnerName is asking to record this call. Audio is saved on their phone only, and a red REC indicator shows while recording.") },
                confirmButton = {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = CallDecline),
                        onClick = {
                            incomingRecordingConsent = false
                            webRtcClient.sendCallEvent("RECORD_ACCEPT", "", currentUserName)
                        }
                    ) { Text("Allow") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        incomingRecordingConsent = false
                        webRtcClient.sendCallEvent("RECORD_DECLINE", "", currentUserName)
                    }) { Text("Decline") }
                }
            )
        }

        if (showPermissionRationale) {
            AlertDialog(
                onDismissRequest = {
                    showPermissionRationale = false
                    handleEndCall("CANCELLED")
                },
                title = { Text("Camera & Microphone Access") },
                text = { Text("PingRoom requires Camera and Microphone access to establish real-time WebRTC calls.") },
                confirmButton = {
                    TextButton(onClick = {
                        showPermissionRationale = false
                        val requiredPerms = if (activeCallType == CallType.AUDIO) {
                            arrayOf(Manifest.permission.RECORD_AUDIO)
                        } else {
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        }
                        permissionsLauncher.launch(requiredPerms)
                    }) { Text("Allow Access", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPermissionRationale = false
                        handleEndCall("CANCELLED")
                    }) { Text("Cancel") }
                }
            )
        }
    }
}

@Composable
private fun CallConnectingOverlay(
    partnerName: String,
    partnerPhoto: String,
    isCallConnected: Boolean,
    statusLabel: String,
    pulseScale1: Float,
    pulseAlpha1: Float,
    pulseScale2: Float,
    pulseAlpha2: Float,
    compact: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF002230), Color(0xFF00141C), Color(0xFF02090D)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = if (compact) 8.dp else 24.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(if (compact) 70.dp else 150.dp)) {
                if (!compact) {
                    Box(modifier = Modifier.size(110.dp * pulseScale2).clip(CircleShape).background(OnlineBlue.copy(alpha = pulseAlpha2)))
                    Box(modifier = Modifier.size(95.dp * pulseScale1).clip(CircleShape).background(OnlineBlue.copy(alpha = pulseAlpha1)))
                }
                PingAvatar(photoUrl = partnerPhoto, displayName = partnerName, size = if (compact) 56.dp else 90.dp)
            }
            Spacer(Modifier.height(if (compact) 6.dp else 16.dp))
            Text(
                text = partnerName,
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            if (!compact) {
                Spacer(Modifier.height(8.dp))
                Text(text = statusLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun CallAudioBackground(
    partnerName: String,
    partnerPhoto: String,
    isCallConnected: Boolean,
    statusText: String,
    pulseScale1: Float,
    pulseAlpha1: Float,
    pulseScale2: Float,
    pulseAlpha2: Float,
    compact: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF003747), Color(0xFF001E26), Color(0xFF030C10)))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 18.dp)
        ) {
            Box(modifier = Modifier.size(if (compact) 72.dp else 170.dp), contentAlignment = Alignment.Center) {
                if (!compact) {
                    Box(modifier = Modifier.size(130.dp).scale(pulseScale2).alpha(pulseAlpha2).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)))
                    Box(modifier = Modifier.size(130.dp).scale(pulseScale1).alpha(pulseAlpha1).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
                PingAvatar(photoUrl = partnerPhoto, displayName = partnerName, size = if (compact) 58.dp else 128.dp)
                Box(
                    modifier = Modifier
                        .size(if (compact) 14.dp else 22.dp)
                        .clip(CircleShape)
                        .background(if (isCallConnected) OnlineGreen else Color(0xFFFFB74D))
                        .border(2.dp, Color(0xFF001E26), CircleShape)
                        .align(Alignment.BottomEnd)
                )
            }
            Text(
                text = partnerName.ifBlank { "PingRoom Contact" },
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = statusText,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.titleMedium,
                color = if (isCallConnected) OnlineGreen else Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun CallDockButton(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(containerColor)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Text(text = label, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp)
    }
}

@Composable
private fun MoreCallActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun StatusChipBanner(text: String, containerColor: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(9999.dp))
                .background(containerColor)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun QuickPillChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9999.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else Color(0xFF16252B).copy(alpha = 0.85f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(9999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(15.dp))
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun startForegroundService(context: Context, partnerName: String, callType: CallType) {
    val serviceIntent = Intent(context, CallService::class.java).apply {
        action = CallService.ACTION_START_CALL
        putExtra(CallService.EXTRA_CALLER_NAME, partnerName)
        putExtra(CallService.EXTRA_CALL_TYPE, if (callType == CallType.VIDEO) "Video" else "Voice")
    }
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(serviceIntent)
        else context.startService(serviceIntent)
    }
}

private fun updateCallForegroundNotification(
    context: Context,
    partnerName: String,
    callType: CallType,
    statusText: String,
    isMuted: Boolean,
    isSpeakerOn: Boolean
) {
    val serviceIntent = Intent(context, CallService::class.java).apply {
        action = CallService.ACTION_UPDATE_CALL
        putExtra(CallService.EXTRA_CALLER_NAME, partnerName)
        putExtra(CallService.EXTRA_CALL_TYPE, if (callType == CallType.VIDEO) "Video" else "Voice")
        putExtra(CallService.EXTRA_CALL_STATUS, statusText)
        putExtra(CallService.EXTRA_IS_MUTED, isMuted)
        putExtra(CallService.EXTRA_IS_SPEAKER, isSpeakerOn)
    }
    runCatching { context.startService(serviceIntent) }
}

private fun stopForegroundService(context: Context) {
    val serviceIntent = Intent(context, CallService::class.java).apply {
        action = CallService.ACTION_END_CALL
    }
    runCatching { context.startService(serviceIntent) }
}
