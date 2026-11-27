package com.example.pingroom.call.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.pingroom.call.data.CallRepository
import com.example.pingroom.call.data.WebRtcClient
import com.example.pingroom.call.service.CallService
import androidx.compose.ui.text.style.TextAlign
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallType
import com.example.pingroom.ui.components.PingAvatar
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.DarkSurfaceContainer
import com.example.pingroom.ui.theme.DarkSurfaceContainerHigh
import com.example.pingroom.ui.theme.MonospaceTimerStyle
import com.example.pingroom.ui.theme.OnCallDecline
import com.example.pingroom.ui.theme.OnlineBlue
import com.example.pingroom.ui.theme.OnlineGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.IceCandidate
import org.webrtc.RendererCommon
import org.webrtc.SessionDescription
import org.webrtc.SurfaceViewRenderer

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
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var callDurationSeconds by remember { mutableIntStateOf(0) }
    var isCallConnected by remember { mutableStateOf(false) }
    var callStatusText by remember { mutableStateOf(if (isCaller) "Calling…" else "Connecting…") }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    var hasSetRemoteAnswer by remember { mutableStateOf(false) }
    var hasAnsweredCall by remember { mutableStateOf(false) }
    var isCallTerminated by remember { mutableStateOf(false) }

    val handleEndCall: () -> Unit = {
        if (!isCallTerminated) {
            isCallTerminated = true
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                callRepository.endCall(callId, callDurationSeconds.toLong())
            }
            onCallEnded()
        }
    }

    // Intercept hardware/system back button so call cuts on both sides
    BackHandler {
        handleEndCall()
    }

    val webRtcClient = remember {
        WebRtcClient(context) { iceCandidate ->
            coroutineScope.launch {
                callRepository.addCandidate(
                    callId = callId,
                    isCaller = isCaller,
                    sdpMid = iceCandidate.sdpMid ?: "",
                    sdpMLineIndex = iceCandidate.sdpMLineIndex,
                    sdp = iceCandidate.sdp
                )
            }
        }
    }

    val isMuted by webRtcClient.isMuted.collectAsState()
    val isVideoEnabled by webRtcClient.isVideoEnabled.collectAsState()
    val isSpeakerOn by webRtcClient.isSpeakerOn.collectAsState()
    val hasRemoteVideo by webRtcClient.hasRemoteVideo.collectAsState()

    // Permissions
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val cameraGranted = grants[Manifest.permission.CAMERA] ?: false
        val audioGranted = grants[Manifest.permission.RECORD_AUDIO] ?: false
        if (cameraGranted && audioGranted) {
            startForegroundService(context, partnerName, callType)
        }
    }

    LaunchedEffect(Unit) {
        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        if (!hasCam || !hasMic) {
            showPermissionRationale = true
        } else {
            startForegroundService(context, partnerName, callType)
        }
    }

    // Initialize WebRTC Peer Connection & Signaling
    LaunchedEffect(callId) {
        webRtcClient.initLocalMedia(callType)
        webRtcClient.createPeerConnection(
            onPeerDisconnected = {
                handleEndCall()
            }
        )

        if (isCaller && targetUid.isNotBlank()) {
            val offer = webRtcClient.createOffer()
            if (offer == null) {
                callStatusText = "Could not start call"
                handleEndCall()
                return@LaunchedEffect
            }
            val result = callRepository.initiateCall(
                callId = callId,
                callerUid = currentUserId,
                callerName = currentUserName.ifBlank { "PingRoom User" },
                callerPhotoUrl = callerPhotoUrl,
                receiverUid = targetUid,
                receiverName = partnerName,
                receiverPhotoUrl = receiverPhotoUrl,
                type = callType,
                offerSdp = offer.description
            )
            if (result.isFailure) {
                callStatusText = "Call Failed"
                delay(1200)
                handleEndCall()
            }
        }
    }

    // Listen to real-time call session state in Firestore
    val session by remember(callId) {
        callRepository.listenToCallSession(callId)
    }.collectAsState(initial = null)

    // Handle WebRTC Answer for Caller
    LaunchedEffect(session?.answerSdp) {
        val answerSdp = session?.answerSdp
        if (isCaller && !answerSdp.isNullOrBlank() && !hasSetRemoteAnswer) {
            hasSetRemoteAnswer = true
            if (!webRtcClient.setRemoteDescription(answerSdp, SessionDescription.Type.ANSWER)) {
                callStatusText = "Could not connect call"
                handleEndCall()
            }
        }
    }

    // Handle WebRTC Offer for Receiver
    LaunchedEffect(session?.offerSdp) {
        val offerSdp = session?.offerSdp
        if (!isCaller && !offerSdp.isNullOrBlank() && !hasAnsweredCall) {
            hasAnsweredCall = true
            webRtcClient.initLocalMedia(callType)
            if (!webRtcClient.setRemoteDescription(offerSdp, SessionDescription.Type.OFFER)) {
                callStatusText = "Could not answer call"
                handleEndCall()
                return@LaunchedEffect
            }
            val answer = webRtcClient.createAnswer()
            if (answer == null || callRepository.answerCall(callId, answer.description).isFailure) {
                callStatusText = "Could not answer call"
                handleEndCall()
            }
        }
    }

    // Listen to Remote ICE Candidates from Firestore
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

    // Synchronize call status across both sides in real time
    LaunchedEffect(session?.status) {
        when (session?.status) {
            CallSessionStatus.CALLING -> {
                callStatusText = if (isCaller) "Calling…" else "Incoming…"
            }
            CallSessionStatus.RINGING -> {
                callStatusText = "Ringing…"
            }
            CallSessionStatus.CONNECTED -> {
                callStatusText = "Connected"
                isCallConnected = true
            }
            CallSessionStatus.DECLINED -> {
                callStatusText = "Call Declined"
                isCallConnected = false
                isCallTerminated = true
                delay(300)
                onCallEnded()
            }
            CallSessionStatus.ENDED -> {
                callStatusText = "Call Ended"
                isCallConnected = false
                isCallTerminated = true
                delay(300)
                onCallEnded()
            }
            CallSessionStatus.RECONNECTING -> {
                callStatusText = "Reconnecting…"
            }
            else -> {}
        }
    }

    // Call Duration Timer (ticks only when connected)
    LaunchedEffect(isCallConnected) {
        if (isCallConnected) {
            while (true) {
                delay(1000)
                callDurationSeconds++
            }
        }
    }

    // Clean disposal: if screen leaves, ensure session is marked ENDED in Firestore so partner cuts too
    DisposableEffect(Unit) {
        onDispose {
            if (!isCallTerminated) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    callRepository.endCall(callId, callDurationSeconds.toLong())
                }
            }
            webRtcClient.close()
            stopForegroundService(context)
        }
    }

    val mins = callDurationSeconds / 60
    val secs = callDurationSeconds % 60
    val timerString = String.format("%02d:%02d", mins, secs)

    // Pulse animation for audio call
    val infiniteTransition = rememberInfiniteTransition()
    val pulseScale1 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        )
    )
    val pulseAlpha1 by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val pulseScale2 by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        )
    )
    val pulseAlpha2 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    // Full screen root layout
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF061419))
            .clickable { controlsVisible = !controlsVisible }
    ) {
        if (callType == CallType.VIDEO && isVideoEnabled) {
            // Full-Screen Edge-to-Edge Remote Video
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(webRtcClient.eglBase.eglBaseContext, null)
                        setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                        setEnableHardwareScaler(true)
                        webRtcClient.setRemoteRenderer(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // When waiting for recipient to answer (Calling / Ringing) or remote video not yet flowing:
            // Display rich caller overlay with avatar, pulse waves, partner name and connection status
            if (!isCallConnected || !hasRemoteVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF002230),
                                    Color(0xFF00141C),
                                    Color(0xFF02090D)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 70.dp)
                    ) {
                        // Pulsing avatar circle with waves
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(150.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size((110.dp * pulseScale2))
                                    .clip(CircleShape)
                                    .background(OnlineBlue.copy(alpha = pulseAlpha2))
                            )
                            Box(
                                modifier = Modifier
                                    .size((95.dp * pulseScale1))
                                    .clip(CircleShape)
                                    .background(OnlineBlue.copy(alpha = pulseAlpha1))
                            )
                            PingAvatar(
                                photoUrl = receiverPhotoUrl,
                                displayName = partnerName,
                                size = 90.dp
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Text(
                            text = partnerName,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9999.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isCallConnected) OnlineBlue else Color(0xFFFFB74D))
                            )
                            Text(
                                text = if (isCallConnected) "Connecting video feed…" else if (session?.status == CallSessionStatus.RINGING) "Ringing…" else "Calling…",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = if (!isCallConnected) "Waiting for $partnerName to answer…" else "Setting up direct P2P video stream…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.65f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Draggable / Floating PiP for Self View in Top Right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 16.dp)
                    .size(width = 110.dp, height = 155.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(webRtcClient.eglBase.eglBaseContext, null)
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            setMirror(true)
                            setEnableHardwareScaler(true)
                            webRtcClient.setLocalRenderer(this)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // "You" Pill Tag
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "You",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontSize = 11.sp
                    )
                }
            }
        } else {
            // Full Screen Immersive Audio Call Experience
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF003747),
                                Color(0xFF001E26),
                                Color(0xFF030C10)
                            )
                        )
                    )
            ) {
                // Center Pulsing Avatar & Identity
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier.size(170.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Outer pulse ring 2
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .scale(pulseScale2)
                                .alpha(pulseAlpha2)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                        )
                        // Inner pulse ring 1
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .scale(pulseScale1)
                                .alpha(pulseAlpha1)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )

                        // Main large avatar circle
                        Box(
                            modifier = Modifier
                                .size(130.dp)
                                .clip(CircleShape)
                                .border(3.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = partnerName.take(2).uppercase().ifBlank { "PR" },
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        // Live connected dot
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isCallConnected) OnlineGreen else Color(0xFFFFB74D))
                                .border(3.dp, Color(0xFF001E26), CircleShape)
                                .align(Alignment.BottomEnd)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = partnerName.ifBlank { "PingRoom Contact" },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (isCallConnected) timerString else callStatusText,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCallConnected) OnlineGreen else Color.White.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        // Top Gradient Scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)
                    )
                )
        )

        // Top Call Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { handleEndCall() },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Leave Call",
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
            }

            IconButton(
                onClick = { controlsVisible = !controlsVisible },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Toggle controls",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Bottom Gradient Scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Floating Bottom Controls Dock
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xFF16252B).copy(alpha = 0.95f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(32.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mute Mic
                IconButton(
                    onClick = { webRtcClient.toggleMute() },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isMuted) CallDecline else DarkSurfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mute mic",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Speaker Toggle
                IconButton(
                    onClick = { webRtcClient.toggleSpeaker() },
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(if (isSpeakerOn) MaterialTheme.colorScheme.primary else DarkSurfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = if (isSpeakerOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown,
                        contentDescription = "Toggle speaker",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Video Toggle / Camera Flip
                if (callType == CallType.VIDEO) {
                    IconButton(
                        onClick = { webRtcClient.toggleVideo() },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (!isVideoEnabled) CallDecline else DarkSurfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = if (isVideoEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                            contentDescription = "Toggle video",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = { webRtcClient.flipCamera() },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(DarkSurfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FlipCameraAndroid,
                            contentDescription = "Flip camera",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Big Red End Call Button
                IconButton(
                    onClick = { handleEndCall() },
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(CallDecline)
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End Call",
                        tint = OnCallDecline,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Permission dialog if required
        if (showPermissionRationale) {
            AlertDialog(
                onDismissRequest = { showPermissionRationale = false },
                title = { Text("Permissions Required", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        "PingRoom needs camera and microphone access so you can make HD video and audio calls with your contacts.",
                        color = Color.White.copy(alpha = 0.8f)
                    )
                },
                containerColor = DarkSurfaceContainer,
                confirmButton = {
                    TextButton(onClick = {
                        showPermissionRationale = false
                        permissionsLauncher.launch(
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                        )
                    }) {
                        Text("Continue", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showPermissionRationale = false
                        handleEndCall()
                    }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                    }
                }
            )
        }
    }
}

private fun startForegroundService(context: Context, callerName: String, callType: CallType) {
    val serviceIntent = Intent(context, CallService::class.java).apply {
        action = CallService.ACTION_START_CALL
        putExtra(CallService.EXTRA_CALLER_NAME, callerName)
        putExtra(CallService.EXTRA_CALL_TYPE, callType.name)
    }
    ContextCompat.startForegroundService(context, serviceIntent)
}

private fun stopForegroundService(context: Context) {
    val serviceIntent = Intent(context, CallService::class.java).apply {
        action = CallService.ACTION_END_CALL
    }
    ContextCompat.startForegroundService(context, serviceIntent)
}
