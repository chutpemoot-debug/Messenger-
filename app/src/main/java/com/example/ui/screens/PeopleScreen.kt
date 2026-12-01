package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.hasBlocked
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.matchesSearchOrUrl
import com.example.data.model.resolvedHandle
import com.example.data.model.resolvedProfileUrl
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.components.isUserRecentlyActiveFor

@Composable
fun PeopleScreen(
    currentUserId: String,
    selfProfile: UserPublic = UserPublic(userId = currentUserId),
    usersState: UiState<List<UserPublic>>,
    isDeveloperAccount: Boolean = false,
    onPersonClick: (UserPublic) -> Unit,
    onCreateGroupClick: () -> Unit,
    onFindByUrl: (String, (UserPublic?) -> Unit) -> Unit,
    onToggleBlockUser: (targetUserId: String, targetDisplayName: String?, block: Boolean) -> Unit = { _, _, _ -> },
    onModerateUser: (targetUserId: String, accountBanned: Boolean, messagesBlocked: Boolean, callsBlocked: Boolean, banReason: String?) -> Unit = { _, _, _, _, _ -> },
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var searchQuery by remember { mutableStateOf("") }
    var showFindByUrlDialog by remember { mutableStateOf(false) }
    var selectedProfilePreview by remember { mutableStateOf<UserPublic?>(null) }

    val shareInvite = {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join me on Messenger! Sign in with your Google account to start chatting."
            )
        }
        context.startActivity(Intent.createChooser(sendIntent, "Invite to Messenger"))
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tab_people),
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
                    onClick = { showFindByUrlDialog = true },
                    modifier = Modifier.testTag("people_find_by_url_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = "Find person by profile URL",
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
                    onClick = onCreateGroupClick,
                    modifier = Modifier.testTag("people_new_group_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GroupAdd,
                        contentDescription = stringResource(R.string.create_group),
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
                    onClick = shareInvite,
                    modifier = Modifier.testTag("people_invite_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PersonAdd,
                        contentDescription = "Invite friends",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Search box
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
                            text = stringResource(R.string.search_people_hint),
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
                            .testTag("people_search_input")
                    )
                }
            }
        }

        when (usersState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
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
                        text = usersState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val others = remember(usersState.data, currentUserId, searchQuery) {
                    usersState.data
                        .filter { it.userId != currentUserId }
                        .filter { it.matchesSearchOrUrl(searchQuery) }
                }
                val activeUsers = remember(others, selfProfile) {
                    others.filter { isUserRecentlyActiveFor(selfProfile, it) }
                }

                if (others.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No other Messenger users yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Invite friends or sign in on another device to start real-time messaging.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = shareInvite,
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Text("Invite friends")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        if (activeUsers.isNotEmpty()) {
                            item(key = "header_active") {
                                Text(
                                    text = "Active now (${activeUsers.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            items(activeUsers, key = { "active_${it.userId}" }) { user ->
                                val isMutuallyBlocked = selfProfile.isMutuallyBlockedWith(user)
                                PersonDirectoryRow(
                                    user = user,
                                    selfProfile = selfProfile,
                                    isMutuallyBlocked = isMutuallyBlocked,
                                    isDeveloperAccount = isDeveloperAccount,
                                    onClick = {
                                        if (isMutuallyBlocked) {
                                            selectedProfilePreview = user
                                        } else {
                                            onPersonClick(user)
                                        }
                                    },
                                    onViewProfile = { selectedProfilePreview = user }
                                )
                            }
                        }

                        item(key = "header_all") {
                            Text(
                                text = "All contacts (${others.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                        items(others, key = { "all_${it.userId}" }) { user ->
                            val isMutuallyBlocked = selfProfile.isMutuallyBlockedWith(user)
                            PersonDirectoryRow(
                                user = user,
                                selfProfile = selfProfile,
                                isMutuallyBlocked = isMutuallyBlocked,
                                isDeveloperAccount = isDeveloperAccount,
                                onClick = {
                                    if (isMutuallyBlocked) {
                                        selectedProfilePreview = user
                                    } else {
                                        onPersonClick(user)
                                    }
                                },
                                onViewProfile = { selectedProfilePreview = user }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFindByUrlDialog) {
        var urlInput by remember { mutableStateOf("") }
        var isSearching by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!isSearching) showFindByUrlDialog = false },
            title = { Text("Find person by URL") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste a Messenger profile link (e.g. https://m.me/username) or handle to view their profile and message them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://m.me/...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("find_by_url_input")
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showFindByUrlDialog = false },
                    enabled = !isSearching
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSearching = true
                        onFindByUrl(urlInput) { found ->
                            isSearching = false
                            if (found != null) {
                                showFindByUrlDialog = false
                                selectedProfilePreview = found
                            }
                        }
                    },
                    enabled = urlInput.isNotBlank() && !isSearching,
                    modifier = Modifier.testTag("find_by_url_submit")
                ) {
                    Text(if (isSearching) "Searching..." else "Find")
                }
            }
        )
    }

    selectedProfilePreview?.let { selectedPerson ->
        val person = (usersState as? UiState.Success)?.data
            ?.firstOrNull { it.userId == selectedPerson.userId }
            ?: selectedPerson
        val profileUrl = person.resolvedProfileUrl()
        val isBlockedByMe = selfProfile.hasBlocked(person.userId)
        val isMutuallyBlocked = selfProfile.isMutuallyBlockedWith(person)
        var showBanConfirm by remember(person.userId) { mutableStateOf(false) }
        var showUserBlockConfirm by remember(person.userId) { mutableStateOf(false) }
        var banReason by remember(person.userId) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { selectedProfilePreview = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MessengerAvatar(
                        name = person.displayName,
                        photoUrl = person.photoUrl,
                        avatarBase64 = person.avatarBase64,
                        size = 48.dp,
                        isOnline = isUserRecentlyActiveFor(selfProfile, person)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MessengerDisplayName(
                            name = person.displayName,
                            isDeveloperVerified = person.developerVerified,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (person.showEmailPublicly && !person.publicEmail.isNullOrBlank()) {
                            Text(
                                text = person.publicEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isMutuallyBlocked) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isBlockedByMe) {
                                    "You blocked this user. Messages, calls & active status are blocked on both sides. You can still copy their profile URL."
                                } else {
                                    "This contact has blocked you. Messages, calls & active status are disabled on both sides, but you can still copy their profile URL."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Profile URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = profileUrl,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    if (!isMutuallyBlocked && !person.noteText.isNullOrBlank()) {
                        Text(
                            text = "Note: ${person.noteText}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(profileUrl))
                                onShowMessage("Profile URL copied")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_copy_url_button")
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, profileUrl)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Share profile URL"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }

                    if (person.userId != currentUserId) {
                        OutlinedButton(
                            onClick = {
                                if (isBlockedByMe) {
                                    onToggleBlockUser(person.userId, person.displayName, false)
                                } else {
                                    showUserBlockConfirm = true
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = if (isBlockedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("block_toggle_profile_button")
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isBlockedByMe) "Unblock ${person.displayName}" else "Block ${person.displayName}")
                        }
                    }

                    if (isDeveloperAccount && person.userId != currentUserId) {
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Gavel,
                                contentDescription = null,
                                tint = com.example.ui.theme.DeveloperGoldBadge,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Developer Controls",
                                style = MaterialTheme.typography.labelLarge,
                                color = com.example.ui.theme.DeveloperGoldBadge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Block messages", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = person.messagesBlocked || person.accountBanned,
                                enabled = !person.accountBanned,
                                onCheckedChange = { blocked ->
                                    onModerateUser(
                                        person.userId,
                                        false,
                                        blocked,
                                        person.callsBlocked,
                                        person.banReason
                                    )
                                }
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Block calls", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = person.callsBlocked || person.accountBanned,
                                enabled = !person.accountBanned,
                                onCheckedChange = { blocked ->
                                    onModerateUser(
                                        person.userId,
                                        false,
                                        person.messagesBlocked,
                                        blocked,
                                        person.banReason
                                    )
                                }
                            )
                        }
                        if (person.accountBanned) {
                            OutlinedButton(
                                onClick = {
                                    onModerateUser(person.userId, false, false, false, null)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Unban Account")
                            }
                        } else {
                            Button(
                                onClick = { showBanConfirm = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Permanent Ban ID")
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProfilePreview = null }) {
                    Text("Close")
                }
            },
            confirmButton = {
                Button(
                    enabled = !isMutuallyBlocked,
                    onClick = {
                        selectedProfilePreview = null
                        onPersonClick(person)
                    }
                ) {
                    Text(if (isMutuallyBlocked) "Blocked" else "Message")
                }
            }
        )

        if (showUserBlockConfirm) {
            AlertDialog(
                onDismissRequest = { showUserBlockConfirm = false },
                title = { Text("Block ${person.displayName}?") },
                text = {
                    Text(
                        text = "Neither of you will be able to message, call, or see each other's online status. Both can still copy profile URLs.",
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                dismissButton = {
                    TextButton(onClick = { showUserBlockConfirm = false }) { Text("Cancel") }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showUserBlockConfirm = false
                            onToggleBlockUser(person.userId, person.displayName, true)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Block")
                    }
                }
            )
        }

        if (showBanConfirm) {
            AlertDialog(
                onDismissRequest = { showBanConfirm = false },
                title = { Text("Permanently ban ${person.displayName}?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "This permanently bans their ID and blocks all messages and calls.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        OutlinedTextField(
                            value = banReason,
                            onValueChange = { if (it.length <= 200) banReason = it },
                            label = { Text("Reason (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showBanConfirm = false }) { Text("Cancel") }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            onModerateUser(
                                person.userId,
                                true,
                                true,
                                true,
                                banReason.trim().ifEmpty { null }
                            )
                            showBanConfirm = false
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
    }
}

@Composable
private fun PersonDirectoryRow(
    user: UserPublic,
    selfProfile: UserPublic,
    isMutuallyBlocked: Boolean,
    isDeveloperAccount: Boolean,
    onClick: () -> Unit,
    onViewProfile: () -> Unit
) {
    val active = isUserRecentlyActiveFor(selfProfile, user)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
            .testTag("person_row_${user.userId}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MessengerAvatar(
            name = user.displayName,
            photoUrl = user.photoUrl,
            avatarBase64 = user.avatarBase64,
            size = 48.dp,
            isOnline = active
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            MessengerDisplayName(
                name = user.displayName,
                isDeveloperVerified = user.developerVerified,
                style = MaterialTheme.typography.titleMedium,
                normalColor = MaterialTheme.colorScheme.onBackground
            )
            if (isDeveloperAccount && (user.accountBanned || user.messagesBlocked || user.callsBlocked)) {
                val flags = buildList {
                    if (user.accountBanned) add("Banned")
                    if (user.messagesBlocked && !user.accountBanned) add("Msg blocked")
                    if (user.callsBlocked && !user.accountBanned) add("Calls blocked")
                }.joinToString(" · ")
                Text(
                    text = flags,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
            if (user.showEmailPublicly && !user.publicEmail.isNullOrBlank()) {
                Text(
                    text = user.publicEmail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "m.me/${user.resolvedHandle()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isMutuallyBlocked) {
                Text(
                    text = if (selfProfile.hasBlocked(user.userId)) "Blocked by you · Tap to view or unblock" else "Blocked",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Medium
                )
            } else if (!user.noteText.isNullOrBlank()) {
                Text(
                    text = user.noteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (active) {
                Text(
                    text = stringResource(R.string.active_now),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(
            onClick = onViewProfile,
            modifier = Modifier.testTag("person_link_button_${user.userId}")
        ) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = "View profile URL for ${user.displayName}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
