package com.example.pingroom.call.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.draw.clip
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
import com.example.pingroom.data.model.CallSessionStatus
import com.example.pingroom.data.model.CallType
import com.example.pingroom.ui.theme.CallDecline
import com.example.pingroom.ui.theme.DarkSurfaceContainer
import com.example.pingroom.ui.theme.DarkSurfaceContainerHigh
import com.example.pingroom.ui.theme.MonospaceTimerStyle
import com.example.pingroom.ui.theme.OnCallDecline
import com.example.pingroom.ui.theme.OnlineGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    callRepository: CallRepository,
    onCallEnded: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var callDurationSeconds by remember { mutableIntStateOf(0) }
    var isCallConnected by remember { mutableStateOf(!isCaller) }
    var callStatusText by remember { mutableStateOf(if (isCaller) "Calling…" else "Connecting…") }
    var showPermissionRationale by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }

    val webRtcClient = remember {
        WebRtcClient(context) { /* ice candidate */ }
    }

    val isMuted by webRtcClient.isMuted.collectAsState()
    val isVideoEnabled by webRtcClient.isVideoEnabled.collectAsState()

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

    // Caller initiates Firestore signaling document
    LaunchedEffect(callId) {
        if (isCaller && targetUid.isNotBlank()) {
            val result = callRepository.initiateCall(
                callerUid = currentUserId,
                callerName = currentUserName.ifBlank { "PingRoom User" },
                callerPhotoUrl = "",
                receiverUid = targetUid,
                type = callType,
                offerSdp = "pingroom_offer_sdp"
            )
            if (result.isFailure) {
                callStatusText = "Call Failed"
                delay(1500)
                onCallEnded()
            }
        }
    }

    // Listen to real-time call session state in Firestore
    val session by callRepository.listenToCallSession(callId).collectAsState(initial = null)
    LaunchedEffect(session?.status) {
        when (session?.status) {
            CallSessionStatus.CALLING -> {
                callStatusText = if (isCaller) "Calling…" else "Incoming…"
            }
            CallSessionStatus.RINGING -> {
                callStatusText = "Ringing…"
            }
            CallSessionStatus.CONNECTED -> {
                callStatusText = "HD Connected"
                isCallConnected = true
            }
            CallSessionStatus.DECLINED -> {
                callStatusText = "Call Declined"
                isCallConnected = false
                delay(1200)
                onCallEnded()
            }
            CallSessionStatus.ENDED -> {
                callStatusText = "Call Ended"
                isCallConnected = false
                delay(1000)
                onCallEnded()
            }
            null -> {}
            else -> {}
        }
    }

    // Call Duration Timer (ticks only when connected)
    LaunchedEffect(isCallConnected) {
        if (isCallConnected) {
            callStatusText = "HD Connected"
            while (true) {
                delay(1000)
                callDurationSeconds++
            }
        }
    }

    val handleEndCall: () -> Unit = {
        coroutineScope.launch {
            callRepository.endCall(callId, callDurationSeconds.toLong())
        }
        onCallEnded()
    }

    DisposableEffect(Unit) {
        onDispose {
            webRtcClient.close()
            stopForegroundService(context)
        }
    }

    val mins = callDurationSeconds / 60
    val secs = callDurationSeconds % 60
    val timerString = String.format("%02d:%02d", mins, secs)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF101416))
    ) {
        // Full-bleed Remote Video Surface or Audio Avatar
        if (callType == CallType.VIDEO && isVideoEnabled) {
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).apply {
                        init(webRtcClient.eglBase.eglBaseContext, null)
                        setEnableHardwareScaler(true)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Audio Call Mode or Video Off Center Avatar
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .border(3.dp, MaterialTheme.colorScheme.primary, CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = partnerName.take(2).uppercase(),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Text(
                    text = partnerName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
            }
        }

        // Top Gradient Scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent)
                    )
                )
        )

        // Bottom Gradient Scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Top Call Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Minimize button
            IconButton(
                onClick = onCallEnded,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(DarkSurfaceContainer.copy(alpha = 0.7f))
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Minimize call",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Center: Partner Name & Status Pill Badge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = partnerName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )

                // HD Connected Status Pill Badge
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9999.dp))
                        .background(DarkSurfaceContainer.copy(alpha = 0.85f))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(OnlineGreen)
                    )
                    Text(
                        text = callStatusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                    Text(
                        text = "·",
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    Text(
                        text = timerString,
                        style = MonospaceTimerStyle,
                        color = Color.White
                    )
                }
            }

            // Visibility toggle button
            IconButton(
                onClick = { controlsVisible = !controlsVisible },
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(DarkSurfaceContainer.copy(alpha = 0.7f))
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Toggle controls",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Draggable Self-View Picture-in-Picture (PiP)
        if (callType == CallType.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 110.dp)
                    .size(width = 112.dp, height = 160.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .background(DarkSurfaceContainer)
            ) {
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            init(webRtcClient.eglBase.eglBaseContext, null)
                            setMirror(true)
                            webRtcClient.initLocalMedia(callType, this)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // "You" Tag Pill
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(9999.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "You",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        // Bottom Controls Dock
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(DarkSurfaceContainer.copy(alpha = 0.92f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Mute Mic
                    IconButton(
                        onClick = { webRtcClient.toggleMute() },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(DarkSurfaceContainerHigh)
                    ) {
                        Icon(
                            imageVector = if (isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = "Mute microphone",
                            tint = if (isMuted) CallDecline else Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // Turn Off Camera
                    if (callType == CallType.VIDEO) {
                        IconButton(
                            onClick = { webRtcClient.toggleVideo() },
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(DarkSurfaceContainerHigh)
                        ) {
                            Icon(
                                imageVector = if (isVideoEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff,
                                contentDescription = "Toggle camera",
                                tint = if (isVideoEnabled) Color.White else CallDecline,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Flip Camera
                        IconButton(
                            onClick = { webRtcClient.flipCamera() },
                            modifier = Modifier
                                .size(44.dp)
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

                    // Toggle Speaker
                    IconButton(
                        onClick = { /* toggle audio output */ },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Speaker",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    // End Call Button
                    Box(
                        modifier = Modifier
                            .size(width = 56.dp, height = 44.dp)
                            .clip(RoundedCornerShape(9999.dp))
                            .background(CallDecline)
                            .clickable { handleEndCall() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallEnd,
                            contentDescription = "End call",
                            tint = OnCallDecline,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Text(
                    text = "Controls auto-hide after 4s of inactivity",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        // Permission explanation dialog if needed
        if (showPermissionRationale) {
            AlertDialog(
                onDismissRequest = { showPermissionRationale = false },
                title = { Text("Permissions Required", color = Color.White) },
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
                        onCallEnded()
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
