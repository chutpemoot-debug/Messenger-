package com.example.ui.viewmodel

import android.content.Context
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.calls.CallForegroundService
import com.example.calls.MessengerNotificationHelper
import com.example.calls.WebRtcCallManager
import com.example.data.MessengerRepository
import com.example.data.model.AppVersionPolicy
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTheme
import com.example.data.model.Conversation
import com.example.data.model.ProfileLinks
import com.example.data.model.Story
import com.example.data.model.StoryGradient
import com.example.data.model.ThemeMode
import com.example.data.model.TypingIndicator
import com.example.data.model.UiState
import com.example.data.model.UserPrivate
import com.example.data.model.UserPublic
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.resolvedHandle
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack

private fun <T> Flow<T>.toUiStateFlow(
    scope: kotlinx.coroutines.CoroutineScope,
    tag: String,
    fallbackMessage: String,
    started: SharingStarted = SharingStarted.WhileSubscribed(5000L)
): StateFlow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(tag, fallbackMessage, rootError)
            emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
        }
        .stateIn(
            scope = scope,
            started = started,
            initialValue = UiState.Loading
        )

data class IncomingMessageBanner(
    val conversationId: String,
    val senderName: String,
    val senderPhotoUrl: String?,
    val senderAvatarBase64: String?,
    val senderDeveloperVerified: Boolean,
    val messageText: String,
    val groupTitle: String?,
    val timestampMs: Long
)

