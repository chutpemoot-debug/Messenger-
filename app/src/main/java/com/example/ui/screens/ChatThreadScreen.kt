package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ImageCompression
import com.example.data.VoiceMessagePlayer
import com.example.data.VoiceMessageRecorder
import com.example.data.VoicePlaybackState
import com.example.data.defaultVoiceWaveform
import com.example.data.formatVoiceDuration
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTheme
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.hasBlocked
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.resolvedProfileUrl
import com.example.ui.components.Base64Image
import com.example.ui.components.GroupConversationAvatar
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.components.chatThemeAccentColor
import com.example.ui.components.chatThemeBrush
import com.example.ui.components.conversationOtherUserId
import com.example.ui.components.conversationTitle
import com.example.ui.components.formatMessageBubbleTime
import com.example.ui.components.isUserRecentlyActiveFor
import com.example.ui.viewmodel.ChatThreadViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QuickReactions = listOf("❤️", "😂", "😮", "😢", "😡", "👍")
private val EmojiStickerTray = listOf("❤️", "😂", "🔥", "🎉", "😍", "🙏", "😎", "🥳", "💯", "✨", "👍", "😭")
private val QuickEmojiChoices = listOf("👍", "❤️", "🔥", "😂", "🎉", "🙏", "💯")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    viewModel: ChatThreadViewModel,
    selfProfile: UserPublic,
    usersById: Map<String, UserPublic>,
    isDeveloperAccount: Boolean = false,
    onStartCall: (Conversation, String, UserPublic?) -> Unit = { _, _, _ -> },
    onToggleBlockUser: (targetUserId: String, targetDisplayName: String?, block: Boolean) -> Unit = { _, _, _ -> },
    onModerateUser: (targetUserId: String, accountBanned: Boolean, messagesBlocked: Boolean, callsBlocked: Boolean, banReason: String?) -> Unit = { _, _, _, _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val convState by viewModel.conversation.collectAsStateWithLifecycle()
    val messagesState by viewModel.messages.collectAsStateWithLifecycle()
    val typingState by viewModel.typingUsers.collectAsStateWithLifecycle()
    val dmOtherUser by viewModel.dmOtherUser.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var actionTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showChatInfoSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var showBanConfirmDialog by remember { mutableStateOf(false) }
    var banReasonInput by remember { mutableStateOf("") }
    var showBlockConfirmDialog by remember { mutableStateOf(false) }

    val voiceRecorder = remember(context) { VoiceMessageRecorder(context.applicationContext) }
    val voicePlayer = remember(context) { VoiceMessagePlayer(context.applicationContext) }
    val playbackState by voicePlayer.state.collectAsStateWithLifecycle()

    var isRecordingVoice by remember { mutableStateOf(false) }
    var isSendingVoice by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }
    val recordingWaveformSamples = remember { mutableStateListOf<Int>() }

    val conversation = (convState as? UiState.Success)?.data
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    val startVoiceRecording: () -> Unit = {
        viewModel.clearTypingIndicator()
        showEmojiTray = false
        voicePlayer.stop()
        recordingWaveformSamples.clear()
        recordingElapsedMs = 0L
        voiceRecorder.start()
            .onSuccess {
                isRecordingVoice = true
            }
            .onFailure {
                isRecordingVoice = false
                scope.launch {
                    snackbarHostState.showSnackbar("Unable to start microphone recording.")
                }
            }
    }

    val stopAndSendVoiceRecording: () -> Unit = {
        if (isRecordingVoice && !isSendingVoice) {
            val activeConv = conversation
            val barsSnapshot = recordingWaveformSamples.toList()
            isRecordingVoice = false
            isSendingVoice = true
            scope.launch {
                voiceRecorder.stopAndEncode(barsSnapshot)
                    .onSuccess { clip ->
                        if (activeConv != null) {
                            viewModel.sendVoiceMessage(
                                conv = activeConv,
                                sender = selfProfile,
                                audioBase64 = clip.audioBase64,
                                durationMs = clip.durationMs,
                                waveform = clip.waveform,
                                replyTo = replyTarget
                            )
                            replyTarget = null
                        }
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Voice message too short"
                        snackbarHostState.showSnackbar(msg)
                    }
                recordingWaveformSamples.clear()
                recordingElapsedMs = 0L
                isSendingVoice = false
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission is needed to record voice messages.")
            }
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (!isRecordingVoice) return@LaunchedEffect
        val startedAt = System.currentTimeMillis()
        while (isRecordingVoice) {
            val elapsed = System.currentTimeMillis() - startedAt
            recordingElapsedMs = elapsed
            recordingWaveformSamples.add(voiceRecorder.sampleNormalizedAmplitude())
            if (recordingWaveformSamples.size > 40) {
                recordingWaveformSamples.removeAt(0)
            }
            if (elapsed >= VoiceMessageRecorder.MAX_DURATION_MS) {
                stopAndSendVoiceRecording()
                break
            }
            delay(85L)
        }
    }

    LaunchedEffect(playbackState.isPlaying) {
        while (playbackState.isPlaying) {
            voicePlayer.refreshProgress()
            delay(100L)
        }
    }

    DisposableEffect(viewModel, conversation?.id) {
        onDispose {
            viewModel.clearTypingIndicator()
            voiceRecorder.cancel()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(conversation?.id, conversation?.lastMessageAt, messages.size) {
        viewModel.markReadIfNeeded(conversation)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val activeConv = conversation ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val base64 = ImageCompression.compressUriToBase64(context, uri)
                if (base64 != null) {
                    viewModel.sendImageMessage(
                        conv = activeConv,
                        sender = selfProfile,
                        imageBase64 = base64,
                        caption = inputText.trim(),
                        replyTo = replyTarget
                    )
                    inputText = ""
                    replyTarget = null
                } else {
                    snackbarHostState.showSnackbar("Selected image was too large to compress.")
                }
            }
        }
    }

    val chatTheme = remember(conversation?.themeId) { ChatTheme.fromRaw(conversation?.themeId) }
    val accentColor = chatThemeAccentColor(chatTheme)
    val bubbleBrush = chatThemeBrush(chatTheme)
    val quickEmoji = conversation?.quickEmoji?.ifBlank { "👍" } ?: "👍"
    val fallbackTitle = conversation?.let { conversationTitle(it, viewModel.currentUserId) } ?: "Chat"
    val otherUid = conversation?.let { conversationOtherUserId(it, viewModel.currentUserId) }
    val otherUser = dmOtherUser ?: otherUid?.let { usersById[it] }
    val displayTitle = if (conversation?.conversationType == "GROUP") {
        fallbackTitle
    } else {
        otherUser?.displayName ?: fallbackTitle
    }
    val isDm = conversation?.conversationType == "DM" && otherUser != null
    val isBlockedByMe = isDm && selfProfile.hasBlocked(otherUser?.userId)
    val hasBlockedMe = isDm && otherUser?.hasBlocked(selfProfile.userId) == true
    val isMutuallyBlocked = isBlockedByMe || hasBlockedMe
    val otherOnline = isUserRecentlyActiveFor(selfProfile, otherUser)
    val publicEmail = if (otherUser != null && otherUser.showEmailPublicly && !otherUser.publicEmail.isNullOrBlank()) {
        otherUser.publicEmail
    } else {
        null
    }
    val subtitle = when {
        conversation == null -> ""
        conversation.conversationType == "GROUP" -> "${conversation.participantUids.size} members"
        isMutuallyBlocked -> "Blocked"
        publicEmail != null && otherOnline -> "$publicEmail · ${stringResource(R.string.active_now)}"
        publicEmail != null -> publicEmail
        otherOnline -> stringResource(R.string.active_now)
        else -> "Messenger"
    }

    LaunchedEffect(isMutuallyBlocked, selfProfile.accountBanned, selfProfile.messagesBlocked) {
        if (isMutuallyBlocked || selfProfile.accountBanned || selfProfile.messagesBlocked) {
            viewModel.clearTypingIndicator()
            if (isRecordingVoice) {
                isRecordingVoice = false
                voiceRecorder.cancel()
                recordingWaveformSamples.clear()
                recordingElapsedMs = 0L
            }
        }
    }

    val rawTypingUsers = (typingState as? UiState.Success)?.data.orEmpty()
    var typingNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(rawTypingUsers) {
        typingNowMs = System.currentTimeMillis()
        while (rawTypingUsers.isNotEmpty()) {
            delay(1000L)
            typingNowMs = System.currentTimeMillis()
        }
    }
    val activeTypers = remember(rawTypingUsers, typingNowMs, isMutuallyBlocked, selfProfile, usersById) {
        rawTypingUsers.filter { indicator ->
            val tsMs = indicator.updatedAt?.toDate()?.time
            indicator.userId != viewModel.currentUserId &&
                indicator.composing &&
                !isMutuallyBlocked &&
                !selfProfile.isMutuallyBlockedWith(usersById[indicator.userId]) &&
                usersById[indicator.userId]?.accountBanned != true &&
                tsMs != null &&
                (typingNowMs - tsMs) <= 10_000L
        }
    }
    val typingLabel = remember(activeTypers, conversation?.conversationType, usersById) {
        when {
            activeTypers.isEmpty() -> ""
            conversation?.conversationType != "GROUP" -> "Typing..."
            activeTypers.size == 1 -> {
                val typer = activeTypers.first()
                val firstName = (usersById[typer.userId]?.displayName ?: typer.displayName)
                    .substringBefore(" ")
                    .ifBlank { "Someone" }
                "$firstName is typing..."
            }
            else -> {
                val names = activeTypers.take(2).joinToString(", ") { typer ->
                    (usersById[typer.userId]?.displayName ?: typer.displayName)
                        .substringBefore(" ")
                        .ifBlank { "Someone" }
                }
                if (activeTypers.size > 2) "$names +${activeTypers.size - 2} are typing..."
                else "$names are typing..."
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 1.dp,
                modifier = Modifier.statusBarsPadding()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = accentColor
                            )
                        }

                        if (conversation?.conversationType == "GROUP") {
                            GroupConversationAvatar(
                                conversation = conversation,
                                currentUserId = viewModel.currentUserId,
                                usersById = usersById,
                                size = 40.dp
                            )
                        } else {
                            MessengerAvatar(
                                name = displayTitle,
                                photoUrl = otherUser?.photoUrl ?: otherUid?.let { conversation?.participantPhotos?.get(it) },
                                avatarBase64 = otherUser?.avatarBase64,
                                size = 40.dp,
                                isOnline = otherOnline
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            MessengerDisplayName(
                                name = displayTitle,
                                isDeveloperVerified = otherUser?.developerVerified == true,
                                style = MaterialTheme.typography.titleMedium,
                                badgeSize = 16.dp
                            )
                            AnimatedContent(
                                targetState = typingLabel,
                                label = "chat_header_subtitle"
                            ) { activeTyping ->
                                if (activeTyping.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.testTag("chat_header_typing_indicator")
                                    ) {
                                        TypingDotsIndicator(color = accentColor)
                                        Text(
                                            text = activeTyping,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = accentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else if (subtitle.isNotEmpty()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMutuallyBlocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        val callDisabled = isMutuallyBlocked || selfProfile.callsBlocked || otherUser?.callsBlocked == true || otherUser?.accountBanned == true

                        IconButton(
                            onClick = {
                                if (isMutuallyBlocked) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Calls are disabled because one of you blocked the other.")
                                    }
                                } else {
                                    conversation?.let { conv ->
                                        onStartCall(conv, "AUDIO", otherUser)
                                    }
                                }
                            },
                            enabled = conversation != null,
                            modifier = Modifier.testTag("chat_audio_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Call,
                                contentDescription = "Voice call",
                                tint = if (callDisabled) {
                                    MaterialTheme.colorScheme.outline
                                } else {
                                    accentColor
                                }
                            )
                        }

                        IconButton(
                            onClick = {
                                if (isMutuallyBlocked) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Calls are disabled because one of you blocked the other.")
                                    }
                                } else {
                                    conversation?.let { conv ->
                                        onStartCall(conv, "VIDEO", otherUser)
                                    }
                                }
                            },
                            enabled = conversation != null,
                            modifier = Modifier.testTag("chat_video_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Video call",
                                tint = if (callDisabled) {
                                    MaterialTheme.colorScheme.outline
                                } else {
                                    accentColor
                                }
                            )
                        }

                        IconButton(
                            onClick = {
                                showSearchBar = !showSearchBar
                                if (!showSearchBar) searchQuery = ""
                            },
                            modifier = Modifier.testTag("chat_search_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search in conversation",
                                tint = accentColor
                            )
                        }

                        IconButton(
                            onClick = { showChatInfoSheet = true },
                            modifier = Modifier.testTag("chat_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "Chat info and theme",
                                tint = accentColor
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSearchBar) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search messages...") },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Column {
                    // Reply preview banner
                    if (!isMutuallyBlocked) {
                        replyTarget?.let { target ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Replying to ${if (target.senderId == viewModel.currentUserId) "yourself" else target.senderName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor
                                    )
                                    Text(
                                        text = when (target.messageType) {
                                            "IMAGE" -> "Photo"
                                            "VOICE" -> "Voice message (${formatVoiceDuration(target.audioDurationMs ?: 0L)})"
                                            else -> target.text
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { replyTarget = null },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel reply")
                                }
                            }
                        }

                        // Emoji Sticker Tray
                        AnimatedVisibility(visible = showEmojiTray) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                items(EmojiStickerTray) { emoji ->
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clickable {
                                                conversation?.let { conv ->
                                                    viewModel.sendTextOrEmoji(
                                                        conv = conv,
                                                        sender = selfProfile,
                                                        text = emoji,
                                                        isEmojiOnly = true,
                                                        replyTo = replyTarget
                                                    )
                                                    replyTarget = null
                                                    showEmojiTray = false
                                                }
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = emoji, fontSize = 22.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Composer Row (or Blocked Banner)
                    if (selfProfile.accountBanned || selfProfile.messagesBlocked) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (selfProfile.accountBanned) {
                                        "Your account has been permanently banned."
                                    } else {
                                        "Your messages have been blocked by the Developer."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    } else if (isMutuallyBlocked && otherUser != null) {
                        val otherProfileUrl = otherUser.resolvedProfileUrl()
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                                .testTag("chat_mutual_blocked_banner"),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (isBlockedByMe) {
                                            "You blocked $displayTitle. Messages, calls & online status are off for both sides."
                                        } else {
                                            "Messages, calls & online status are blocked with $displayTitle."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(otherProfileUrl))
                                            scope.launch { snackbarHostState.showSnackbar("Profile URL copied") }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("blocked_copy_url_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Copy ID URL")
                                    }
                                    if (isBlockedByMe) {
                                        Button(
                                            onClick = {
                                                onToggleBlockUser(otherUser.userId, displayTitle, false)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("blocked_unblock_button")
                                        ) {
                                            Text("Unblock")
                                        }
                                    }
                                }
                            }
                        }
                    } else if (isRecordingVoice) {
                        VoiceRecordingBar(
                            elapsedMs = recordingElapsedMs,
                            waveformSamples = recordingWaveformSamples,
                            accentColor = accentColor,
                            onCancel = {
                                isRecordingVoice = false
                                voiceRecorder.cancel()
                                recordingWaveformSamples.clear()
                                recordingElapsedMs = 0L
                            },
                            onSend = stopAndSendVoiceRecording
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = conversation != null && !isSendingVoice,
                                modifier = Modifier.testTag("chat_photo_picker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhotoLibrary,
                                    contentDescription = "Send photo",
                                    tint = accentColor
                                )
                            }

                            IconButton(
                                onClick = { showEmojiTray = !showEmojiTray },
                                enabled = !isSendingVoice,
                                modifier = Modifier.testTag("chat_emoji_tray_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEmotions,
                                    contentDescription = "Stickers and emoji",
                                    tint = accentColor
                                )
                            }

                            if (inputText.isBlank()) {
                                IconButton(
                                    onClick = {
                                        if (conversation == null || isSendingVoice) return@IconButton
                                        val hasPermission = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPermission) {
                                            startVoiceRecording()
                                        } else {
                                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    enabled = conversation != null && !isSendingVoice,
                                    modifier = Modifier.testTag("chat_voice_record_button")
                                ) {
                                    if (isSendingVoice) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            color = accentColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = "Record voice message",
                                            tint = accentColor
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    if (inputText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.message_hint),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = inputText,
                                        onValueChange = { next ->
                                            if (next.length <= 2000) {
                                                inputText = next
                                                viewModel.onComposingChanged(
                                                    conv = conversation,
                                                    sender = selfProfile,
                                                    isComposing = next.isNotEmpty()
                                                )
                                            }
                                        },
                                        maxLines = 4,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(accentColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("chat_message_input")
                                    )
                                }
                            }

                            if (inputText.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        conversation?.let { conv ->
                                            viewModel.sendTextOrEmoji(
                                                conv = conv,
                                                sender = selfProfile,
                                                text = inputText,
                                                isEmojiOnly = false,
                                                replyTo = replyTarget
                                            )
                                            inputText = ""
                                            replyTarget = null
                                        }
                                    },
                                    modifier = Modifier.testTag("chat_send_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = accentColor
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        conversation?.let { conv ->
                                            viewModel.sendTextOrEmoji(
                                                conv = conv,
                                                sender = selfProfile,
                                                text = quickEmoji,
                                                isEmojiOnly = true,
                                                replyTo = replyTarget
                                            )
                                            replyTarget = null
                                        }
                                    },
                                    enabled = conversation != null,
                                    modifier = Modifier.testTag("chat_quick_emoji_button")
                                ) {
                                    Text(text = quickEmoji, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (messagesState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = accentColor)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (messagesState as UiState.Error).message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val filteredMessages = remember(messages, searchQuery) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) messages
                    else messages.filter { it.text.lowercase().contains(q) }
                }

                if (filteredMessages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (conversation?.conversationType == "GROUP") {
                            GroupConversationAvatar(
                                conversation = conversation,
                                currentUserId = viewModel.currentUserId,
                                usersById = usersById,
                                size = 76.dp
                            )
                        } else {
                            MessengerAvatar(
                                name = displayTitle,
                                photoUrl = otherUser?.photoUrl ?: otherUid?.let { conversation?.participantPhotos?.get(it) },
                                avatarBase64 = otherUser?.avatarBase64,
                                size = 76.dp,
                                isOnline = otherOnline
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        MessengerDisplayName(
                            name = displayTitle,
                            isDeveloperVerified = otherUser?.developerVerified == true,
                            style = MaterialTheme.typography.titleLarge,
                            badgeSize = 20.dp
                        )
                        if (publicEmail != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = publicEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "You're connected on Messenger. Say hello!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val seenByOther = conversation != null &&
                        conversation.lastMessageSenderId == viewModel.currentUserId &&
                        conversation.participantUids.any { it != viewModel.currentUserId && it in conversation.readByUids }

                    val listState = remember(viewModel.conversationId) { LazyListState() }
                    var didInitialScroll by remember(viewModel.conversationId, searchQuery.isBlank()) {
                        mutableStateOf(false)
                    }
                    var lastNewestId by remember(viewModel.conversationId) { mutableStateOf<String?>(null) }
                    val newestMsg = filteredMessages.firstOrNull()

                    LaunchedEffect(
                        viewModel.conversationId,
                        filteredMessages.size,
                        newestMsg?.id,
                        searchQuery
                    ) {
                        if (searchQuery.isNotBlank() || filteredMessages.isEmpty()) return@LaunchedEffect
                        if (!didInitialScroll) {
                            listState.scrollToItem(0)
                            didInitialScroll = true
                            lastNewestId = newestMsg?.id
                        } else if (newestMsg != null && newestMsg.id != lastNewestId) {
                            val isOwnMessage = newestMsg.senderId == viewModel.currentUserId
                            val isNearBottom = listState.firstVisibleItemIndex <= 2
                            lastNewestId = newestMsg.id
                            if (isOwnMessage || isNearBottom) {
                                listState.animateScrollToItem(0)
                            }
                        }
                    }

                    val showJumpToLatest by remember(listState) {
                        derivedStateOf {
                            listState.firstVisibleItemIndex > 1 || listState.firstVisibleItemScrollOffset > 140
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        LazyColumn(
                            state = listState,
                            reverseLayout = true,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("chat_messages_list")
                        ) {
                            itemsIndexed(
                                items = filteredMessages,
                                key = { _, msg -> msg.id }
                            ) { index, message ->
                                val isMine = message.senderId == viewModel.currentUserId
                                // Remember reverseLayout = true: index 0 is newest (bottom), index+1 is older (above)
                                val olderMessage = filteredMessages.getOrNull(index + 1)
                                val newerMessage = filteredMessages.getOrNull(index - 1)
                                val isFirstInGroup = olderMessage?.senderId != message.senderId
                                val isLastInGroup = newerMessage?.senderId != message.senderId

                                val senderProfile = usersById[message.senderId]
                                MessageBubbleItem(
                                    message = message,
                                    senderProfile = senderProfile,
                                    isMine = isMine,
                                    isFirstInGroup = isFirstInGroup,
                                    isLastInGroup = isLastInGroup,
                                    isGroupChat = conversation?.conversationType == "GROUP",
                                    bubbleBrush = bubbleBrush,
                                    accentColor = accentColor,
                                    voicePlaybackState = playbackState,
                                    showSeenAvatar = index == 0 && isMine && seenByOther,
                                    seenName = displayTitle,
                                    seenPhotoUrl = otherUser?.photoUrl ?: otherUid?.let { conversation?.participantPhotos?.get(it) },
                                    seenAvatarBase64 = otherUser?.avatarBase64,
                                    onLongClick = { actionTarget = message },
                                    onImageClick = { base64 -> fullscreenImageBase64 = base64 },
                                    onVoiceTogglePlay = { msg ->
                                        val audio = msg.audioBase64 ?: return@MessageBubbleItem
                                        scope.launch {
                                            voicePlayer.togglePlayPause(
                                                messageId = msg.id,
                                                audioBase64 = audio,
                                                fallbackDurationMs = msg.audioDurationMs ?: 0L
                                            ).onFailure {
                                                snackbarHostState.showSnackbar("Could not play voice message.")
                                            }
                                        }
                                    },
                                    onVoiceSeekFraction = { msgId, fraction ->
                                        voicePlayer.seekToFraction(msgId, fraction)
                                    },
                                    onVoiceCycleSpeed = {
                                        voicePlayer.cyclePlaybackSpeed()
                                    }
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showJumpToLatest && searchQuery.isBlank(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp, bottom = 14.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shadowElevation = 6.dp,
                                tonalElevation = 4.dp,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        scope.launch { listState.animateScrollToItem(0) }
                                    }
                                    .testTag("jump_to_latest_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Jump to latest message",
                                        tint = accentColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Sheet (Reactions, Reply, Copy, Unsend)
    actionTarget?.let { target ->
        ModalBottomSheet(onDismissRequest = { actionTarget = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                if (!target.unsent) {
                    if (!isMutuallyBlocked) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            QuickReactions.forEach { emoji ->
                                val selected = target.reactions[viewModel.currentUserId] == emoji
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clickable {
                                            viewModel.toggleReaction(target, emoji)
                                            actionTarget = null
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = emoji, fontSize = 24.sp)
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        ListItem(
                            headlineContent = { Text("Reply") },
                            leadingContent = {
                                Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null)
                            },
                            modifier = Modifier.clickable {
                                replyTarget = target
                                actionTarget = null
                            }
                        )
                    }
                    if (target.text.isNotBlank()) {
                        ListItem(
                            headlineContent = { Text("Copy") },
                            leadingContent = {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                            },
                            modifier = Modifier.clickable {
                                clipboard.setText(AnnotatedString(target.text))
                                actionTarget = null
                                scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                            }
                        )
                    }
                    if (target.senderId == viewModel.currentUserId) {
                        ListItem(
                            headlineContent = {
                                Text("Unsend", color = MaterialTheme.colorScheme.error)
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            modifier = Modifier.clickable {
                                viewModel.unsendMessage(target)
                                actionTarget = null
                            }
                        )
                    }
                } else {
                    Text(
                        text = "This message was unsent (${formatMessageBubbleTime(target.createdAt)}).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
    }

    // Chat Theme & Info Sheet
    if (showChatInfoSheet && conversation != null) {
        val isMuted = viewModel.currentUserId in conversation.mutedByUids
        ModalBottomSheet(onDismissRequest = { showChatInfoSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Chat customization",
                    style = MaterialTheme.typography.titleLarge
                )

                if (conversation.conversationType == "DM" && otherUser != null) {
                    val otherProfileUrl = otherUser.resolvedProfileUrl()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            MessengerAvatar(
                                name = displayTitle,
                                photoUrl = otherUser.photoUrl,
                                avatarBase64 = otherUser.avatarBase64,
                                size = 44.dp,
                                isOnline = otherOnline
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                MessengerDisplayName(
                                    name = displayTitle,
                                    isDeveloperVerified = otherUser.developerVerified,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = otherProfileUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (publicEmail != null) {
                                    Text(
                                        text = publicEmail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(otherProfileUrl))
                                    scope.launch { snackbarHostState.showSnackbar("Profile URL copied") }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy profile URL"
                                )
                            }
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, otherProfileUrl)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share profile URL"))
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share profile URL"
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Theme",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(ChatTheme.entries) { theme ->
                        val selected = theme == chatTheme
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.updateStyle(theme = theme) }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(chatThemeBrush(theme))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                Text(
                    text = "Quick reaction",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickEmojiChoices.forEach { emoji ->
                        val selected = emoji == quickEmoji
                        Surface(
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .clickable { viewModel.updateStyle(quickEmoji = emoji) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }

                HorizontalDivider()

                ListItem(
                    headlineContent = {
                        Text(if (isMuted) "Unmute notifications" else "Mute notifications")
                    },
                    leadingContent = {
                        Icon(
                            imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.clickable {
                        viewModel.toggleMute(conversation)
                    }
                )

                if (conversation.conversationType == "DM" && otherUser != null) {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = if (isBlockedByMe) "Unblock ${otherUser.displayName}" else "Block ${otherUser.displayName}",
                                color = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        },
                        supportingContent = {
                            Text(
                                if (isBlockedByMe) {
                                    "Allow messages, calls & online status again"
                                } else {
                                    "Stops messages, calls & hides online status both ways (ID URL copy still works)"
                                }
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        },
                        modifier = Modifier
                            .clickable {
                                if (isBlockedByMe) {
                                    onToggleBlockUser(otherUser.userId, otherUser.displayName, false)
                                    showChatInfoSheet = false
                                } else {
                                    showBlockConfirmDialog = true
                                }
                            }
                            .testTag("chat_info_user_block_row")
                    )
                }

                if (isDeveloperAccount && conversation.conversationType == "DM" && otherUser != null) {
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Gavel,
                            contentDescription = null,
                            tint = com.example.ui.theme.DeveloperGoldBadge,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Developer Moderation",
                            style = MaterialTheme.typography.titleSmall,
                            color = com.example.ui.theme.DeveloperGoldBadge,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Block messages for ${otherUser.displayName}", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = otherUser.messagesBlocked || otherUser.accountBanned,
                            enabled = !otherUser.accountBanned,
                            onCheckedChange = { blocked ->
                                onModerateUser(
                                    otherUser.userId,
                                    false,
                                    blocked,
                                    otherUser.callsBlocked,
                                    otherUser.banReason
                                )
                            },
                            modifier = Modifier.testTag("chat_info_block_msg_switch")
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Block calls for ${otherUser.displayName}", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = otherUser.callsBlocked || otherUser.accountBanned,
                            enabled = !otherUser.accountBanned,
                            onCheckedChange = { blocked ->
                                onModerateUser(
                                    otherUser.userId,
                                    false,
                                    otherUser.messagesBlocked,
                                    blocked,
                                    otherUser.banReason
                                )
                            },
                            modifier = Modifier.testTag("chat_info_block_call_switch")
                        )
                    }

                    if (otherUser.accountBanned) {
                        OutlinedButton(
                            onClick = {
                                onModerateUser(otherUser.userId, false, false, false, null)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Unban Account")
                        }
                    } else {
                        Button(
                            onClick = {
                                banReasonInput = ""
                                showBanConfirmDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_info_ban_button")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Permanent Ban ID")
                        }
                    }
                }
            }
        }
    }

    if (showBanConfirmDialog && otherUser != null) {
        AlertDialog(
            onDismissRequest = { showBanConfirmDialog = false },
            title = { Text("Permanently ban ${otherUser.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This permanently bans their ID, blocks all messages and calls, and locks them out of Messenger.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = banReasonInput,
                        onValueChange = { if (it.length <= 200) banReasonInput = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showBanConfirmDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onModerateUser(
                            otherUser.userId,
                            true,
                            true,
                            true,
                            banReasonInput.trim().ifEmpty { null }
                        )
                        showBanConfirmDialog = false
                        showChatInfoSheet = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Permanent Ban")
                }
            }
        )
    }

    if (showBlockConfirmDialog && otherUser != null) {
        AlertDialog(
            onDismissRequest = { showBlockConfirmDialog = false },
            title = { Text("Block ${otherUser.displayName}?") },
            text = {
                Text(
                    text = "Neither of you will be able to message each other, call each other, or see each other's online status. Both of you can still copy profile URLs.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirmDialog = false }) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onToggleBlockUser(otherUser.userId, otherUser.displayName, true)
                        showBlockConfirmDialog = false
                        showChatInfoSheet = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_block_user_button")
                ) {
                    Text("Block")
                }
            }
        )
    }

    // Full-screen photo preview
    fullscreenImageBase64?.let { base64 ->
        Dialog(
            onDismissRequest = { fullscreenImageBase64 = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Base64Image(
                    base64 = base64,
                    contentDescription = "Full screen shared photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = { fullscreenImageBase64 = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close photo",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    senderProfile: UserPublic?,
    isMine: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    isGroupChat: Boolean,
    bubbleBrush: Brush,
    accentColor: Color,
    voicePlaybackState: VoicePlaybackState,
    showSeenAvatar: Boolean,
    seenName: String,
    seenPhotoUrl: String?,
    seenAvatarBase64: String?,
    onLongClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onVoiceTogglePlay: (ChatMessage) -> Unit,
    onVoiceSeekFraction: (String, Float) -> Unit,
    onVoiceCycleSpeed: () -> Unit
) {
    val senderName = senderProfile?.displayName ?: message.senderName
    val senderPhotoUrl = senderProfile?.photoUrl ?: message.senderPhotoUrl
    val senderAvatarBase64 = senderProfile?.avatarBase64
    val topOuter = 18.dp
    val bottomOuter = 18.dp
    val topInner = if (isFirstInGroup) 18.dp else 5.dp
    val bottomInner = if (isLastInGroup) 18.dp else 5.dp

    val bubbleShape = if (isMine) {
        RoundedCornerShape(
            topStart = topOuter,
            bottomStart = bottomOuter,
            topEnd = topInner,
            bottomEnd = bottomInner
        )
    } else {
        RoundedCornerShape(
            topStart = topInner,
            bottomStart = bottomInner,
            topEnd = topOuter,
            bottomEnd = bottomOuter
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) 10.dp else 4.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (!isMine && isGroupChat && isFirstInGroup) {
            MessengerDisplayName(
                name = senderName,
                isDeveloperVerified = senderProfile?.developerVerified == true,
                style = MaterialTheme.typography.labelSmall,
                normalColor = MaterialTheme.colorScheme.onSurfaceVariant,
                badgeSize = 12.dp,
                modifier = Modifier.padding(start = 42.dp, bottom = 3.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isMine) {
                if (isLastInGroup) {
                    MessengerAvatar(
                        name = senderName,
                        photoUrl = senderPhotoUrl,
                        avatarBase64 = senderAvatarBase64,
                        size = 28.dp
                    )
                } else {
                    Spacer(modifier = Modifier.width(28.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            Column(
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                modifier = Modifier.widthIn(max = 280.dp)
            ) {
                Text(
                    text = formatMessageBubbleTime(message.createdAt),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("message_timestamp_${message.id}")
                )

                // Quoted reply preview
                if (!message.unsent && !message.replyToText.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = message.replyToSenderName ?: "Reply",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = message.replyToText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                when {
                    message.messageType == "CALL_LOG" -> {
                        val isVideoCall = message.text.contains("Video", ignoreCase = true)
                        val isMissedOrDeclined = message.text.contains("missed", ignoreCase = true) ||
                            message.text.contains("declined", ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongClick
                                )
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isMissedOrDeclined) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.primaryContainer
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isVideoCall) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                            contentDescription = null,
                                            tint = if (isMissedOrDeclined) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatMessageBubbleTime(message.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    message.unsent -> {
                        Surface(
                            shape = bubbleShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline,
                                    bubbleShape
                                )
                        ) {
                            Text(
                                text = if (isMine) "You unsent a message" else "${message.senderName.substringBefore(" ")} unsent a message",
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }

                    message.messageType == "EMOJI" -> {
                        Text(
                            text = message.text,
                            fontSize = 40.sp,
                            modifier = Modifier
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongClick
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }

                    message.messageType == "VOICE" && !message.audioBase64.isNullOrBlank() -> {
                        val isThisActive = voicePlaybackState.messageId == message.id
                        val isPlayingThis = isThisActive && voicePlaybackState.isPlaying
                        val totalDurationMs = if (isThisActive && voicePlaybackState.durationMs > 0L) {
                            voicePlaybackState.durationMs
                        } else {
                            message.audioDurationMs ?: 0L
                        }
                        val currentPosMs = if (isThisActive) voicePlaybackState.positionMs else 0L
                        val progress = if (totalDurationMs > 0L) {
                            (currentPosMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val bars = remember(message.id, message.audioWaveform) {
                            if (message.audioWaveform.isNotEmpty()) message.audioWaveform
                            else defaultVoiceWaveform(message.id, 28)
                        }
                        val contentColor = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                        val secondaryColor = if (isMine) {
                            Color.White.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val activeBarColor = if (isMine) Color.White else accentColor
                        val inactiveBarColor = if (isMine) {
                            Color.White.copy(alpha = 0.35f)
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.32f)
                        }

                        Box(
                            modifier = Modifier
                                .clip(bubbleShape)
                                .then(
                                    if (isMine) Modifier.background(bubbleBrush)
                                    else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                .combinedClickable(
                                    onClick = { onVoiceTogglePlay(message) },
                                    onLongClick = onLongClick
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("voice_message_bubble_${message.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.widthIn(min = 210.dp, max = 264.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isMine) Color.White.copy(alpha = 0.22f) else accentColor.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .clickable { onVoiceTogglePlay(message) }
                                        .testTag("voice_play_button_${message.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isPlayingThis) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlayingThis) "Pause voice message" else "Play voice message",
                                            tint = if (isMine) Color.White else accentColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(26.dp)
                                    ) {
                                        bars.forEachIndexed { idx, amplitude ->
                                            val barFraction = (idx + 0.5f) / bars.size.toFloat()
                                            val isPlayed = isThisActive && progress > 0f && barFraction <= progress
                                            val barHeightDp = (5f + (amplitude / 100f) * 19f).dp
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(26.dp)
                                                    .clickable {
                                                        if (isThisActive) {
                                                            onVoiceSeekFraction(message.id, idx.toFloat() / bars.size.toFloat())
                                                        } else {
                                                            onVoiceTogglePlay(message)
                                                        }
                                                    }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.5.dp)
                                                        .height(barHeightDp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(if (isPlayed) activeBarColor else inactiveBarColor)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        val timeLabel = if (isThisActive && currentPosMs > 0L) {
                                            "${formatVoiceDuration(currentPosMs)} / ${formatVoiceDuration(totalDurationMs)}"
                                        } else {
                                            formatVoiceDuration(totalDurationMs)
                                        }
                                        Text(
                                            text = timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryColor
                                        )

                                        if (isThisActive) {
                                            val speedLabel = when (voicePlaybackState.playbackSpeed) {
                                                1.5f -> "1.5x"
                                                2f -> "2x"
                                                else -> "1x"
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isMine) Color.White.copy(alpha = 0.2f) else accentColor.copy(alpha = 0.14f),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(onClick = onVoiceCycleSpeed)
                                            ) {
                                                Text(
                                                    text = speedLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = contentColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    message.messageType == "IMAGE" && !message.imageBase64.isNullOrBlank() -> {
                        Column(
                            modifier = Modifier
                                .clip(bubbleShape)
                                .combinedClickable(
                                    onClick = { onImageClick(message.imageBase64) },
                                    onLongClick = onLongClick
                                )
                        ) {
                            Base64Image(
                                base64 = message.imageBase64,
                                contentDescription = "Shared photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .widthIn(min = 180.dp, max = 240.dp)
                                    .height(210.dp)
                                    .clip(bubbleShape)
                            )
                            if (message.text.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .then(
                                            if (isMine) Modifier.background(bubbleBrush)
                                            else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = message.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .clip(bubbleShape)
                                .then(
                                    if (isMine) Modifier.background(bubbleBrush)
                                    else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                )
                                .combinedClickable(
                                    onClick = {},
                                    onLongClick = onLongClick
                                )
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Reactions pill row
                if (!message.unsent && message.reactions.isNotEmpty()) {
                    val distinctEmojis = message.reactions.values.distinct().take(4).joinToString("")
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shadowElevation = 2.dp,
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clickable(onClick = onLongClick)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(text = distinctEmojis, fontSize = 13.sp)
                            if (message.reactions.size > 1) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${message.reactions.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showSeenAvatar) {
            Spacer(modifier = Modifier.height(3.dp))
            MessengerAvatar(
                name = seenName,
                photoUrl = seenPhotoUrl,
                avatarBase64 = seenAvatarBase64,
                size = 16.dp
            )
        }
    }
}

@Composable
private fun VoiceRecordingBar(
    elapsedMs: Long,
    waveformSamples: List<Int>,
    accentColor: Color,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "voice_rec_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice_rec_dot"
    )
    val barsToRender = remember(waveformSamples.size, waveformSamples.lastOrNull()) {
        val tail = waveformSamples.takeLast(24)
        if (tail.size >= 24) tail
        else List(24 - tail.size) { 18 } + tail
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("voice_recording_bar")
    ) {
        IconButton(
            onClick = onCancel,
            modifier = Modifier.testTag("voice_record_cancel_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Discard voice recording",
                tint = MaterialTheme.colorScheme.error
            )
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .graphicsLayer { alpha = dotAlpha }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                )
                Text(
                    text = formatVoiceDuration(elapsedMs),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(24.dp)
                ) {
                    barsToRender.forEach { level ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((4f + (level / 100f) * 18f).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(accentColor.copy(alpha = 0.85f))
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Surface(
            shape = CircleShape,
            color = accentColor,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onSend)
                .testTag("voice_record_send_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send voice message",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun TypingDotsIndicator(color: Color) {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        repeat(3) { index ->
            val phase by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 520, delayMillis = index * 140),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "typing_dot_$index"
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .graphicsLayer {
                        alpha = phase
                        translationY = -(phase - 0.25f) * 3.5f
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
