package com.example.pingroom.call.data

import android.content.Context
import com.example.pingroom.data.model.CallType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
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
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import kotlin.coroutines.resume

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

    private var remoteVideoTrack: VideoTrack? = null
    private var remoteRenderer: SurfaceViewRenderer? = null
    private var localRenderer: SurfaceViewRenderer? = null
    private val pendingCandidates = mutableListOf<IceCandidate>()

    private val _hasRemoteVideo = MutableStateFlow(false)
    val hasRemoteVideo = _hasRemoteVideo.asStateFlow()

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

    fun initLocalMedia(callType: CallType) {
        if (peerConnectionFactory == null) {
            initPeerConnectionFactory()
        }

        // Audio Track
        if (localAudioTrack == null) {
            val audioConstraints = MediaConstraints()
            audioSource = peerConnectionFactory?.createAudioSource(audioConstraints)
            localAudioTrack = peerConnectionFactory?.createAudioTrack("101", audioSource)
        }

        // Video Track (if video call)
        if (callType == CallType.VIDEO && localVideoTrack == null) {
            surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
            videoCapturer = createCameraCapturer()
            videoSource = peerConnectionFactory?.createVideoSource(videoCapturer?.isScreencast ?: false)

            videoCapturer?.initialize(surfaceTextureHelper, context, videoSource?.capturerObserver)
            try {
                videoCapturer?.startCapture(640, 480, 30)
            } catch (_: Exception) {
                try {
                    videoCapturer?.startCapture(320, 240, 15)
                } catch (_: Exception) {}
            }

            localVideoTrack = peerConnectionFactory?.createVideoTrack("102", videoSource)
            localRenderer?.let { localVideoTrack?.addSink(it) }
        }
    }

    fun setLocalRenderer(renderer: SurfaceViewRenderer) {
        localRenderer = renderer
        localVideoTrack?.addSink(renderer)
    }

    fun setRemoteRenderer(renderer: SurfaceViewRenderer) {
        remoteRenderer = renderer
        remoteVideoTrack?.addSink(renderer)
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = if (Camera2Enumerator.isSupported(context)) {
            Camera2Enumerator(context)
        } else {
            Camera1Enumerator(true)
        }
        val deviceNames = enumerator.deviceNames

        // Prefer front camera
        for (deviceName in deviceNames) {
            if (enumerator.isFrontFacing(deviceName)) {
                try {
                    val capturer = enumerator.createCapturer(deviceName, null)
                    if (capturer != null) return capturer
                } catch (_: Exception) {}
            }
        }
        // Fallback to back camera
        for (deviceName in deviceNames) {
            try {
                val capturer = enumerator.createCapturer(deviceName, null)
                if (capturer != null) return capturer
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
                customObserver?.onIceConnectionChange(state)
                if (state == PeerConnection.IceConnectionState.DISCONNECTED ||
                    state == PeerConnection.IceConnectionState.FAILED ||
                    state == PeerConnection.IceConnectionState.CLOSED) {
                    onPeerDisconnected?.invoke()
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

        // Add local tracks to peer connection
        localAudioTrack?.let { peerConnection?.addTrack(it, listOf("mediaStream")) }
        localVideoTrack?.let { peerConnection?.addTrack(it, listOf("mediaStream")) }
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
                if (cont.isActive) cont.resume(true)
            }
            override fun onCreateFailure(p0: String?) {}
            override fun onSetFailure(err: String?) {
                if (cont.isActive) cont.resume(false)
            }
        }, SessionDescription(type, sdp))
    }

    fun addIceCandidate(candidate: IceCandidate) {
        if (peerConnection?.remoteDescription != null) {
            peerConnection?.addIceCandidate(candidate)
        } else {
            pendingCandidates.add(candidate)
        }
    }

    private fun drainIceCandidates() {
        for (candidate in pendingCandidates) {
            peerConnection?.addIceCandidate(candidate)
        }
        pendingCandidates.clear()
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

    fun toggleSpeaker() {
        val current = _isSpeakerOn.value
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
        audioManager?.let { am ->
            am.mode = android.media.AudioManager.MODE_IN_COMMUNICATION
            am.isSpeakerphoneOn = !current
            _isSpeakerOn.value = !current
        }
    }

    fun close() {
        try {
            _hasRemoteVideo.value = false
            videoCapturer?.stopCapture()
            videoCapturer?.dispose()
            videoCapturer = null

            localVideoTrack?.setEnabled(false)
            localVideoTrack?.dispose()
            localVideoTrack = null

            localAudioTrack?.setEnabled(false)
            localAudioTrack?.dispose()
            localAudioTrack = null

            surfaceTextureHelper?.dispose()
            surfaceTextureHelper = null

            localRenderer?.release()
            localRenderer = null
            remoteRenderer?.release()
            remoteRenderer = null

            peerConnection?.close()
            peerConnection = null
            peerConnectionFactory?.dispose()
            peerConnectionFactory = null
            eglBase.release()

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? android.media.AudioManager
            audioManager?.mode = android.media.AudioManager.MODE_NORMAL
            audioManager?.isSpeakerphoneOn = false
        } catch (_: Exception) {}
    }
}
