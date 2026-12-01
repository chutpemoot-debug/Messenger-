package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.Story
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.hasBlocked
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.resolvedProfileUrl
import com.example.ui.components.GroupConversationAvatar
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.components.NoteSpeechBubble
import com.example.ui.components.conversationOtherUserId
import com.example.ui.components.conversationTitle
import com.example.ui.components.formatMessengerTimestamp
import com.example.ui.components.isUserRecentlyActiveFor
import com.example.ui.theme.MessengerBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(
    currentUserId: String,
    selfProfile: UserPublic,
    conversationsState: UiState<List<Conversation>>,
    usersState: UiState<List<UserPublic>>,
    storiesState: UiState<List<Story>>,
    onOpenConversation: (String) -> Unit,
    onOpenNewMessage: () -> Unit,
    onOpenPeopleTab: () -> Unit,
    onStartDirectChat: (UserPublic) -> Unit,
    onSaveNote: (String) -> Unit,
    onToggleRead: (Conversation) -> Unit,
    onToggleMute: (Conversation) -> Unit,
    onTogglePin: (Conversation) -> Unit,
    onToggleBlockUser: (targetUserId: String, targetDisplayName: String?, block: Boolean) -> Unit = { _, _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onOpenAvatarMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var showNoteDialog by remember { mutableStateOf(false) }
    var selectedConversationForMenu by remember { mutableStateOf<Conversation?>(null) }

    val usersList = (usersState as? UiState.Success)?.data.orEmpty()
    val usersById = remember(usersList) { usersList.associateBy { it.userId } }
    val storiesList = (storiesState as? UiState.Success)?.data.orEmpty()
    val authorsWithUnreadStory = remember(storiesList, currentUserId) {
        storiesList
            .filter { currentUserId !in it.viewedByUids }
            .map { it.authorId }
            .toSet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Messenger Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenAvatarMenu)
                    .testTag("chats_profile_avatar"),
                contentAlignment = Alignment.Center
            ) {
                MessengerAvatar(
                    name = selfProfile.displayName,
                    photoUrl = selfProfile.photoUrl,
                    avatarBase64 = selfProfile.avatarBase64,
                    size = 38.dp,
                    isOnline = selfProfile.activeStatusVisible
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.tab_chats),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(42.dp)
            ) {
                IconButton(
                    onClick = { showNoteDialog = true },
                    modifier = Modifier.testTag("edit_note_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Share a note",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(42.dp)
            ) {
                IconButton(
                    onClick = onOpenNewMessage,
                    modifier = Modifier.testTag("compose_message_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.new_message_title),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Messenger Search Bar Pill
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(44.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_chats_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chats_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = conversationsState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val filteredConversations = remember(conversationsState.data, searchQuery, currentUserId) {
                    val q = searchQuery.trim().lowercase()
                    if (q.isEmpty()) {
                        conversationsState.data
                    } else {
                        conversationsState.data.filter { conv ->
                            conversationTitle(conv, currentUserId).lowercase().contains(q) ||
                                conv.lastMessageText.lowercase().contains(q)
                        }
                    }
                }

                val otherUsers = remember(usersList, currentUserId) {
                    usersList.filter { it.userId != currentUserId }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    // Active Notes & Contacts Horizontal Tray
                    item(key = "notes_tray") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // Self Note bubble
                            item(key = "self_note") {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showNoteDialog = true }
                                        .padding(vertical = 4.dp)
                                        .testTag("self_note_item")
                                ) {
                                    Box(contentAlignment = Alignment.TopCenter) {
                                        MessengerAvatar(
                                            name = selfProfile.displayName,
                                            photoUrl = selfProfile.photoUrl,
                                            avatarBase64 = selfProfile.avatarBase64,
                                            size = 60.dp,
                                            isOnline = false,
                                            modifier = Modifier.padding(top = 18.dp)
                                        )
                                        NoteSpeechBubble(
                                            text = selfProfile.noteText?.takeIf { it.isNotBlank() } ?: "Note...",
                                            isPlaceholder = selfProfile.noteText.isNullOrBlank()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.your_note),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            items(otherUsers, key = { it.userId }) { person ->
                                val isBlocked = selfProfile.isMutuallyBlockedWith(person)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(74.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onStartDirectChat(person) }
                                        .padding(vertical = 4.dp)
                                        .testTag("tray_user_${person.userId}")
                                ) {
                                    Box(contentAlignment = Alignment.TopCenter) {
                                        MessengerAvatar(
                                            name = person.displayName,
                                            photoUrl = person.photoUrl,
                                            avatarBase64 = person.avatarBase64,
                                            size = 60.dp,
                                            isOnline = isUserRecentlyActiveFor(selfProfile, person),
                                            hasStoryRing = !isBlocked && person.userId in authorsWithUnreadStory,
                                            modifier = Modifier.padding(top = 18.dp)
                                        )
                                        if (!isBlocked && !person.noteText.isNullOrBlank()) {
                                            NoteSpeechBubble(text = person.noteText)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    MessengerDisplayName(
                                        name = person.displayName.substringBefore(" "),
                                        isDeveloperVerified = person.developerVerified,
                                        style = MaterialTheme.typography.labelMedium,
                                        normalColor = MaterialTheme.colorScheme.onSurface,
                                        badgeSize = 13.dp
                                    )
                                }
                            }
                        }
                    }

                    if (filteredConversations.isEmpty()) {
                        item(key = "empty_chats") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 48.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Chat,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.empty_chats_title) else "No matching chats",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (searchQuery.isBlank()) stringResource(R.string.empty_chats_subtitle) else "Try a different name or message keyword.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (searchQuery.isBlank()) {
                                    Spacer(modifier = Modifier.height(20.dp))
                                    Button(
                                        onClick = onOpenPeopleTab,
                                        shape = RoundedCornerShape(24.dp),
                                        modifier = Modifier.testTag("empty_start_chat_button")
                                    ) {
                                        Text(stringResource(R.string.start_conversation))
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredConversations, key = { it.id }) { conv ->
                            val otherUid = conversationOtherUserId(conv, currentUserId)
                            val otherUser = otherUid?.let { usersById[it] }
                            ConversationRow(
                                conversation = conv,
                                currentUserId = currentUserId,
                                selfProfile = selfProfile,
                                otherUser = otherUser,
                                usersById = usersById,
                                hasUnreadStory = otherUid != null &&
                                    !selfProfile.isMutuallyBlockedWith(otherUser) &&
                                    otherUid in authorsWithUnreadStory,
                                onClick = { onOpenConversation(conv.id) },
                                onLongClick = { selectedConversationForMenu = conv }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            initialNote = selfProfile.noteText.orEmpty(),
            onDismiss = { showNoteDialog = false },
            onSave = { note ->
                onSaveNote(note)
                showNoteDialog = false
            }
        )
    }

    selectedConversationForMenu?.let { conv ->
        val isUnread = currentUserId !in conv.readByUids
        val isMuted = currentUserId in conv.mutedByUids
        val isPinned = currentUserId in conv.pinnedByUids
        val menuOtherUid = conversationOtherUserId(conv, currentUserId)
        val menuOtherUser = menuOtherUid?.let { usersById[it] }
        val isBlockedByMe = menuOtherUser != null && selfProfile.hasBlocked(menuOtherUser.userId)

        ModalBottomSheet(
            onDismissRequest = { selectedConversationForMenu = null }
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = conversationTitle(conv, currentUserId),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                ListItem(
                    headlineContent = {
                        Text(if (isUnread) "Mark as read" else "Mark as unread")
                    },
                    leadingContent = {
                        Icon(
                            imageVector = if (isUnread) Icons.Rounded.MarkChatRead else Icons.Rounded.MarkChatUnread,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.clickable {
                        onToggleRead(conv)
                        selectedConversationForMenu = null
                    }
                )
                ListItem(
                    headlineContent = {
                        Text(if (isPinned) "Unpin chat" else "Pin to top")
                    },
                    leadingContent = {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier.clickable {
                        onTogglePin(conv)
                        selectedConversationForMenu = null
                    }
                )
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
                        onToggleMute(conv)
                        selectedConversationForMenu = null
                    }
                )
                if (conv.conversationType == "DM" && menuOtherUser != null) {
                    ListItem(
                        headlineContent = { Text("Copy profile URL") },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null
                            )
                        },
                        modifier = Modifier.clickable {
                            val url = menuOtherUser.resolvedProfileUrl()
                            clipboard.setText(AnnotatedString(url))
                            onShowMessage("Profile URL copied")
                            selectedConversationForMenu = null
                        }
                    )
                    ListItem(
                        headlineContent = {
                            Text(
                                text = if (isBlockedByMe) "Unblock ${menuOtherUser.displayName}" else "Block ${menuOtherUser.displayName}",
                                color = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        },
                        leadingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        },
                        modifier = Modifier.clickable {
                            onToggleBlockUser(menuOtherUser.userId, menuOtherUser.displayName, !isBlockedByMe)
                            selectedConversationForMenu = null
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: Conversation,
    currentUserId: String,
    selfProfile: UserPublic,
    otherUser: UserPublic?,
    usersById: Map<String, UserPublic>,
    hasUnreadStory: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val fallbackTitle = conversationTitle(conversation, currentUserId)
    val displayName = if (conversation.conversationType == "GROUP") {
        fallbackTitle
    } else {
        otherUser?.displayName ?: fallbackTitle
    }
    val isUnread = currentUserId !in conversation.readByUids && conversation.lastMessageSenderId != currentUserId && conversation.lastMessageText.isNotEmpty()
    val isMuted = currentUserId in conversation.mutedByUids
    val isPinned = currentUserId in conversation.pinnedByUids
    val timeText = formatMessengerTimestamp(conversation.lastMessageAt ?: conversation.updatedAt)
    val preview = when {
        conversation.lastMessageText.isBlank() -> "Say hi to $displayName"
        conversation.lastMessageSenderId == currentUserId -> "You: ${conversation.lastMessageText}"
        conversation.conversationType == "GROUP" -> "${conversation.lastMessageSenderName.substringBefore(" ")}: ${conversation.lastMessageText}"
        else -> conversation.lastMessageText
    }
    val seenByOther = conversation.lastMessageSenderId == currentUserId &&
        conversation.participantUids.any { it != currentUserId && it in conversation.readByUids }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("chat_row_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (conversation.conversationType == "GROUP") {
            GroupConversationAvatar(
                conversation = conversation,
                currentUserId = currentUserId,
                usersById = usersById,
                size = 56.dp
            )
        } else {
            val otherUid = conversationOtherUserId(conversation, currentUserId)
            MessengerAvatar(
                name = displayName,
                photoUrl = otherUser?.photoUrl ?: otherUid?.let { conversation.participantPhotos[it] },
                avatarBase64 = otherUser?.avatarBase64,
                size = 56.dp,
                isOnline = isUserRecentlyActiveFor(selfProfile, otherUser),
                hasStoryRing = hasUnreadStory
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MessengerDisplayName(
                    name = displayName,
                    isDeveloperVerified = otherUser?.developerVerified == true,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                    normalColor = MaterialTheme.colorScheme.onBackground,
                    badgeSize = 16.dp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
                if (isMuted) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.NotificationsOff,
                        contentDescription = "Muted",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isUnread) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (timeText.isNotEmpty()) {
                    Text(
                        text = " · $timeText",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnread) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        when {
            isUnread -> {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MessengerBlue)
                )
            }
            seenByOther -> {
                val otherUid = conversationOtherUserId(conversation, currentUserId)
                MessengerAvatar(
                    name = displayName,
                    photoUrl = otherUser?.photoUrl ?: otherUid?.let { conversation.participantPhotos[it] },
                    avatarBase64 = otherUser?.avatarBase64,
                    size = 18.dp
                )
            }
            conversation.lastMessageSenderId == currentUserId && conversation.lastMessageText.isNotEmpty() -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Sent",
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun NoteEditorDialog(
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share a note") },
        text = {
            Column {
                Text(
                    text = "Visible to your Messenger contacts above your avatar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 60) noteText = it },
                    placeholder = { Text(stringResource(R.string.add_note_placeholder)) },
                    singleLine = true,
                    supportingText = { Text("${noteText.length}/60") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_dialog_input")
                )
            }
        },
        dismissButton = {
            if (initialNote.isNotBlank()) {
                TextButton(onClick = { onSave("") }) {
                    Text("Clear note")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(noteText) },
                modifier = Modifier.testTag("note_dialog_save")
            ) {
                Text("Share")
            }
        }
    )
}
