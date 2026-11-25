package com.example.pingroom.call.data

import android.content.Context
import com.example.pingroom.data.model.CallType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpSender
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack

class WebRtcClient(
    private val context: Context,
    private val onIceCandidateGenerated: (IceCandidate) -> Unit
) {
    val eglBase: EglBase = EglBase.create()
    private var peerConnectionFactory: PeerConnectionFactory? = null
    var peerConnection: PeerConnection? = null
        private set

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private var videoCapturer: CameraVideoCapturer? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrack: VideoTrack? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null

    private val _isMuted = MutableStateFlow(false)
    val isMuted = _isMuted.asStateFlow()

    private val _isVideoEnabled = MutableStateFlow(true)
    val isVideoEnabled = _isVideoEnabled.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn = _isSpeakerOn.asStateFlow()

    init {
        initPeerConnectionFactory()
    }

    private fun initPeerConnectionFactory() {
        val options = PeerConnectionFactory.InitializationOptions.builder(context)
            .setEnableInternalTracer(true)
            .createInitializationOptions()
        PeerConnectionFactory.initialize(options)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(eglBase.eglBaseContext))
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true))
            .setOptions(PeerConnectionFactory.Options())
            .createPeerConnectionFactory()
    }

    fun initLocalMedia(callType: CallType, localRenderer: SurfaceViewRenderer?) {
        // Audio Track
        val audioConstraints = MediaConstraints()
        audioSource = peerConnectionFactory?.createAudioSource(audioConstraints)
        localAudioTrack = peerConnectionFactory?.createAudioTrack("101", audioSource)

        // Video Track (if video call)
        if (callType == CallType.VIDEO) {
            surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
            videoCapturer = createCameraCapturer()
            videoSource = peerConnectionFactory?.createVideoSource(videoCapturer?.isScreencast ?: false)

            videoCapturer?.initialize(surfaceTextureHelper, context, videoSource?.capturerObserver)
            // 720p @ 30 fps default
            videoCapturer?.startCapture(1280, 720, 30)

            localVideoTrack = peerConnectionFactory?.createVideoTrack("102", videoSource)
            if (localRenderer != null) {
                localVideoTrack?.addSink(localRenderer)
            }
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(context)
        val deviceNames = enumerator.deviceNames

        // Prefer front camera
        for (deviceName in deviceNames) {
            if (enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null)
            }
        }
        // Fallback to back camera
        for (deviceName in deviceNames) {
            if (!enumerator.isFrontFacing(deviceName)) {
                return enumerator.createCapturer(deviceName, null)
            }
        }
        return null
    }

    fun createPeerConnection(observer: PeerConnection.Observer) {
        val iceServers = listOf(
            // Primary Google Public STUN
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            // Secondary STUN
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            // Configurable TURN Server (Placeholder for production TURN credentials)
            PeerConnection.IceServer.builder("turn:turn.example.com:3478")
                .setUsername("turn_user_placeholder")
                .setPassword("turn_password_placeholder")
                .createIceServer()
        )

        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        peerConnection = peerConnectionFactory?.createPeerConnection(rtcConfig, observer)

        // Add local tracks
        localAudioTrack?.let { peerConnection?.addTrack(it, listOf("mediaStream")) }
        localVideoTrack?.let { peerConnection?.addTrack(it, listOf("mediaStream")) }
    }

    fun toggleMute() {
        val current = _isMuted.value
        localAudioTrack?.setEnabled(current) // inverted
        _isMuted.value = !current
    }

    fun toggleVideo() {
        val current = _isVideoEnabled.value
        localVideoTrack?.setEnabled(!current)
        _isVideoEnabled.value = !current
    }

    fun flipCamera() {
        videoCapturer?.switchCamera(null)
    }

    fun close() {
        try {
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
            surfaceTextureHelper?.dispose()
            peerConnection?.close()
            peerConnection = null
            peerConnectionFactory?.dispose()
            eglBase.release()
        } catch (_: Exception) {}
    }
}
