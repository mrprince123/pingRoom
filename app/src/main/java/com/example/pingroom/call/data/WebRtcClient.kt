package com.example.pingroom.call.data

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import com.example.pingroom.call.audio.AudioRouter
import com.example.pingroom.call.audio.ProximityController
import com.example.pingroom.call.vision.CallVideoProcessor
import com.example.pingroom.call.vision.RecognizedHandGesture
import com.example.pingroom.data.model.AudioRouteType
import com.example.pingroom.data.model.CallQualityMetrics
import com.example.pingroom.data.model.CallQualityPreset
import com.example.pingroom.data.model.CallType
import com.example.pingroom.data.model.GestureSensitivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpParameters
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoCapturer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.nio.ByteBuffer
import kotlin.coroutines.resume

data class RemoteCallEvent(
    val type: String,
    val payload: String = "",
    val senderName: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

class WebRtcClient(
    private val context: Context,
    private val onIceCandidateGenerated: (IceCandidate) -> Unit,
    private val onGestureDetected: (RecognizedHandGesture) -> Unit = {},
    private val onRemoteEvent: (RemoteCallEvent) -> Unit = {}
) {
    val eglBase: EglBase = EglBase.create()
    private val appContext = context.applicationContext
    private val prefsStore = CallPreferencesStore.get(appContext)
    val audioRouter = AudioRouter(appContext)
    val proximityController = ProximityController(appContext)

    private var peerConnectionFactory: PeerConnectionFactory? = null
    var peerConnection: PeerConnection? = null
        private set

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var audioSender: RtpSender? = null

    private var cameraCapturer: CameraVideoCapturer? = null
    private var screenCapturer: VideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var videoSender: RtpSender? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var screenTextureHelper: SurfaceTextureHelper? = null
    private var screenVideoSource: VideoSource? = null

    private var dataChannel: DataChannel? = null
    private var remoteVideoTrack: VideoTrack? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private val pendingCandidates = mutableListOf<IceCandidate>()
    private val candidateLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeCaptureWidth = 0
    private var activeCaptureHeight = 0
    private var activeCaptureFps = 0

    private val _iceConnectionState = MutableStateFlow(PeerConnection.IceConnectionState.NEW)
    val iceConnectionState: StateFlow<PeerConnection.IceConnectionState> = _iceConnectionState.asStateFlow()

    private var videoProcessor: CallVideoProcessor? = null

    private var prevBytesSent = 0L
    private var prevBytesRecv = 0L
    private var prevAudioBytesRecv = 0L
    private var prevStatsTimestampMs = 0L

    private val _hasRemoteVideo = MutableStateFlow(false)
    val hasRemoteVideo: StateFlow<Boolean> = _hasRemoteVideo.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isVideoEnabled = MutableStateFlow(true)
    val isVideoEnabled: StateFlow<Boolean> = _isVideoEnabled.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _isScreenSharing = MutableStateFlow(false)
    val isScreenSharing: StateFlow<Boolean> = _isScreenSharing.asStateFlow()

    private val _isBlurEnabled = MutableStateFlow(prefsStore.state.value.backgroundBlurDefault)
    val isBlurEnabled: StateFlow<Boolean> = _isBlurEnabled.asStateFlow()

    private val _isMirrored = MutableStateFlow(prefsStore.state.value.mirrorSelfView)
    val isMirrored: StateFlow<Boolean> = _isMirrored.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _qualityMetrics = MutableStateFlow(CallQualityMetrics())
    val qualityMetrics: StateFlow<CallQualityMetrics> = _qualityMetrics.asStateFlow()

    val availableAudioRoutes: StateFlow<List<AudioRouteType>> = audioRouter.availableRoutes
    val currentAudioRoute: StateFlow<AudioRouteType> = audioRouter.currentRoute

    init {
        initPeerConnectionFactory()
    }

    private fun initPeerConnectionFactory() {
        val options = PeerConnectionFactory.InitializationOptions.builder(appContext)
            .setEnableInternalTracer(true)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setOptions(PeerConnectionFactory.Options())
            .createPeerConnectionFactory()
    }

    fun initLocalMedia(callType: CallType) {
        if (peerConnectionFactory == null) {
            initPeerConnectionFactory()
        }
        val settings = prefsStore.state.value
        val preset = prefsStore.effectivePreset()

        // Audio Track with AEC/NS options from CallPreferences
        if (localAudioTrack == null) {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", settings.echoCancellation.toString()))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", settings.noiseSuppression.toString()))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            }
            audioSource = peerConnectionFactory?.createAudioSource(audioConstraints)
            localAudioTrack = peerConnectionFactory?.createAudioTrack("101", audioSource)
            localAudioTrack?.let { track ->
                if (peerConnection != null && audioSender == null) {
                    audioSender = peerConnection?.addTrack(track, listOf("mediaStream"))
                }
            }
        }

        val startOnSpeaker = (callType == CallType.VIDEO) || settings.defaultAudioRoute == AudioRouteType.SPEAKER
        audioRouter.start(
            startOnSpeaker = startOnSpeaker,
            preferredRoute = if (callType == CallType.VIDEO) AudioRouteType.SPEAKER else settings.defaultAudioRoute
        )
        _isSpeakerOn.value = audioRouter.currentRoute.value == AudioRouteType.SPEAKER
        updateProximityForState(callType)

        _isVideoEnabled.value = (callType == CallType.VIDEO)

        if (callType == CallType.VIDEO && localVideoTrack == null) {
            setupCameraVideoTrack(preset, settings)
            localVideoTrack?.let { track ->
                if (peerConnection != null && videoSender == null) {
                    videoSender = peerConnection?.addTrack(track, listOf("mediaStream"))
                }
            }
        }
    }

    private fun setupCameraVideoTrack(preset: CallQualityPreset, settings: CallSettingsState) {
        if (surfaceTextureHelper == null) {
            surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
        }
        if (cameraCapturer == null) {
            cameraCapturer = createCameraCapturer()
        }
        if (videoSource == null) {
            videoSource = peerConnectionFactory?.createVideoSource(false)
            val processor = CallVideoProcessor(appContext) { gesture ->
                onGestureDetected(gesture)
            }.apply {
                backgroundBlurEnabled = _isBlurEnabled.value
                gestureReactionsEnabled = settings.gestureReactionsEnabled
                gestureSensitivity = settings.gestureSensitivity
                gestureCooldownMs = settings.gestureCooldownSec * 1000L
            }
            videoProcessor = processor
            videoSource?.setVideoProcessor(processor)
        }

        cameraCapturer?.initialize(surfaceTextureHelper, appContext, videoSource?.capturerObserver)
        startCameraCaptureWithPreset(preset)

        if (localVideoTrack == null) {
            localVideoTrack = peerConnectionFactory?.createVideoTrack("102", videoSource)
        }
        localRenderer?.let {
            localVideoTrack?.addSink(it)
            it.setMirror(_isMirrored.value && _isFrontCamera.value)
        }
    }

    private fun startCameraCaptureWithPreset(preset: CallQualityPreset) {
        val candidates = listOf(
            Triple(preset.width, preset.height, preset.fps),
            Triple(1280, 720, 30),
            Triple(640, 480, 30),
            Triple(320, 240, 15)
        )
        for ((w, h, fps) in candidates) {
            try {
                cameraCapturer?.startCapture(w, h, fps)
                activeCaptureWidth = w
                activeCaptureHeight = h
                activeCaptureFps = fps
                return
            } catch (e: Exception) {
                Log.w("WebRtcClient", "startCapture failed for ${w}x${h}@${fps}: ${e.message}")
            }
        }
    }

    fun applyQualityPreset(preset: CallQualityPreset, adaptive: Boolean = prefsStore.state.value.adaptiveQuality) {
        if (cameraCapturer != null &&
            (activeCaptureWidth != preset.width || activeCaptureHeight != preset.height || activeCaptureFps != preset.fps)
        ) {
            runCatching {
                cameraCapturer?.changeCaptureFormat(preset.width, preset.height, preset.fps)
                activeCaptureWidth = preset.width
                activeCaptureHeight = preset.height
                activeCaptureFps = preset.fps
            }
        }
        videoSender?.let { sender ->
            val params = sender.parameters
            params.degradationPreference = if (adaptive) {
                RtpParameters.DegradationPreference.BALANCED
            } else {
                RtpParameters.DegradationPreference.MAINTAIN_RESOLUTION
            }
            params.encodings.forEach { enc ->
                enc.maxBitrateBps = preset.maxVideoBitrateKbps * 1000
                enc.maxFramerate = preset.fps
            }
            sender.parameters = params
        }
        audioSender?.let { sender ->
            val params = sender.parameters
            params.encodings.forEach { enc ->
                enc.maxBitrateBps = preset.maxAudioBitrateKbps * 1000
            }
            sender.parameters = params
        }
    }

    fun setLocalRenderer(renderer: SurfaceViewRenderer) {
        val old = localRenderer
        if (old != null && old !== renderer) {
            runCatching { localVideoTrack?.removeSink(old) }
        }
        localRenderer = renderer
        renderer.setMirror(_isMirrored.value && _isFrontCamera.value)
        localVideoTrack?.addSink(renderer)
    }

    fun detachLocalRenderer(renderer: SurfaceViewRenderer) {
        runCatching { localVideoTrack?.removeSink(renderer) }
        if (localRenderer === renderer) localRenderer = null
        runCatching { renderer.release() }
    }

    fun setRemoteRenderer(renderer: SurfaceViewRenderer) {
        val old = remoteRenderer
        if (old != null && old !== renderer) {
            runCatching { remoteVideoTrack?.removeSink(old) }
        }
        remoteRenderer = renderer
        renderer.setMirror(false)
        remoteVideoTrack?.addSink(renderer)
    }

    fun detachRemoteRenderer(renderer: SurfaceViewRenderer) {
        runCatching { remoteVideoTrack?.removeSink(renderer) }
        if (remoteRenderer === renderer) remoteRenderer = null
        runCatching { renderer.release() }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(appContext)) {
            Camera2Enumerator(appContext)
        } else {
            Camera1Enumerator(true)
        }
        val deviceNames = enumerator.deviceNames

        for (deviceName in deviceNames) {
            if (enumerator.isFrontFacing(deviceName)) {
                try {
                    val capturer = enumerator.createCapturer(deviceName, null)
                    if (capturer != null) {
                        _isFrontCamera.value = true
                        return capturer
                    }
                } catch (_: Exception) {}
            }
        }
        for (deviceName in deviceNames) {
            try {
                val capturer = enumerator.createCapturer(deviceName, null)
                if (capturer != null) {
                    _isFrontCamera.value = false
                    return capturer
                }
            } catch (_: Exception) {}
        }
        return null
    }

    fun createPeerConnection(
        customObserver: PeerConnection.Observer? = null,
        onPeerDisconnected: (() -> Unit)? = null
    ) {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer()
        )

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val internalObserver = object : PeerConnection.Observer {
            override fun onSignalingChange(state: PeerConnection.SignalingState?) {
                customObserver?.onSignalingChange(state)
            }

            override fun onIceConnectionChange(state: PeerConnection.IceConnectionState?) {
                Log.d("WebRtcClient", "onIceConnectionChange: $state")
                if (state != null) {
                    _iceConnectionState.value = state
                }
                mainHandler.post {
                    customObserver?.onIceConnectionChange(state)
                    if (state == PeerConnection.IceConnectionState.FAILED ||
                        state == PeerConnection.IceConnectionState.CLOSED
                    ) {
                        onPeerDisconnected?.invoke()
                    }
                }
            }

            override fun onIceConnectionReceivingChange(receiving: Boolean) {
                customObserver?.onIceConnectionReceivingChange(receiving)
            }

            override fun onIceGatheringChange(state: PeerConnection.IceGatheringState?) {
                customObserver?.onIceGatheringChange(state)
            }

            override fun onIceCandidate(candidate: IceCandidate?) {
                if (candidate != null) {
                    onIceCandidateGenerated(candidate)
                    customObserver?.onIceCandidate(candidate)
                }
            }

            override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {
                customObserver?.onIceCandidatesRemoved(candidates)
            }

            override fun onAddStream(stream: MediaStream?) {
                val video = stream?.videoTracks?.firstOrNull()
                if (video != null) {
                    remoteVideoTrack = video
                    _hasRemoteVideo.value = true
                    remoteRenderer?.let { video.addSink(it) }
                }
                customObserver?.onAddStream(stream)
            }

            override fun onRemoveStream(stream: MediaStream?) {
                _hasRemoteVideo.value = false
                customObserver?.onRemoveStream(stream)
            }

            override fun onDataChannel(channel: DataChannel?) {
                if (channel != null) {
                    attachDataChannelObserver(channel)
                }
                customObserver?.onDataChannel(channel)
            }

            override fun onRenegotiationNeeded() {
                customObserver?.onRenegotiationNeeded()
            }

            override fun onAddTrack(receiver: RtpReceiver?, streams: Array<out MediaStream>?) {
                val track = receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    _hasRemoteVideo.value = true
                    remoteRenderer?.let { track.addSink(it) }
                }
                customObserver?.onAddTrack(receiver, streams)
            }

            override fun onTrack(transceiver: RtpTransceiver?) {
                val track = transceiver?.receiver?.track()
                if (track is VideoTrack) {
                    remoteVideoTrack = track
                    _hasRemoteVideo.value = true
                    remoteRenderer?.let { track.addSink(it) }
                }
            }
        }

        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, internalObserver)

        // Create DataChannel for instant reactions, gesture events, video switch, and recording consent
        val dcInit = DataChannel.Init().apply { ordered = true }
        peerConnection?.createDataChannel("pingroom_events", dcInit)?.let { dc ->
            dataChannel = dc
            attachDataChannelObserver(dc)
        }

        localAudioTrack?.let { audioSender = peerConnection?.addTrack(it, listOf("mediaStream")) }
        localVideoTrack?.let { videoSender = peerConnection?.addTrack(it, listOf("mediaStream")) }
        applyQualityPreset(prefsStore.effectivePreset())
    }

    private fun attachDataChannelObserver(channel: DataChannel) {
        dataChannel = channel
        channel.registerObserver(object : DataChannel.Observer {
            override fun onBufferedAmountChange(previousAmount: Long) {}
            override fun onStateChange() {}
            override fun onMessage(buffer: DataChannel.Buffer?) {
                val data = buffer?.data ?: return
                val bytes = ByteArray(data.remaining())
                data.get(bytes)
                runCatching {
                    val json = JSONObject(String(bytes, Charsets.UTF_8))
                    onRemoteEvent(
                        RemoteCallEvent(
                            type = json.optString("type"),
                            payload = json.optString("payload"),
                            senderName = json.optString("senderName")
                        )
                    )
                }
            }
        })
    }

    fun sendCallEvent(type: String, payload: String = "", senderName: String = ""): Boolean {
        val dc = dataChannel ?: return false
        if (dc.state() != DataChannel.State.OPEN) return false
        return runCatching {
            val json = JSONObject().apply {
                put("type", type)
                put("payload", payload)
                put("senderName", senderName)
            }
            val bytes = json.toString().toByteArray(Charsets.UTF_8)
            dc.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false))
        }.getOrDefault(false)
    }

    /**
     * Enables local camera video mid-call (e.g. upgrading an audio call to video).
     */
    fun enableVideoMidCall() {
        val settings = prefsStore.state.value
        val preset = prefsStore.effectivePreset()
        if (localVideoTrack == null) {
            setupCameraVideoTrack(preset, settings)
            localVideoTrack?.let { track ->
                if (videoSender != null) {
                    videoSender?.setTrack(track, false)
                } else {
                    videoSender = peerConnection?.addTrack(track, listOf("mediaStream"))
                }
            }
        } else {
            localVideoTrack?.setEnabled(true)
        }
        _isVideoEnabled.value = true
        applyQualityPreset(preset)
        audioRouter.setRoute(AudioRouteType.SPEAKER)
        _isSpeakerOn.value = true
        updateProximityForState(CallType.VIDEO)
    }

    fun disableVideoMidCall() {
        localVideoTrack?.setEnabled(false)
        _isVideoEnabled.value = false
        updateProximityForState(CallType.AUDIO)
    }

    fun startScreenShare(permissionData: Intent): Boolean {
        if (_isScreenSharing.value) return true
        return try {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            val width = (metrics.widthPixels / 2).coerceIn(480, 1080)
            val height = (metrics.heightPixels / 2).coerceIn(720, 1920)

            val capturer = ScreenCapturerAndroid(permissionData, object : MediaProjection.Callback() {
                override fun onStop() {
                    stopScreenShare()
                }
            })
            screenCapturer = capturer
            screenTextureHelper = SurfaceTextureHelper.create("ScreenCaptureThread", eglBase.eglBaseContext)
            screenVideoSource = peerConnectionFactory?.createVideoSource(true)
            capturer.initialize(screenTextureHelper, appContext, screenVideoSource?.capturerObserver)
            capturer.startCapture(width, height, 20)

            val screenTrack = peerConnectionFactory?.createVideoTrack("103", screenVideoSource)
            if (screenTrack != null) {
                if (videoSender != null) {
                    videoSender?.setTrack(screenTrack, false)
                } else {
                    videoSender = peerConnection?.addTrack(screenTrack, listOf("mediaStream"))
                }
                _isScreenSharing.value = true
                sendCallEvent("SCREEN_SHARE", "ON")
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun stopScreenShare() {
        if (!_isScreenSharing.value) return
        _isScreenSharing.value = false
        runCatching { screenCapturer?.stopCapture() }
        runCatching { screenCapturer?.dispose() }
        screenCapturer = null
        runCatching { screenVideoSource?.dispose() }
        screenVideoSource = null
        runCatching { screenTextureHelper?.dispose() }
        screenTextureHelper = null

        localVideoTrack?.let { track ->
            videoSender?.setTrack(track, false)
        }
        sendCallEvent("SCREEN_SHARE", "OFF")
    }

    suspend fun pollStats(): CallQualityMetrics = suspendCancellableCoroutine { cont ->
        val pc = peerConnection
        if (pc == null) {
            if (cont.isActive) cont.resume(_qualityMetrics.value)
            return@suspendCancellableCoroutine
        }
        pc.getStats { report ->
            val nowMs = System.currentTimeMillis()
            var outVideoBytes = 0L
            var inVideoBytes = 0L
            var inAudioBytes = 0L
            var rttMs = 0
            var packetsLost = 0L
            var packetsTotal = 0L
            var width = 0
            var height = 0
            var fps = 0
            var codecName = ""

            val codecMap = mutableMapOf<String, String>()
            report.statsMap.values.forEach { stats ->
                if (stats.type == "codec") {
                    val mime = stats.members["mimeType"]?.toString().orEmpty()
                    if (mime.isNotBlank()) codecMap[stats.id] = mime.substringAfter("/")
                }
            }

            report.statsMap.values.forEach { stats ->
                when (stats.type) {
                    "outbound-rtp" -> {
                        val kind = stats.members["kind"]?.toString()
                        if (kind == "video") {
                            outVideoBytes += (stats.members["bytesSent"] as? Number)?.toLong() ?: 0L
                            val cid = stats.members["codecId"]?.toString()
                            if (cid != null && codecMap.containsKey(cid)) {
                                codecName = codecMap[cid].orEmpty()
                            }
                        }
                    }
                    "inbound-rtp" -> {
                        val kind = stats.members["kind"]?.toString()
                        val lost = (stats.members["packetsLost"] as? Number)?.toLong() ?: 0L
                        val recv = (stats.members["packetsReceived"] as? Number)?.toLong() ?: 0L
                        packetsLost += lost.coerceAtLeast(0L)
                        packetsTotal += (recv + lost.coerceAtLeast(0L))
                        if (kind == "video") {
                            inVideoBytes += (stats.members["bytesReceived"] as? Number)?.toLong() ?: 0L
                            width = (stats.members["frameWidth"] as? Number)?.toInt() ?: width
                            height = (stats.members["frameHeight"] as? Number)?.toInt() ?: height
                            fps = (stats.members["framesPerSecond"] as? Number)?.toInt() ?: fps
                            val cid = stats.members["codecId"]?.toString()
                            if (cid != null && codecMap.containsKey(cid) && codecName.isBlank()) {
                                codecName = codecMap[cid].orEmpty()
                            }
                        } else if (kind == "audio") {
                            inAudioBytes += (stats.members["bytesReceived"] as? Number)?.toLong() ?: 0L
                        }
                    }
                    "candidate-pair" -> {
                        val nominated = stats.members["nominated"] as? Boolean ?: false
                        val state = stats.members["state"]?.toString()
                        if (nominated || state == "succeeded") {
                            val rttSec = (stats.members["currentRoundTripTime"] as? Number)?.toDouble() ?: 0.0
                            if (rttSec > 0.0) rttMs = (rttSec * 1000.0).toInt()
                        }
                    }
                }
            }

            val dtSec = if (prevStatsTimestampMs > 0L) ((nowMs - prevStatsTimestampMs) / 1000.0).coerceAtLeast(0.5) else 2.0
            val totalVideoDelta = ((outVideoBytes + inVideoBytes) - (prevBytesSent + prevBytesRecv)).coerceAtLeast(0L)
            val audioDelta = (inAudioBytes - prevAudioBytesRecv).coerceAtLeast(0L)
            val videoKbps = if (prevStatsTimestampMs > 0L) ((totalVideoDelta * 8.0 / 1000.0) / dtSec).toInt() else 0
            val audioKbps = if (prevStatsTimestampMs > 0L) ((audioDelta * 8.0 / 1000.0) / dtSec).toInt() else 0
            val lossPct = if (packetsTotal > 0L) ((packetsLost.toFloat() / packetsTotal.toFloat()) * 100f) else 0f

            prevBytesSent = outVideoBytes
            prevBytesRecv = inVideoBytes
            prevAudioBytesRecv = inAudioBytes
            prevStatsTimestampMs = nowMs

            val resStr = if (width > 0 && height > 0) "${width}x$height" else ""
            val weak = (rttMs > 450) || (lossPct > 6.5f)
            val metrics = CallQualityMetrics(
                avgBitrateKbps = videoKbps + audioKbps,
                videoBitrateKbps = videoKbps,
                audioBitrateKbps = audioKbps,
                rttMs = rttMs,
                packetLossPct = lossPct,
                resolution = resStr,
                fps = fps,
                codec = codecName.ifBlank { "Opus/VP8" },
                isWeakConnection = weak
            )
            _qualityMetrics.value = metrics
            if (cont.isActive) cont.resume(metrics)
        }
    }

    suspend fun createOffer(): SessionDescription? = suspendCancellableCoroutine { cont ->
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }

        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc != null) {
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) {}
                        override fun onSetSuccess() {
                            applyQualityPreset(prefsStore.effectivePreset())
                            if (cont.isActive) cont.resume(desc)
                        }
                        override fun onCreateFailure(p0: String?) {}
                        override fun onSetFailure(err: String?) {
                            if (cont.isActive) cont.resume(desc)
                        }
                    }, desc)
                } else {
                    if (cont.isActive) cont.resume(null)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) {
                if (cont.isActive) cont.resume(null)
            }
            override fun onSetFailure(err: String?) {}
        }, constraints)
    }

    suspend fun createAnswer(): SessionDescription? = suspendCancellableCoroutine { cont ->
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"))
        }

        peerConnection?.createAnswer(object : SdpObserver {
            override fun onCreateSuccess(desc: SessionDescription?) {
                if (desc != null) {
                    peerConnection?.setLocalDescription(object : SdpObserver {
                        override fun onCreateSuccess(p0: SessionDescription?) {}
                        override fun onSetSuccess() {
                            applyQualityPreset(prefsStore.effectivePreset())
                            if (cont.isActive) cont.resume(desc)
                        }
                        override fun onCreateFailure(p0: String?) {}
                        override fun onSetFailure(err: String?) {
                            if (cont.isActive) cont.resume(desc)
                        }
                    }, desc)
                } else {
                    if (cont.isActive) cont.resume(null)
                }
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(err: String?) {
                if (cont.isActive) cont.resume(null)
            }
            override fun onSetFailure(err: String?) {}
        }, constraints)
    }

    suspend fun setRemoteDescription(sdp: String, type: SessionDescription.Type): Boolean = suspendCancellableCoroutine { cont ->
        peerConnection?.setRemoteDescription(object : SdpObserver {
            override fun onCreateSuccess(p0: SessionDescription?) {}
            override fun onSetSuccess() {
                drainIceCandidates()
                applyQualityPreset(prefsStore.effectivePreset())
                if (cont.isActive) cont.resume(true)
            }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(err: String?) {
                if (cont.isActive) cont.resume(false)
            }
        }, SessionDescription(type, sdp))
    }

    fun addIceCandidate(candidate: IceCandidate) {
        synchronized(candidateLock) {
            if (peerConnection?.remoteDescription != null) {
                peerConnection?.addIceCandidate(candidate)
            } else {
                pendingCandidates.add(candidate)
            }
        }
    }

    private fun drainIceCandidates() {
        synchronized(candidateLock) {
            for (candidate in pendingCandidates) {
                peerConnection?.addIceCandidate(candidate)
            }
            pendingCandidates.clear()
        }
    }

    fun toggleMute() {
        val nextMuted = !_isMuted.value
        localAudioTrack?.setEnabled(!nextMuted)
        _isMuted.value = nextMuted
        sendCallEvent("MUTE_STATE", nextMuted.toString())
    }

    fun toggleVideo() {
        val nextEnabled = !_isVideoEnabled.value
        if (nextEnabled && localVideoTrack == null) {
            enableVideoMidCall()
        } else {
            localVideoTrack?.setEnabled(nextEnabled)
            _isVideoEnabled.value = nextEnabled
            updateProximityForState(if (nextEnabled) CallType.VIDEO else CallType.AUDIO)
        }
        sendCallEvent("VIDEO_STATE", nextEnabled.toString())
    }

    fun toggleBackgroundBlur() {
        val next = !_isBlurEnabled.value
        _isBlurEnabled.value = next
        videoProcessor?.backgroundBlurEnabled = next
    }

    fun setGestureDetectionEnabled(enabled: Boolean, sensitivity: GestureSensitivity, cooldownSec: Int) {
        videoProcessor?.gestureReactionsEnabled = enabled
        videoProcessor?.gestureSensitivity = sensitivity
        videoProcessor?.gestureCooldownMs = cooldownSec * 1000L
    }

    fun refreshGesturePack() {
        videoProcessor?.resetGesturePack()
    }

    fun toggleMirror() {
        val next = !_isMirrored.value
        _isMirrored.value = next
        localRenderer?.setMirror(next && _isFrontCamera.value)
    }

    fun flipCamera() {
        cameraCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(isFront: Boolean) {
                _isFrontCamera.value = isFront
                localRenderer?.setMirror(_isMirrored.value && isFront)
            }
            override fun onCameraSwitchError(errorDescription: String?) {}
        })
    }

    fun toggleSpeaker() {
        audioRouter.toggleSpeaker()
        _isSpeakerOn.value = audioRouter.currentRoute.value == AudioRouteType.SPEAKER
        updateProximityForState(if (_isVideoEnabled.value) CallType.VIDEO else CallType.AUDIO)
    }

    fun setAudioRoute(route: AudioRouteType) {
        audioRouter.setRoute(route)
        _isSpeakerOn.value = route == AudioRouteType.SPEAKER
        updateProximityForState(if (_isVideoEnabled.value) CallType.VIDEO else CallType.AUDIO)
    }

    private fun updateProximityForState(callType: CallType) {
        val isAudioEarpiece = (callType == CallType.AUDIO || !_isVideoEnabled.value) &&
            audioRouter.currentRoute.value == AudioRouteType.EARPIECE
        if (isAudioEarpiece) {
            proximityController.enable()
        } else {
            proximityController.disable()
        }
    }

    fun close() {
        try {
            _hasRemoteVideo.value = false
            proximityController.disable()
            audioRouter.stop()
            stopScreenShare()

            videoProcessor?.release()
            videoProcessor = null

            cameraCapturer?.stopCapture()
            cameraCapturer?.dispose()
            cameraCapturer = null

            localVideoTrack?.setEnabled(false)
            localVideoTrack?.dispose()
            localVideoTrack = null

            localAudioTrack?.setEnabled(false)
            localAudioTrack?.dispose()
            localAudioTrack = null

            surfaceTextureHelper?.dispose()
            surfaceTextureHelper = null

            dataChannel?.dispose()
            dataChannel = null

            localRenderer?.release()
            localRenderer = null
            remoteRenderer?.release()
            remoteRenderer = null

            peerConnection?.close()
            peerConnection = null
            peerConnectionFactory?.dispose()
            peerConnectionFactory = null
            eglBase.release()
        } catch (_: Exception) {}
    }
}