class MessengerHomeViewModel(
    private val appContext: Context,
    private val repository: MessengerRepository,
    val currentUserId: String,
    firebaseUser: FirebaseUser?
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val privateProfile: StateFlow<UiState<UserPrivate?>> =
        repository.observePrivateProfile(currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load settings")

    val ownPublicProfile: StateFlow<UiState<UserPublic?>> =
        repository.observeOwnPublicProfile(currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load profile", SharingStarted.Eagerly)

    val publicUsers: StateFlow<UiState<List<UserPublic>>> =
        repository.observePublicUsers()
            .toUiStateFlow(viewModelScope, TAG, "Failed to load people", SharingStarted.Eagerly)

    val conversations: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load chats", SharingStarted.Eagerly)

    val stories: StateFlow<UiState<List<Story>>> =
        repository.observeStories()
            .toUiStateFlow(viewModelScope, TAG, "Failed to load stories")

    val activeCalls: StateFlow<UiState<List<CallSession>>> =
        repository.observeActiveCalls(currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load calls", SharingStarted.Eagerly)

    val versionPolicy: StateFlow<AppVersionPolicy> =
        repository.observeVersionPolicy()
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Version policy listener failed", error)
                emit(AppVersionPolicy())
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppVersionPolicy())

    private val _currentCallSession = MutableStateFlow<CallSession?>(null)
    val currentCallSession: StateFlow<CallSession?> = _currentCallSession.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(false)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _peerConnectionState = MutableStateFlow("Connecting")
    val peerConnectionState: StateFlow<String> = _peerConnectionState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _inAppMessageBanner = MutableStateFlow<IncomingMessageBanner?>(null)
    val inAppMessageBanner: StateFlow<IncomingMessageBanner?> = _inAppMessageBanner.asStateFlow()

    private var webRtcManager: WebRtcCallManager? = null
    private var webRtcCallId: String? = null
    private var callSessionJob: Job? = null
    private var iceCandidatesJob: Job? = null
    private var videoTracksJob: Job? = null
    private var ringbackToneJob: Job? = null
    private var incomingRingtone: Ringtone? = null

    private var trackedCallId: String? = null
    private var activeConversationId: String? = null
    private var isAppInForeground: Boolean = true
    private var seededInitialConversations = false
    private val lastNotifiedMessageKeys = mutableMapOf<String, String>()
    private val notifiedIncomingIds = mutableSetOf<String>()
    private val notifiedEndedIds = mutableSetOf<String>()
    private val processedIceIds = mutableSetOf<String>()
    private var appliedRemoteSdpForCallId: String? = null
    private var answeringCallId: String? = null

    init {
        MessengerNotificationHelper.ensureChannels(appContext)
        if (firebaseUser != null) {
            viewModelScope.launch {
                repository.syncUserProfileOnSignIn(firebaseUser)
                    .onFailure { _events.tryEmit(it.localizedMessage ?: "Profile sync failed") }
            }
        }
        observeIncomingAndActiveCalls()
        observeIncomingMessageNotifications()
    }

    fun setActiveConversationId(conversationId: String?) {
        activeConversationId = conversationId
        if (!conversationId.isNullOrBlank() && isAppInForeground) {
            MessengerNotificationHelper.cancelMessageNotification(appContext, conversationId)
            if (_inAppMessageBanner.value?.conversationId == conversationId) {
                _inAppMessageBanner.value = null
            }
        }
    }

    fun setAppInForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        val openConvId = activeConversationId
        if (inForeground && !openConvId.isNullOrBlank()) {
            MessengerNotificationHelper.cancelMessageNotification(appContext, openConvId)
            if (_inAppMessageBanner.value?.conversationId == openConvId) {
                _inAppMessageBanner.value = null
            }
        }
    }

    fun dismissMessageBanner() {
        _inAppMessageBanner.value = null
    }

    private fun observeIncomingMessageNotifications() {
        viewModelScope.launch {
            repository.observeConversations(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Message notification listener failed", error)
                }
                .collect { convList ->
                    val usersMap = (publicUsers.value as? UiState.Success)?.data
                        .orEmpty()
                        .associateBy { it.userId }
                    val selfProfile = (ownPublicProfile.value as? UiState.Success)?.data
                    if (selfProfile?.accountBanned == true) return@collect

                    val nowMs = System.currentTimeMillis()
                    if (!seededInitialConversations) {
                        seededInitialConversations = true
                        convList.forEach { conv ->
                            if (conv.lastMessageText.isNotBlank()) {
                                lastNotifiedMessageKeys[conv.id] = buildMessageSignature(conv)
                                val msgTimeMs = conv.lastMessageAt?.toDate()?.time ?: 0L
                                val isFreshUnread = msgTimeMs > 0L &&
                                    (nowMs - msgTimeMs) in 0L..90_000L &&
                                    currentUserId !in conv.readByUids &&
                                    conv.lastMessageSenderId.isNotBlank() &&
                                    conv.lastMessageSenderId != currentUserId &&
                                    currentUserId !in conv.mutedByUids &&
                                    !(isAppInForeground && conv.id == activeConversationId)
                                if (isFreshUnread) {
                                    dispatchIncomingMessageAlert(conv, usersMap, selfProfile, msgTimeMs)
                                }
                            }
                        }
                        return@collect
                    }

                    convList.forEach { conv ->
                        val isRead = currentUserId in conv.readByUids
                        if (isRead) {
                            MessengerNotificationHelper.cancelMessageNotification(appContext, conv.id)
                        }

                        if (conv.lastMessageText.isBlank()) return@forEach
                        val signature = buildMessageSignature(conv)
                        val prevSignature = lastNotifiedMessageKeys.put(conv.id, signature)
                        if (prevSignature == signature) return@forEach

                        val senderId = conv.lastMessageSenderId
                        if (senderId.isBlank() || senderId == currentUserId) return@forEach
                        if (isRead || currentUserId in conv.mutedByUids) return@forEach
                        if (isAppInForeground && conv.id == activeConversationId) return@forEach

                        val timestampMs = conv.lastMessageAt?.toDate()?.time ?: nowMs
                        dispatchIncomingMessageAlert(conv, usersMap, selfProfile, timestampMs)
                    }
                }
        }
    }

    private fun dispatchIncomingMessageAlert(
        conv: Conversation,
        usersMap: Map<String, UserPublic>,
        selfProfile: UserPublic?,
        timestampMs: Long
    ) {
        val senderId = conv.lastMessageSenderId
        val senderProfile = usersMap[senderId]
        if (conv.conversationType == "DM" && selfProfile.isMutuallyBlockedWith(senderProfile)) {
            return
        }
        val senderName = senderProfile?.displayName
            ?: conv.lastMessageSenderName.takeIf { it.isNotBlank() }
            ?: conv.participantNames[senderId]?.takeIf { it.isNotBlank() }
            ?: "Messenger Friend"
        val isGroup = conv.conversationType == "GROUP"

        MessengerNotificationHelper.showIncomingMessageNotification(
            context = appContext,
            conversationId = conv.id,
            selfName = selfProfile?.displayName ?: "Me",
            senderName = senderName,
            senderAvatarBase64 = senderProfile?.avatarBase64,
            messageText = conv.lastMessageText,
            timestampMs = timestampMs,
            isGroupChat = isGroup,
            groupTitle = conv.groupTitle
        )

        if (!MessengerNotificationHelper.hasNotificationPermission(appContext)) {
            runCatching {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(appContext, uri)?.play()
            }
        }

        _inAppMessageBanner.value = IncomingMessageBanner(
            conversationId = conv.id,
            senderName = senderName,
            senderPhotoUrl = senderProfile?.photoUrl ?: conv.participantPhotos[senderId],
            senderAvatarBase64 = senderProfile?.avatarBase64,
            senderDeveloperVerified = senderProfile?.developerVerified == true,
            messageText = conv.lastMessageText,
            groupTitle = if (isGroup) conv.groupTitle else null,
            timestampMs = timestampMs
        )
    }

    private fun buildMessageSignature(conv: Conversation): String =
        "${conv.lastMessageSenderId}|${conv.lastMessageAt?.seconds}|${conv.lastMessageAt?.nanoseconds}|${conv.lastMessageText}"

    private fun observeIncomingAndActiveCalls() {
        viewModelScope.launch {
            repository.observeActiveCalls(currentUserId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Active calls listener failed", error)
                }
                .collect { calls ->
                    val self = (ownPublicProfile.value as? UiState.Success)?.data
                    if (self?.callsBlocked == true || self?.accountBanned == true) {
                        return@collect
                    }

                    val usersMap = (publicUsers.value as? UiState.Success)?.data
                        .orEmpty()
                        .associateBy { it.userId }
                    val active = calls.firstOrNull { call ->
                        if (call.participantUids.size <= 2) {
                            val peerUid = call.participantUids.firstOrNull { it != currentUserId }
                            val peer = peerUid?.let { usersMap[it] }
                            !self.isMutuallyBlockedWith(peer)
                        } else {
                            true
                        }
                    }
                    if (active != null) {
                        val currentTracked = _currentCallSession.value
                        val canAdopt = trackedCallId == null ||
                            currentTracked == null ||
                            currentTracked.status == "ENDED" ||
                            currentTracked.status == "DECLINED"
                        if (canAdopt && trackedCallId != active.id) {
                            attachCallObserver(active.id)
                        }
                    }
                }
        }
    }

    fun focusCallById(callId: String) {
        if (callId.isBlank()) return
        if (trackedCallId != callId) {
            attachCallObserver(callId)
        }
    }

    private fun attachCallObserver(callId: String) {
        trackedCallId = callId
        processedIceIds.clear()
        appliedRemoteSdpForCallId = null
        answeringCallId = null
        callSessionJob?.cancel()
        callSessionJob = viewModelScope.launch {
            repository.observeCallSession(callId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Call session listener failed", error)
                }
                .collect { session ->
                    _currentCallSession.value = session
                    if (session != null) {
                        onCallSessionUpdated(session)
                    } else {
                        cleanupActiveCallMedia(callId)
                    }
                }
        }
    }

    private fun resolvePeerDisplayName(session: CallSession): String {
        val users = (publicUsers.value as? UiState.Success)?.data.orEmpty().associateBy { it.userId }
        return if (session.callerId == currentUserId) {
            val otherUid = session.participantUids.firstOrNull { it != currentUserId }
            otherUid?.let { users[it]?.displayName } ?: "Messenger Contact"
        } else {
            users[session.callerId]?.displayName ?: session.callerName.ifBlank { "Messenger Caller" }
        }
    }

    private fun onCallSessionUpdated(session: CallSession) {
        val self = (ownPublicProfile.value as? UiState.Success)?.data
        val usersMap = (publicUsers.value as? UiState.Success)?.data.orEmpty().associateBy { it.userId }
        if (session.participantUids.size <= 2) {
            val peerUid = session.participantUids.firstOrNull { it != currentUserId }
            val peer = peerUid?.let { usersMap[it] }
            if (self.isMutuallyBlockedWith(peer)) {
                cleanupActiveCallMedia(session.id)
                return
            }
        }
        val isOutgoing = session.callerId == currentUserId
        val peerName = resolvePeerDisplayName(session)

        when (session.status) {
            "RINGING" -> {
                if (!isOutgoing) {
                    if (notifiedIncomingIds.add(session.id)) {
                        MessengerNotificationHelper.showIncomingCallNotification(
                            context = appContext,
                            callId = session.id,
                            callerName = peerName,
                            callType = session.callType
                        )
                    }
                    startIncomingRingtone()
                } else {
                    CallForegroundService.startOrUpdate(
                        context = appContext,
                        callId = session.id,
                        peerName = peerName,
                        callType = session.callType,
                        statusText = "Calling..."
                    )
                    startOutgoingRingback()
                }
            }

            "CONNECTED" -> {
                stopTones()
                MessengerNotificationHelper.cancelCallNotification(appContext, session.id)
                CallForegroundService.startOrUpdate(
                    context = appContext,
                    callId = session.id,
                    peerName = peerName,
                    callType = session.callType,
                    statusText = if (session.callType == "VIDEO") "Video call connected" else "Voice call connected"
                )
                ensureWebRtcReady(session)

                val manager = webRtcManager
                if (manager != null && appliedRemoteSdpForCallId != session.id) {
                    if (isOutgoing) {
                        val answerSdp = session.answerSdp
                        if (!answerSdp.isNullOrBlank()) {
                            appliedRemoteSdpForCallId = session.id
                            manager.setRemoteAnswer(answerSdp)
                        }
                    } else {
                        val offerSdp = session.offerSdp
                        if (!offerSdp.isNullOrBlank()) {
                            appliedRemoteSdpForCallId = session.id
                            manager.handleOfferAndCreateAnswer(offerSdp) { answerSdp ->
                                viewModelScope.launch {
                                    repository.updateCallAnswer(session.id, answerSdp)
                                }
                            }
                        }
                    }
                }
            }

            "ENDED", "DECLINED" -> {
                cleanupActiveCallMedia(session.id)
                if (!isOutgoing && session.status == "ENDED" && session.connectedAt == null && notifiedEndedIds.add(session.id)) {
                    val missedLabel = if (session.callType == "VIDEO") "Missed video call" else "Missed voice call"
                    MessengerNotificationHelper.showCallEndedNotification(
                        context = appContext,
                        callId = session.id,
                        peerName = peerName,
                        summaryText = missedLabel
                    )
                }
            }
        }
    }

    private fun ensureWebRtcReady(session: CallSession) {
        if (webRtcCallId == session.id && webRtcManager != null) return
        disposeWebRtc()

        val isVideo = session.callType == "VIDEO"
        _isMuted.value = false
        _isSpeakerOn.value = isVideo
        _peerConnectionState.value = "Connecting audio..."

        val manager = WebRtcCallManager(
            context = appContext,
            isVideoCall = isVideo,
            onLocalIceCandidate = { sdpMid, sdpMLineIndex, candidate ->
                viewModelScope.launch {
                    repository.addIceCandidate(session.id, sdpMid, sdpMLineIndex, candidate)
                }
            },
            onConnectionStateChanged = { state ->
                _peerConnectionState.value = when (state) {
                    PeerConnection.PeerConnectionState.CONNECTED -> "Audio connected"
                    PeerConnection.PeerConnectionState.CONNECTING -> "Connecting audio..."
                    PeerConnection.PeerConnectionState.FAILED -> "Connection lost"
                    PeerConnection.PeerConnectionState.DISCONNECTED -> "Reconnecting..."
                    PeerConnection.PeerConnectionState.CLOSED -> "Call ended"
                    else -> "Preparing call..."
                }
            }
        )
        webRtcManager = manager
        webRtcCallId = session.id

        videoTracksJob?.cancel()
        videoTracksJob = viewModelScope.launch {
            launch { manager.localVideoTrack.collect { _localVideoTrack.value = it } }
            launch { manager.remoteVideoTrack.collect { _remoteVideoTrack.value = it } }
        }

        iceCandidatesJob?.cancel()
        iceCandidatesJob = viewModelScope.launch {
            repository.observeIceCandidates(session.id)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "ICE candidate listener failed", error)
                }
                .collect { candidates ->
                    candidates.forEach { ice ->
                        if (ice.senderId != currentUserId && processedIceIds.add(ice.id)) {
                            manager.addRemoteIceCandidate(ice.sdpMid, ice.sdpMLineIndex, ice.candidate)
                        }
                    }
                }
        }
    }

    private fun startIncomingRingtone() {
        if (incomingRingtone?.isPlaying == true) return
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            ringtone?.play()
            incomingRingtone = ringtone
        }
    }

    private fun startOutgoingRingback() {
        if (ringbackToneJob?.isActive == true) return
        ringbackToneJob = viewModelScope.launch {
            val toneGen = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 45) }.getOrNull()
            try {
                while (isActive) {
                    runCatching { toneGen?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1400) }
                    delay(3400L)
                }
            } finally {
                runCatching { toneGen?.stopTone() }
                runCatching { toneGen?.release() }
            }
        }
    }

    private fun stopTones() {
        ringbackToneJob?.cancel()
        ringbackToneJob = null
        runCatching { incomingRingtone?.stop() }
        incomingRingtone = null
    }

    private fun disposeWebRtc() {
        iceCandidatesJob?.cancel()
        iceCandidatesJob = null
        videoTracksJob?.cancel()
        videoTracksJob = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        runCatching { webRtcManager?.dispose() }
        webRtcManager = null
        webRtcCallId = null
        processedIceIds.clear()
        appliedRemoteSdpForCallId = null
    }

    private fun cleanupActiveCallMedia(callId: String) {
        stopTones()
        MessengerNotificationHelper.cancelCallNotification(appContext, callId)
        CallForegroundService.stop(appContext)
        disposeWebRtc()
    }

    fun getEglContext() = webRtcManager?.eglBase?.eglBaseContext

    fun toggleMute() {
        val next = !_isMuted.value
        _isMuted.value = next
        webRtcManager?.setMuted(next)
    }

    fun toggleSpeaker() {
        val next = !_isSpeakerOn.value
        _isSpeakerOn.value = next
        webRtcManager?.setSpeakerphone(next)
    }

    fun switchCamera() {
        webRtcManager?.switchCamera()
    }

    fun dismissCallSummary() {
        val session = _currentCallSession.value
        if (session != null && (session.status == "ENDED" || session.status == "DECLINED")) {
            callSessionJob?.cancel()
            callSessionJob = null
            trackedCallId = null
            _currentCallSession.value = null
        }
    }

    fun isDeveloperAccount(firebaseUser: FirebaseUser?): Boolean =
        repository.isDeveloperUser(firebaseUser)

    fun remainingNameChangeDays(profile: UserPublic?, firebaseUser: FirebaseUser?): Int =
        repository.remainingNameChangeDays(profile, firebaseUser)

    fun fallbackSelfProfile(firebaseUser: FirebaseUser?): UserPublic {
        val existing = (ownPublicProfile.value as? UiState.Success)?.data
        if (existing != null) return existing
        val displayName = firebaseUser?.displayName ?: firebaseUser?.email?.substringBefore("@") ?: "Me"
        val handle = ProfileLinks.generateDefaultHandle(displayName, currentUserId)
        return UserPublic(
            userId = currentUserId,
            displayName = displayName,
            photoUrl = firebaseUser?.photoUrl?.toString(),
            developerVerified = repository.isDeveloperUser(firebaseUser),
            profileHandle = handle,
            profileUrl = ProfileLinks.buildProfileUrl(handle),
            activeStatusVisible = true,
            discoverable = true
        )
    }

    fun findUserByProfileUrl(
        rawInput: String,
        onResult: (UserPublic?) -> Unit
    ) {
        val handle = ProfileLinks.extractHandle(rawInput)
        if (handle == null) {
            _events.tryEmit("Enter a valid Messenger profile URL or username.")
            onResult(null)
            return
        }
        val cachedUsers = (publicUsers.value as? UiState.Success)?.data.orEmpty()
        val cachedMatch = cachedUsers.firstOrNull { user ->
            user.resolvedHandle().equals(handle, ignoreCase = true) ||
                user.userId.equals(handle, ignoreCase = true)
        }
        if (cachedMatch != null) {
            onResult(cachedMatch)
            return
        }
        viewModelScope.launch {
            repository.findUserByProfileUrl(rawInput)
                .onSuccess { match ->
                    if (match == null) {
                        _events.tryEmit("No Messenger profile found for that URL.")
                    }
                    onResult(match)
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not search profile URL.")
                    onResult(null)
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(currentUserId, mode)
                .onFailure { _events.tryEmit("Could not update appearance") }
        }
    }

    fun setActiveStatusVisible(visible: Boolean) {
        viewModelScope.launch {
            repository.updateActiveStatusVisible(currentUserId, visible)
                .onFailure { _events.tryEmit("Could not update active status") }
        }
    }

    fun setDiscoverable(discoverable: Boolean) {
        viewModelScope.launch {
            repository.updateDiscoverable(currentUserId, discoverable)
                .onFailure { _events.tryEmit("Could not update discoverability") }
        }
    }

    fun saveNote(noteText: String) {
        viewModelScope.launch {
            repository.updateNote(currentUserId, noteText)
                .onSuccess {
                    _events.tryEmit(if (noteText.isBlank()) "Note cleared" else "Note shared")
                }
                .onFailure { _events.tryEmit("Could not update note") }
        }
    }

    fun updateCustomProfile(
        displayName: String,
        avatarBase64: String? = null,
        clearCustomAvatar: Boolean = false
    ) {
        viewModelScope.launch {
            repository.updateCustomProfile(
                uid = currentUserId,
                displayName = displayName,
                avatarBase64 = avatarBase64,
                clearCustomAvatar = clearCustomAvatar
            ).onSuccess {
                _events.tryEmit("Profile updated")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not update profile")
            }
        }
    }

    fun setPublicEmailVisibility(showPublicly: Boolean) {
        viewModelScope.launch {
            repository.updatePublicEmailVisibility(currentUserId, showPublicly)
                .onSuccess {
                    _events.tryEmit(
                        if (showPublicly) "Email is now visible on your profile"
                        else "Email hidden from public profile"
                    )
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not update email visibility")
                }
        }
    }

    fun toggleBlockUser(
        targetUserId: String,
        targetDisplayName: String?,
        block: Boolean
    ) {
        viewModelScope.launch {
            repository.toggleBlockUser(currentUserId, targetUserId, block)
                .onSuccess {
                    val name = targetDisplayName?.takeIf { it.isNotBlank() } ?: "User"
                    _events.tryEmit(
                        if (block) {
                            "$name blocked. Messages, calls & online status are hidden both ways. Profile URL can still be copied."
                        } else {
                            "$name unblocked."
                        }
                    )
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not update block status")
                }
        }
    }

    fun openDirectChat(
        otherUser: UserPublic,
        firebaseUser: FirebaseUser?,
        onNavigateToChat: (String) -> Unit
    ) {
        val self = fallbackSelfProfile(firebaseUser)
        if (self.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (self.messagesBlocked) {
            _events.tryEmit("Your messaging has been blocked by the Developer.")
            return
        }
        val sortedIds = listOf(currentUserId, otherUser.userId).distinct().sorted()
        val expectedDmId = if (sortedIds.size == 2) "dm_${sortedIds[0]}_${sortedIds[1]}" else null
        val existingDm = (conversations.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == expectedDmId }
        if (existingDm != null) {
            onNavigateToChat(existingDm.id)
            return
        }
        if (self.isMutuallyBlockedWith(otherUser)) {
            _events.tryEmit("Blocked users can't message each other. You can still copy their profile URL.")
            return
        }
        viewModelScope.launch {
            repository.ensureDirectConversation(self, otherUser)
                .onSuccess { convId -> onNavigateToChat(convId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not open chat") }
        }
    }

    fun createGroupChat(
        selectedUsers: List<UserPublic>,
        groupTitle: String,
        firebaseUser: FirebaseUser?,
        onNavigateToChat: (String) -> Unit
    ) {
        val self = fallbackSelfProfile(firebaseUser)
        if (self.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (self.messagesBlocked) {
            _events.tryEmit("Your messaging has been blocked by the Developer.")
            return
        }
        viewModelScope.launch {
            repository.createGroupConversation(self, selectedUsers, groupTitle)
                .onSuccess { convId -> onNavigateToChat(convId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not create group") }
        }
    }

    fun toggleReadState(conversation: Conversation) {
        viewModelScope.launch {
            val isRead = currentUserId in conversation.readByUids
            val result = if (isRead) {
                repository.markConversationUnread(conversation, currentUserId)
            } else {
                repository.markConversationRead(conversation, currentUserId)
            }
            result.onFailure { _events.tryEmit("Could not update read status") }
        }
    }

    fun toggleMute(conversation: Conversation) {
        viewModelScope.launch {
            repository.toggleMuteConversation(conversation, currentUserId)
                .onFailure { _events.tryEmit("Could not update mute setting") }
        }
    }

    fun togglePin(conversation: Conversation) {
        viewModelScope.launch {
            repository.togglePinConversation(conversation, currentUserId)
                .onFailure { _events.tryEmit("Could not update pin setting") }
        }
    }

    fun createStory(
        storyType: String,
        caption: String,
        gradient: StoryGradient,
        imageBase64: String?,
        firebaseUser: FirebaseUser?
    ) {
        viewModelScope.launch {
            repository.createStory(
                author = fallbackSelfProfile(firebaseUser),
                storyType = storyType,
                caption = caption,
                gradient = gradient,
                imageBase64 = imageBase64
            ).onSuccess {
                _events.tryEmit("Added to your story")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not share story")
            }
        }
    }

    fun markStoryViewed(story: Story) {
        viewModelScope.launch {
            repository.markStoryViewed(story, currentUserId)
        }
    }

    fun deleteStory(storyId: String) {
        viewModelScope.launch {
            repository.deleteStory(storyId)
                .onSuccess { _events.tryEmit("Story deleted") }
                .onFailure { _events.tryEmit("Could not delete story") }
        }
    }

    fun sendStoryReply(
        author: UserPublic,
        replyText: String,
        firebaseUser: FirebaseUser?,
        onSent: () -> Unit
    ) {
        val self = fallbackSelfProfile(firebaseUser)
        if (self.accountBanned || self.messagesBlocked) {
            _events.tryEmit("Your messaging has been blocked by the Developer.")
            return
        }
        if (self.isMutuallyBlockedWith(author)) {
            _events.tryEmit("You can't reply because messaging is blocked between you two.")
            return
        }
        viewModelScope.launch {
            repository.ensureDirectConversation(self, author)
                .onSuccess { convId ->
                    val conv = Conversation(
                        id = convId,
                        conversationType = "DM",
                        participantUids = listOf(currentUserId, author.userId).distinct().sorted(),
                        participantNames = mapOf(
                            currentUserId to self.displayName,
                            author.userId to author.displayName
                        )
                    )
                    repository.sendMessage(
                        conversation = conv,
                        sender = self,
                        messageType = "TEXT",
                        text = "Replied to story: $replyText"
                    ).onSuccess {
                        _events.tryEmit("Reply sent to ${author.displayName}")
                        onSent()
                    }.onFailure {
                        _events.tryEmit("Could not send reply")
                    }
                }
                .onFailure { _events.tryEmit("Could not open chat for reply") }
        }
    }

    fun moderateUser(
        targetUserId: String,
        accountBanned: Boolean,
        messagesBlocked: Boolean,
        callsBlocked: Boolean,
        banReason: String? = null
    ) {
        viewModelScope.launch {
            repository.updateUserModeration(
                targetUserId = targetUserId,
                accountBanned = accountBanned,
                messagesBlocked = messagesBlocked,
                callsBlocked = callsBlocked,
                banReason = banReason
            ).onSuccess {
                val statusMsg = when {
                    accountBanned -> "Account permanently banned"
                    messagesBlocked && callsBlocked -> "Messages and calls blocked for user"
                    messagesBlocked -> "Messages blocked for user"
                    callsBlocked -> "Calls blocked for user"
                    else -> "All restrictions removed for user"
                }
                _events.tryEmit(statusMsg)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Moderation action failed")
            }
        }
    }

    fun startCall(
        conversation: Conversation,
        caller: UserPublic,
        callType: String,
        otherUser: UserPublic? = null
    ) {
        if (caller.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (caller.callsBlocked) {
            _events.tryEmit("Your calls have been blocked by the Developer.")
            return
        }
        if (conversation.conversationType == "DM" && caller.isMutuallyBlockedWith(otherUser)) {
            _events.tryEmit("Calls are disabled because one of you blocked the other.")
            return
        }
        if (conversation.conversationType == "DM" && (otherUser?.accountBanned == true || otherUser?.callsBlocked == true)) {
            _events.tryEmit("Calls are blocked for ${otherUser.displayName}.")
            return
        }
        viewModelScope.launch {
            repository.startCall(conversation, caller, callType)
                .onSuccess { callId ->
                    val newSession = CallSession(
                        id = callId,
                        conversationId = conversation.id,
                        callerId = currentUserId,
                        callerName = caller.displayName,
                        callerPhotoUrl = caller.photoUrl,
                        participantUids = conversation.participantUids,
                        callType = callType,
                        status = "RINGING"
                    )
                    _currentCallSession.value = newSession
                    attachCallObserver(callId)
                    ensureWebRtcReady(newSession)
                    webRtcManager?.createOffer { offerSdp ->
                        viewModelScope.launch {
                            repository.updateCallOffer(callId, offerSdp)
                        }
                    }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not start call") }
        }
    }

    fun answerCall(callId: String) {
        val existingSession = _currentCallSession.value?.takeIf { it.id == callId }
        val self = (ownPublicProfile.value as? UiState.Success)?.data
        val usersMap = (publicUsers.value as? UiState.Success)?.data.orEmpty().associateBy { it.userId }
        if (existingSession != null && existingSession.participantUids.size <= 2) {
            val peerUid = existingSession.participantUids.firstOrNull { it != currentUserId }
            if (self.isMutuallyBlockedWith(peerUid?.let { usersMap[it] })) {
                _events.tryEmit("Calls are disabled because one of you blocked the other.")
                return
            }
        }
        if (answeringCallId == callId) return
        answeringCallId = callId
        stopTones()
        MessengerNotificationHelper.cancelCallNotification(appContext, callId)
        focusCallById(callId)

        viewModelScope.launch {
            repository.answerCall(callId)
                .onSuccess {
                    val session = _currentCallSession.value?.takeIf { it.id == callId }
                    if (session != null) {
                        ensureWebRtcReady(session)
                        val offer = session.offerSdp
                        if (!offer.isNullOrBlank() && appliedRemoteSdpForCallId != callId) {
                            appliedRemoteSdpForCallId = callId
                            webRtcManager?.handleOfferAndCreateAnswer(offer) { answerSdp ->
                                viewModelScope.launch {
                                    repository.updateCallAnswer(callId, answerSdp)
                                }
                            }
                        }
                    }
                }
                .onFailure {
                    answeringCallId = null
                    _events.tryEmit(it.localizedMessage ?: "Could not answer call")
                }
        }
    }

    fun declineCall(callId: String) {
        cleanupActiveCallMedia(callId)
        viewModelScope.launch {
            repository.declineCall(callId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not decline call") }
        }
    }

    fun endCall(callId: String) {
        cleanupActiveCallMedia(callId)
        viewModelScope.launch {
            repository.endCall(callId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not end call") }
        }
    }

    fun updateVersionPolicy(
        minSupportedVersionCode: Int,
        blockedVersionCodes: List<Int>,
        latestVersionCode: Int? = null,
        latestVersionName: String? = null,
        releaseNotes: String? = null,
        blockReason: String? = null,
        updateUrl: String? = null
    ) {
        viewModelScope.launch {
            repository.updateVersionPolicy(
                minSupportedVersionCode = minSupportedVersionCode,
                blockedVersionCodes = blockedVersionCodes,
                latestVersionCode = latestVersionCode,
                latestVersionName = latestVersionName,
                releaseNotes = releaseNotes,
                blockReason = blockReason,
                updateUrl = updateUrl
            )
                .onSuccess {
                    _events.tryEmit("App version policy updated")
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not update version policy")
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopTones()
        CallForegroundService.stop(appContext)
        trackedCallId?.let { MessengerNotificationHelper.cancelCallNotification(appContext, it) }
        disposeWebRtc()
    }

    private companion object {
        const val TAG = "MessengerHomeVM"
    }
}

class ChatThreadViewModel(
    private val repository: MessengerRepository,
    val currentUserId: String,
    val conversationId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    val conversation: StateFlow<UiState<Conversation?>> =
        repository.observeConversation(conversationId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load conversation", SharingStarted.Eagerly)

    @OptIn(ExperimentalCoroutinesApi::class)
    val dmOtherUser: StateFlow<UserPublic?> =
        conversation
            .flatMapLatest { state ->
                val conv = (state as? UiState.Success)?.data
                val otherUid = if (conv?.conversationType == "DM") {
                    conv.participantUids.firstOrNull { it != currentUserId }
                } else {
                    null
                }
                if (otherUid != null) {
                    repository.observePublicUser(otherUid)
                } else {
                    flowOf(null)
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    val messages: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(conversationId, currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load messages", SharingStarted.Eagerly)

    val typingUsers: StateFlow<UiState<List<TypingIndicator>>> =
        repository.observeTypingUsers(conversationId, currentUserId)
            .toUiStateFlow(viewModelScope, TAG, "Failed to load typing indicators", SharingStarted.WhileSubscribed(5000L))

    private var typingInactivityJob: Job? = null
    private var lastTypingWriteMs: Long = 0L
    private var isLocallyMarkedTyping: Boolean = false

    fun onComposingChanged(
        conv: Conversation?,
        sender: UserPublic,
        isComposing: Boolean
    ) {
        if (
            !isComposing ||
            conv == null ||
            sender.accountBanned ||
            sender.messagesBlocked ||
            (conv.conversationType == "DM" && sender.isMutuallyBlockedWith(dmOtherUser.value))
        ) {
            clearTypingIndicator()
            return
        }

        typingInactivityJob?.cancel()
        typingInactivityJob = viewModelScope.launch {
            delay(TYPING_INACTIVITY_TIMEOUT_MS)
            clearTypingIndicator()
        }

        val now = System.currentTimeMillis()
        if (!isLocallyMarkedTyping || now - lastTypingWriteMs >= TYPING_HEARTBEAT_INTERVAL_MS) {
            isLocallyMarkedTyping = true
            lastTypingWriteMs = now
            viewModelScope.launch {
                repository.updateTypingStatus(conv, sender, composing = true)
            }
        }
    }

    fun clearTypingIndicator() {
        typingInactivityJob?.cancel()
        typingInactivityJob = null
        if (!isLocallyMarkedTyping) return
        isLocallyMarkedTyping = false
        lastTypingWriteMs = 0L
        viewModelScope.launch {
            repository.clearTypingStatus(conversationId, currentUserId)
        }
    }

    private fun resetLocalTypingTracking() {
        typingInactivityJob?.cancel()
        typingInactivityJob = null
        isLocallyMarkedTyping = false
        lastTypingWriteMs = 0L
    }

    fun markReadIfNeeded(conv: Conversation?) {
        if (conv == null || currentUserId in conv.readByUids) return
        viewModelScope.launch {
            repository.markConversationRead(conv, currentUserId)
        }
    }

    fun sendTextOrEmoji(
        conv: Conversation,
        sender: UserPublic,
        text: String,
        isEmojiOnly: Boolean,
        replyTo: ChatMessage?
    ) {
        if (sender.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (sender.messagesBlocked) {
            _events.tryEmit("Your messages have been blocked by the Developer.")
            return
        }
        if (conv.conversationType == "DM" && sender.isMutuallyBlockedWith(dmOtherUser.value)) {
            _events.tryEmit("Messaging is disabled because one of you blocked the other.")
            return
        }
        resetLocalTypingTracking()
        val messageType = if (isEmojiOnly) "EMOJI" else "TEXT"
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conv,
                sender = sender,
                messageType = messageType,
                text = text,
                imageBase64 = null,
                replyTo = replyTo
            ).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to send message")
            }
        }
    }

    fun sendImageMessage(
        conv: Conversation,
        sender: UserPublic,
        imageBase64: String,
        caption: String,
        replyTo: ChatMessage?
    ) {
        if (sender.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (sender.messagesBlocked) {
            _events.tryEmit("Your messages have been blocked by the Developer.")
            return
        }
        if (conv.conversationType == "DM" && sender.isMutuallyBlockedWith(dmOtherUser.value)) {
            _events.tryEmit("Messaging is disabled because one of you blocked the other.")
            return
        }
        resetLocalTypingTracking()
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conv,
                sender = sender,
                messageType = "IMAGE",
                text = caption,
                imageBase64 = imageBase64,
                replyTo = replyTo
            ).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to send photo")
            }
        }
    }

    fun sendVoiceMessage(
        conv: Conversation,
        sender: UserPublic,
        audioBase64: String,
        durationMs: Long,
        waveform: List<Int>,
        replyTo: ChatMessage?
    ) {
        if (sender.accountBanned) {
            _events.tryEmit("Your account has been permanently banned.")
            return
        }
        if (sender.messagesBlocked) {
            _events.tryEmit("Your messages have been blocked by the Developer.")
            return
        }
        if (conv.conversationType == "DM" && sender.isMutuallyBlockedWith(dmOtherUser.value)) {
            _events.tryEmit("Messaging is disabled because one of you blocked the other.")
            return
        }
        resetLocalTypingTracking()
        viewModelScope.launch {
            repository.sendMessage(
                conversation = conv,
                sender = sender,
                messageType = "VOICE",
                text = "",
                audioBase64 = audioBase64,
                audioDurationMs = durationMs,
                audioWaveform = waveform,
                replyTo = replyTo
            ).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to send voice message")
            }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(conversationId, message, currentUserId, emoji)
                .onFailure { _events.tryEmit("Could not update reaction") }
        }
    }

    fun unsendMessage(message: ChatMessage) {
        viewModelScope.launch {
            repository.unsendMessage(conversationId, message)
                .onFailure { _events.tryEmit("Could not unsend message") }
        }
    }

    fun updateStyle(theme: ChatTheme? = null, quickEmoji: String? = null, groupTitle: String? = null) {
        viewModelScope.launch {
            repository.updateConversationStyle(conversationId, theme, quickEmoji, groupTitle)
                .onFailure { _events.tryEmit("Could not update chat style") }
        }
    }

    fun toggleMute(conv: Conversation) {
        viewModelScope.launch {
            repository.toggleMuteConversation(conv, currentUserId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        typingInactivityJob?.cancel()
        typingInactivityJob = null
        if (isLocallyMarkedTyping) {
            isLocallyMarkedTyping = false
            lastTypingWriteMs = 0L
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                repository.clearTypingStatus(conversationId, currentUserId)
            }
        }
    }

    private companion object {
        const val TAG = "ChatThreadVM"
        const val TYPING_HEARTBEAT_INTERVAL_MS = 3_000L
        const val TYPING_INACTIVITY_TIMEOUT_MS = 5_000L
    }
}
