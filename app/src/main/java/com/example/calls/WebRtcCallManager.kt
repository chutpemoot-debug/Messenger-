package com.example.calls

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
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
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.atomic.AtomicBoolean

class WebRtcCallManager(
    context: Context,
    private val isVideoCall: Boolean,
    private val onLocalIceCandidate: (sdpMid: String, sdpMLineIndex: Int, candidate: String) -> Unit,
    private val onConnectionStateChanged: (PeerConnection.PeerConnectionState) -> Unit
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val previousAudioMode = audioManager.mode
    @Suppress("DEPRECATION")
    private val previousSpeakerOn = audioManager.isSpeakerphoneOn

    private val disposed = AtomicBoolean(false)
    private var remoteDescriptionSet = false
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val lock = Any()

    val eglBase: EglBase = EglBase.create()

    private val audioDeviceModule: JavaAudioDeviceModule
    private val peerConnectionFactory: PeerConnectionFactory
    private var peerConnection: PeerConnection? = null

    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    init {
        ensureFactoryInitialized(appContext)

        audioDeviceModule = JavaAudioDeviceModule.builder(appContext)
            .setUseHardwareAcousticEchoCanceler(JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported())
            .setUseHardwareNoiseSuppressor(JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported())
            .createAudioDeviceModule()

        val encoderFactory = DefaultVideoEncoderFactory(eglBase.eglBaseContext, true, true)
        val decoderFactory = DefaultVideoDecoderFactory(eglBase.eglBaseContext)

        peerConnectionFactory = PeerConnectionFactory.builder()
            .setAudioDeviceModule(audioDeviceModule)
            .setVideoEncoderFactory(encoderFactory)
            .setVideoDecoderFactory(decoderFactory)
            .createPeerConnectionFactory()

        configureAudioRouting(speakerOn = isVideoCall)
        createPeerConnection()
        attachLocalTracks()
    }

    private fun configureAudioRouting(speakerOn: Boolean) {
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphone(speakerOn)
        }
    }

    fun setSpeakerphone(speakerOn: Boolean) {
        if (disposed.get()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val targetType = if (speakerOn) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                } else {
                    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
                val device = audioManager.availableCommunicationDevices.firstOrNull {
                    it.type == targetType
                }
                if (device != null) {
                    audioManager.setCommunicationDevice(device)
                    return
                }
            }
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = speakerOn
        }
    }

    fun setMuted(muted: Boolean) {
        if (disposed.get()) return
        runCatching {
            localAudioTrack?.setEnabled(!muted)
            audioDeviceModule.setMicrophoneMute(muted)
        }
    }

    private fun createPeerConnection() {
        val iceServers = listOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer()
        )
        val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            iceTransportsType = PeerConnection.IceTransportsType.ALL
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        peerConnection = peerConnectionFactory.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) {}

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {}

                override fun onIceConnectionReceivingChange(receiving: Boolean) {}

                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) {}

                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate == null || disposed.get()) return
                    onLocalIceCandidate(
                        candidate.sdpMid ?: "0",
                        candidate.sdpMLineIndex,
                        candidate.sdp
                    )
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) {}

                override fun onAddStream(stream: MediaStream?) {
                    val firstVideo = stream?.videoTracks?.firstOrNull()
                    if (firstVideo != null) {
                        _remoteVideoTrack.value = firstVideo
                    }
                }

                override fun onRemoveStream(stream: MediaStream?) {}

                override fun onDataChannel(dataChannel: DataChannel?) {}

                override fun onRenegotiationNeeded() {}

                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    val track = receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onTrack(transceiver: RtpTransceiver?) {
                    val track = transceiver?.receiver?.track()
                    if (track is VideoTrack) {
                        _remoteVideoTrack.value = track
                    }
                }

                override fun onConnectionChange(newState: PeerConnection.PeerConnectionState?) {
                    if (newState != null && !disposed.get()) {
                        onConnectionStateChanged(newState)
                    }
                }
            }
        )
    }

    private fun attachLocalTracks() {
        val pc = peerConnection ?: return

        val hasAudioPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasAudioPermission) {
            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val source = peerConnectionFactory.createAudioSource(audioConstraints)
            val track = peerConnectionFactory.createAudioTrack("ARDAMSa0", source).apply {
                setEnabled(true)
            }
            audioSource = source
            localAudioTrack = track
            pc.addTrack(track, listOf("ARDAMS"))
        }

        val hasCameraPermission = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (isVideoCall && hasCameraPermission) {
            val capturer = createCameraCapturer()
            if (capturer != null) {
                val texHelper = SurfaceTextureHelper.create("CaptureThread", eglBase.eglBaseContext)
                val vSource = peerConnectionFactory.createVideoSource(capturer.isScreencast)
                capturer.initialize(texHelper, appContext, vSource.capturerObserver)
                runCatching { capturer.startCapture(640, 480, 24) }
                val vTrack = peerConnectionFactory.createVideoTrack("ARDAMSv0", vSource).apply {
                    setEnabled(true)
                }
                videoCapturer = capturer
                surfaceTextureHelper = texHelper
                videoSource = vSource
                _localVideoTrack.value = vTrack
                pc.addTrack(vTrack, listOf("ARDAMS"))
            }
        }
    }

    private fun createCameraCapturer(): CameraVideoCapturer? {
        val enumerator = Camera2Enumerator(appContext)
        val deviceNames = enumerator.deviceNames
        val frontName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
        val chosen = frontName ?: deviceNames.firstOrNull() ?: return null
        return enumerator.createCapturer(chosen, null)
    }

    fun switchCamera() {
        if (disposed.get()) return
        runCatching { videoCapturer?.switchCamera(null) }
    }

    fun createOffer(onOfferReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        if (disposed.get()) return
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(
                MediaConstraints.KeyValuePair(
                    "OfferToReceiveVideo",
                    if (isVideoCall) "true" else "false"
                )
            )
        }
        pc.createOffer(
            object : SimpleSdpObserver("createOffer") {
                override fun onCreateSuccess(sdp: SessionDescription?) {
                    if (sdp == null || disposed.get()) return
                    pc.setLocalDescription(
                        object : SimpleSdpObserver("setLocalOffer") {
                            override fun onSetSuccess() {
                                if (!disposed.get()) {
                                    onOfferReady(sdp.description)
                                }
                            }
                        },
                        sdp
                    )
                }
            },
            constraints
        )
    }

    fun handleOfferAndCreateAnswer(offerSdp: String, onAnswerReady: (String) -> Unit) {
        val pc = peerConnection ?: return
        if (disposed.get()) return
        val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver("setRemoteOffer") {
                override fun onSetSuccess() {
                    if (disposed.get()) return
                    markRemoteDescriptionReady()
                    val constraints = MediaConstraints().apply {
                        mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                        mandatory.add(
                            MediaConstraints.KeyValuePair(
                                "OfferToReceiveVideo",
                                if (isVideoCall) "true" else "false"
                            )
                        )
                    }
                    pc.createAnswer(
                        object : SimpleSdpObserver("createAnswer") {
                            override fun onCreateSuccess(sdp: SessionDescription?) {
                                if (sdp == null || disposed.get()) return
                                pc.setLocalDescription(
                                    object : SimpleSdpObserver("setLocalAnswer") {
                                        override fun onSetSuccess() {
                                            if (!disposed.get()) {
                                                onAnswerReady(sdp.description)
                                            }
                                        }
                                    },
                                    sdp
                                )
                            }
                        },
                        constraints
                    )
                }
            },
            remoteOffer
        )
    }

    fun setRemoteAnswer(answerSdp: String) {
        val pc = peerConnection ?: return
        if (disposed.get()) return
        val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
        pc.setRemoteDescription(
            object : SimpleSdpObserver("setRemoteAnswer") {
                override fun onSetSuccess() {
                    if (!disposed.get()) {
                        markRemoteDescriptionReady()
                    }
                }
            },
            remoteAnswer
        )
    }

    fun addRemoteIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        if (disposed.get()) return
        val ice = IceCandidate(sdpMid, sdpMLineIndex, candidate)
        synchronized(lock) {
            if (!remoteDescriptionSet) {
                pendingRemoteCandidates.add(ice)
                return
            }
        }
        runCatching { peerConnection?.addIceCandidate(ice) }
    }

    private fun markRemoteDescriptionReady() {
        val toDrain: List<IceCandidate>
        synchronized(lock) {
            remoteDescriptionSet = true
            toDrain = pendingRemoteCandidates.toList()
            pendingRemoteCandidates.clear()
        }
        toDrain.forEach { ice ->
            runCatching { peerConnection?.addIceCandidate(ice) }
        }
    }

    fun dispose() {
        if (!disposed.compareAndSet(false, true)) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            }
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = previousSpeakerOn
            audioManager.mode = previousAudioMode
        }
        runCatching { videoCapturer?.stopCapture() }
        runCatching { videoCapturer?.dispose() }
        videoCapturer = null

        runCatching { _localVideoTrack.value = null }
        runCatching { _remoteVideoTrack.value = null }

        runCatching { videoSource?.dispose() }
        videoSource = null

        runCatching { surfaceTextureHelper?.dispose() }
        surfaceTextureHelper = null

        runCatching { localAudioTrack?.dispose() }
        localAudioTrack = null

        runCatching { audioSource?.dispose() }
        audioSource = null

        runCatching { peerConnection?.close() }
        runCatching { peerConnection?.dispose() }
        peerConnection = null

        runCatching { audioDeviceModule.release() }
        runCatching { peerConnectionFactory.dispose() }
        runCatching { eglBase.release() }
    }

    private open class SimpleSdpObserver(private val label: String) : SdpObserver {
        override fun onCreateSuccess(sdp: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(error: String?) {
            Log.w(TAG, "$label create failure: $error")
        }

        override fun onSetFailure(error: String?) {
            Log.w(TAG, "$label set failure: $error")
        }
    }

    companion object {
        private const val TAG = "WebRtcCallManager"
        private val factoryInitialized = AtomicBoolean(false)

        private fun ensureFactoryInitialized(context: Context) {
            if (factoryInitialized.compareAndSet(false, true)) {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(context)
                        .createInitializationOptions()
                )
            }
        }
    }
}
