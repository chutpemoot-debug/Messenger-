package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Circle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.ImageCompression
import com.example.data.model.AppVersionPolicy
import com.example.data.model.ThemeMode
import com.example.data.model.UserPublic
import com.example.data.model.resolvedProfileUrl
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.theme.DeveloperGoldBadge
import com.example.ui.theme.MessengerBlue
import com.example.ui.theme.MessengerOnlineGreen
import kotlinx.coroutines.launch

@Composable
fun MenuScreen(
    selfProfile: UserPublic,
    email: String?,
    isDeveloperAccount: Boolean,
    remainingNameChangeDays: Int,
    allUsers: List<UserPublic>,
    versionPolicy: AppVersionPolicy = AppVersionPolicy(),
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onActiveStatusChange: (Boolean) -> Unit,
    onDiscoverableChange: (Boolean) -> Unit,
    onPublicEmailVisibilityChange: (Boolean) -> Unit,
    onUpdateCustomProfile: (displayName: String, avatarBase64: String?, clearCustomAvatar: Boolean) -> Unit,
    onToggleBlockUser: (targetUserId: String, targetDisplayName: String?, block: Boolean) -> Unit = { _, _, _ -> },
    onModerateUser: (targetUserId: String, accountBanned: Boolean, messagesBlocked: Boolean, callsBlocked: Boolean, banReason: String?) -> Unit,
    onUpdateVersionPolicy: (
        minSupportedVersionCode: Int,
        blockedVersionCodes: List<Int>,
        latestVersionCode: Int?,
        latestVersionName: String?,
        releaseNotes: String?,
        blockReason: String?,
        updateUrl: String?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onSaveNote: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val profileUrl = remember(selfProfile) { selfProfile.resolvedProfileUrl() }

    val copyProfileUrl = {
        clipboard.setText(AnnotatedString(profileUrl))
        onShowMessage("Profile URL copied: $profileUrl")
    }
    val shareProfileUrl = {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Find and message me on Messenger: $profileUrl"
            )
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Messenger Profile URL"))
    }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showBlockedUsersDialog by remember { mutableStateOf(false) }
    var showModerationDialog by remember { mutableStateOf(false) }
    var showVersionControlDialog by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageCompression.compressUriToBase64(context, uri)
                if (compressed != null) {
                    onUpdateCustomProfile(selfProfile.displayName, compressed, false)
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = stringResource(R.string.tab_menu),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        // Profile Hero Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    MessengerAvatar(
                        name = selfProfile.displayName,
                        photoUrl = selfProfile.photoUrl,
                        avatarBase64 = selfProfile.avatarBase64,
                        size = 88.dp,
                        isOnline = false,
                        modifier = Modifier.clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                    Surface(
                        shape = CircleShape,
                        color = MessengerBlue,
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("change_avatar_badge_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Change avatar",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                MessengerDisplayName(
                    name = selfProfile.displayName,
                    isDeveloperVerified = selfProfile.developerVerified || isDeveloperAccount,
                    style = MaterialTheme.typography.titleLarge,
                    badgeSize = 20.dp
                )

                if (isDeveloperAccount || selfProfile.developerVerified) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DeveloperGoldBadge.copy(alpha = 0.16f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = DeveloperGoldBadge,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Verified Developer ID",
                                style = MaterialTheme.typography.labelMedium,
                                color = DeveloperGoldBadge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (!email.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (!selfProfile.showEmailPublicly) {
                            "$email (Hidden from others)"
                        } else {
                            "$email (Visible to others)"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showEditProfileDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit name")
                    }

                    OutlinedButton(
                        onClick = {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.testTag("change_avatar_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Avatar")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = copyProfileUrl)
                        .testTag("self_profile_url_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Profile URL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = profileUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = copyProfileUrl,
                            modifier = Modifier.testTag("copy_self_profile_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy profile URL",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = shareProfileUrl,
                            modifier = Modifier.testTag("share_self_profile_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share profile URL",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (!selfProfile.noteText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "Note: ${selfProfile.noteText}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isDeveloperAccount) "Developer ID & Privacy" else "Profile & Privacy",
            style = MaterialTheme.typography.titleSmall,
            color = if (isDeveloperAccount) DeveloperGoldBadge else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        ListItem(
            headlineContent = { Text("Show Email Publicly") },
            supportingContent = {
                Text(
                    when {
                        email.isNullOrBlank() -> "No email address linked to this account"
                        selfProfile.showEmailPublicly -> "Everyone can see ${selfProfile.publicEmail ?: email} on your profile"
                        else -> "Your email is private and hidden from other users"
                    }
                )
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.AlternateEmail,
                    contentDescription = null,
                    tint = if (isDeveloperAccount) DeveloperGoldBadge else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingContent = {
                Switch(
                    checked = selfProfile.showEmailPublicly,
                    onCheckedChange = onPublicEmailVisibilityChange,
                    enabled = !email.isNullOrBlank(),
                    modifier = Modifier.testTag("public_email_switch")
                )
            }
        )

        if (!isDeveloperAccount && (selfProfile.messagesBlocked || selfProfile.callsBlocked)) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = buildString {
                            append("Account restrictions active: ")
                            val parts = buildList {
                                if (selfProfile.messagesBlocked) add("Messages blocked")
                                if (selfProfile.callsBlocked) add("Calls blocked")
                            }
                            append(parts.joinToString(" · "))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        ListItem(
            headlineContent = { Text("Custom Name & Avatar") },
            supportingContent = {
                Text(
                    when {
                        isDeveloperAccount -> "Verified Developer ID: change name & avatar anytime"
                        remainingNameChangeDays > 0 -> "Avatar can be changed anytime · Name change locked for $remainingNameChangeDays more day(s)"
                        else -> "Customize your avatar anytime · Name can be changed once every 30 days"
                    }
                )
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = null,
                    tint = if (isDeveloperAccount) DeveloperGoldBadge else MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            modifier = Modifier
                .clickable { showEditProfileDialog = true }
                .testTag("edit_profile_row")
        )

        ListItem(
            headlineContent = { Text("Blocked Users") },
            supportingContent = {
                Text(
                    if (selfProfile.blockedUserIds.isEmpty()) {
                        "No blocked contacts · Blocking disables messages, calls & active status both ways"
                    } else {
                        "${selfProfile.blockedUserIds.size} blocked contact(s) · Tap to manage or unblock"
                    }
                )
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = if (selfProfile.blockedUserIds.isNotEmpty()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            },
            modifier = Modifier
                .clickable { showBlockedUsersDialog = true }
                .testTag("blocked_users_row")
        )

        if (isDeveloperAccount) {
            val moderatedCount = remember(allUsers, selfProfile.userId) {
                allUsers.count {
                    it.userId != selfProfile.userId &&
                        (it.accountBanned || it.messagesBlocked || it.callsBlocked)
                }
            }
            ListItem(
                headlineContent = { Text("Developer Moderation & Bans") },
                supportingContent = {
                    Text(
                        if (moderatedCount > 0) {
                            "$moderatedCount user(s) currently restricted or banned · Manage bans, msg & call blocks"
                        } else {
                            "Permanently ban any ID, block messages, or block calls"
                        }
                    )
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.Gavel,
                        contentDescription = null,
                        tint = DeveloperGoldBadge
                    )
                },
                modifier = Modifier
                    .clickable { showModerationDialog = true }
                    .testTag("developer_moderation_row")
            )

            val bannedCodesSummary = if (versionPolicy.blockedVersionCodes.isEmpty()) {
                "none"
            } else {
                versionPolicy.blockedVersionCodes.joinToString(", ")
            }
            ListItem(
                headlineContent = { Text("App Version Control & Updates") },
                supportingContent = {
                    val latestLabel = versionPolicy.latestVersionCode?.let { code ->
                        val verName = versionPolicy.latestVersionName?.let { "v$it " } ?: ""
                        "Latest: ${verName}(Code $code)"
                    } ?: "Latest: not set"
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) · $latestLabel · Min: ${versionPolicy.minSupportedVersionCode} · Banned: $bannedCodesSummary"
                    )
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Rounded.PhonelinkLock,
                        contentDescription = null,
                        tint = DeveloperGoldBadge
                    )
                },
                modifier = Modifier
                    .clickable { showVersionControlDialog = true }
                    .testTag("developer_version_control_row")
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Preferences",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        ListItem(
            headlineContent = { Text("Active Status") },
            supportingContent = {
                Text(if (selfProfile.activeStatusVisible) "On — friends see when you're active" else "Off")
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.Circle,
                    contentDescription = null,
                    tint = if (selfProfile.activeStatusVisible) MessengerOnlineGreen else MaterialTheme.colorScheme.outline
                )
            },
            trailingContent = {
                Switch(
                    checked = selfProfile.activeStatusVisible,
                    onCheckedChange = onActiveStatusChange,
                    modifier = Modifier.testTag("active_status_switch")
                )
            }
        )

        ListItem(
            headlineContent = { Text("People Discovery") },
            supportingContent = {
                Text(if (selfProfile.discoverable) "Visible in Messenger People directory" else "Hidden from directory")
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Rounded.Visibility,
                    contentDescription = null
                )
            },
            trailingContent = {
                Switch(
                    checked = selfProfile.discoverable,
                    onCheckedChange = onDiscoverableChange,
                    modifier = Modifier.testTag("discoverable_switch")
                )
            }
        )

        ListItem(
            headlineContent = { Text("Dark Mode") },
            supportingContent = {
                Text(
                    when (themeMode) {
                        ThemeMode.SYSTEM -> "System default"
                        ThemeMode.LIGHT -> "Off (Light)"
                        ThemeMode.DARK -> "On (Dark)"
                    }
                )
            },
            leadingContent = {
                Icon(imageVector = Icons.Rounded.Brightness6, contentDescription = null)
            },
            modifier = Modifier
                .clickable { showThemeDialog = true }
                .testTag("dark_mode_setting")
        )

        ListItem(
            headlineContent = { Text("Your Note") },
            supportingContent = {
                Text(selfProfile.noteText?.takeIf { it.isNotBlank() } ?: "Share what's on your mind")
            },
            leadingContent = {
                Icon(imageVector = Icons.Rounded.EditNote, contentDescription = null)
            },
            modifier = Modifier
                .clickable { showNoteDialog = true }
                .testTag("menu_note_setting")
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onSignOut,
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(50.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out), style = MaterialTheme.typography.titleMedium)
        }
    }

    if (showEditProfileDialog) {
        var customName by remember(selfProfile.displayName) { mutableStateOf(selfProfile.displayName) }
        val nameCooldownActive = !isDeveloperAccount && remainingNameChangeDays > 0
        val nameChanged = customName.trim() != selfProfile.displayName.trim()
        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text("Customize profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { if (!nameCooldownActive && it.length <= 60) customName = it },
                        enabled = !nameCooldownActive,
                        label = { Text("Display name") },
                        singleLine = true,
                        supportingText = {
                            Text(
                                when {
                                    isDeveloperAccount -> "${customName.length}/60 · Developer ID: unlimited changes"
                                    nameCooldownActive -> "Locked for $remainingNameChangeDays more day(s) (once per 30 days)"
                                    else -> "${customName.length}/60 · Can be changed once every 30 days"
                                }
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_name_input")
                    )
                    if (!selfProfile.avatarBase64.isNullOrBlank()) {
                        TextButton(
                            onClick = {
                                onUpdateCustomProfile(
                                    selfProfile.displayName,
                                    null,
                                    true
                                )
                                showEditProfileDialog = false
                            }
                        ) {
                            Text("Reset custom avatar to default")
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = customName.trim()
                        if (trimmed.isNotEmpty() && !nameCooldownActive) {
                            onUpdateCustomProfile(trimmed, null, false)
                            showEditProfileDialog = false
                        }
                    },
                    enabled = !nameCooldownActive && customName.isNotBlank() && nameChanged,
                    modifier = Modifier.testTag("save_custom_name_button")
                ) {
                    Text("Save")
                }
            }
        )
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp)
                        ) {
                            RadioButton(
                                selected = mode == themeMode,
                                onClick = {
                                    onThemeModeChange(mode)
                                    showThemeDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (mode) {
                                    ThemeMode.SYSTEM -> "Use system setting"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                },
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Close") }
            }
        )
    }

    if (showNoteDialog) {
        var note by remember(selfProfile.noteText) { mutableStateOf(selfProfile.noteText.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Update Note") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 60) note = it },
                    placeholder = { Text(stringResource(R.string.add_note_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveNote(note)
                    showNoteDialog = false
                }) {
                    Text("Save")
                }
            }
        )
    }

    if (showBlockedUsersDialog) {
        BlockedUsersDialog(
            blockedUserIds = selfProfile.blockedUserIds,
            allUsers = allUsers,
            onCopyUrl = { url ->
                clipboard.setText(AnnotatedString(url))
                onShowMessage("Profile URL copied")
            },
            onUnblock = { targetId, displayName ->
                onToggleBlockUser(targetId, displayName, false)
            },
            onDismiss = { showBlockedUsersDialog = false }
        )
    }

    if (showModerationDialog && isDeveloperAccount) {
        DeveloperModerationDialog(
            selfUserId = selfProfile.userId,
            users = allUsers,
            onModerateUser = onModerateUser,
            onDismiss = { showModerationDialog = false }
        )
    }

    if (showVersionControlDialog && isDeveloperAccount) {
        DeveloperVersionControlDialog(
            policy = versionPolicy,
            onSavePolicy = { minCode, blockedCodes, latestCode, latestName, notes, reason, updateUrl ->
                onUpdateVersionPolicy(
                    minCode,
                    blockedCodes,
                    latestCode,
                    latestName,
                    notes,
                    reason,
                    updateUrl
                )
                showVersionControlDialog = false
            },
            onDismiss = { showVersionControlDialog = false }
        )
    }
}

@Composable
private fun BlockedUsersDialog(
    blockedUserIds: List<String>,
    allUsers: List<UserPublic>,
    onCopyUrl: (String) -> Unit,
    onUnblock: (targetUserId: String, displayName: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val usersById = remember(allUsers) { allUsers.associateBy { it.userId } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Blocked Users (${blockedUserIds.size})") },
        text = {
            if (blockedUserIds.isEmpty()) {
                Text(
                    text = "You haven't blocked anyone. When you block someone, neither of you can send messages, place calls, or see online status — though both can still copy profile URLs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    blockedUserIds.forEach { blockedUid ->
                        val target = usersById[blockedUid] ?: UserPublic(
                            userId = blockedUid,
                            displayName = "Messenger User"
                        )
                        val profileUrl = target.resolvedProfileUrl()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                MessengerAvatar(
                                    name = target.displayName,
                                    photoUrl = target.photoUrl,
                                    avatarBase64 = target.avatarBase64,
                                    size = 38.dp,
                                    isOnline = false
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    MessengerDisplayName(
                                        name = target.displayName,
                                        isDeveloperVerified = target.developerVerified,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = profileUrl,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onCopyUrl(profileUrl) },
                                    modifier = Modifier.testTag("blocked_user_copy_url_$blockedUid")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy profile URL",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onUnblock(blockedUid, target.displayName) },
                                    modifier = Modifier.testTag("blocked_user_unblock_$blockedUid")
                                ) {
                                    Text("Unblock")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun DeveloperModerationDialog(
    selfUserId: String,
    users: List<UserPublic>,
    onModerateUser: (targetUserId: String, accountBanned: Boolean, messagesBlocked: Boolean, callsBlocked: Boolean, banReason: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var banConfirmTarget by remember { mutableStateOf<UserPublic?>(null) }
    var banReason by remember { mutableStateOf("") }

    val otherUsers = remember(users, selfUserId, search) {
        val q = search.trim().lowercase()
        users.filter { it.userId != selfUserId }
            .filter { user ->
                q.isEmpty() ||
                    user.displayName.lowercase().contains(q) ||
                    user.resolvedProfileUrl().lowercase().contains(q) ||
                    (user.publicEmail?.lowercase()?.contains(q) == true)
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Gavel,
                    contentDescription = null,
                    tint = DeveloperGoldBadge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Developer Moderation")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search user name or URL...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("moderation_search_input")
                )

                if (otherUsers.isEmpty()) {
                    Text(
                        text = "No matching users found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        otherUsers.forEach { target ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        MessengerAvatar(
                                            name = target.displayName,
                                            photoUrl = target.photoUrl,
                                            avatarBase64 = target.avatarBase64,
                                            size = 38.dp
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            MessengerDisplayName(
                                                name = target.displayName,
                                                isDeveloperVerified = target.developerVerified,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = target.resolvedProfileUrl(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (target.accountBanned || target.messagesBlocked || target.callsBlocked) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            if (target.accountBanned) {
                                                ModerationStatusChip("PERMANENTLY BANNED", isCritical = true)
                                            }
                                            if (target.messagesBlocked && !target.accountBanned) {
                                                ModerationStatusChip("MSG BLOCKED", isCritical = false)
                                            }
                                            if (target.callsBlocked && !target.accountBanned) {
                                                ModerationStatusChip("CALLS BLOCKED", isCritical = false)
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Block messages",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Switch(
                                            checked = target.messagesBlocked || target.accountBanned,
                                            enabled = !target.accountBanned,
                                            onCheckedChange = { blocked ->
                                                onModerateUser(
                                                    target.userId,
                                                    false,
                                                    blocked,
                                                    target.callsBlocked,
                                                    target.banReason
                                                )
                                            },
                                            modifier = Modifier.testTag("mod_msg_switch_${target.userId}")
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Block calls",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Switch(
                                            checked = target.callsBlocked || target.accountBanned,
                                            enabled = !target.accountBanned,
                                            onCheckedChange = { blocked ->
                                                onModerateUser(
                                                    target.userId,
                                                    false,
                                                    target.messagesBlocked,
                                                    blocked,
                                                    target.banReason
                                                )
                                            },
                                            modifier = Modifier.testTag("mod_call_switch_${target.userId}")
                                        )
                                    }

                                    HorizontalDivider()

                                    if (target.accountBanned) {
                                        OutlinedButton(
                                            onClick = {
                                                onModerateUser(target.userId, false, false, false, null)
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("mod_unban_${target.userId}")
                                        ) {
                                            Text("Unban Account")
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                banReason = ""
                                                banConfirmTarget = target
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("mod_ban_${target.userId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Block,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Permanent Ban ID")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )

    banConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { banConfirmTarget = null },
            title = { Text("Permanently ban ${target.displayName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "This permanently bans their ID, blocks all messages and calls, and locks them out of Messenger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                TextButton(onClick = { banConfirmTarget = null }) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onModerateUser(
                            target.userId,
                            true,
                            true,
                            true,
                            banReason.trim().ifEmpty { null }
                        )
                        banConfirmTarget = null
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

@Composable
private fun ModerationStatusChip(label: String, isCritical: Boolean) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isCritical) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (isCritical) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun DeveloperVersionControlDialog(
    policy: AppVersionPolicy,
    onSavePolicy: (
        minSupportedVersionCode: Int,
        blockedVersionCodes: List<Int>,
        latestVersionCode: Int?,
        latestVersionName: String?,
        releaseNotes: String?,
        blockReason: String?,
        updateUrl: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val currentCode = BuildConfig.VERSION_CODE
    var latestCodeText by remember(policy) {
        mutableStateOf(policy.latestVersionCode?.toString().orEmpty())
    }
    var latestNameText by remember(policy) {
        mutableStateOf(policy.latestVersionName.orEmpty())
    }
    var releaseNotesText by remember(policy) {
        mutableStateOf(policy.releaseNotes.orEmpty())
    }
    var minCodeText by remember(policy) {
        mutableStateOf(policy.minSupportedVersionCode.coerceAtLeast(1).toString())
    }
    var blockedCodesText by remember(policy) {
        mutableStateOf(policy.blockedVersionCodes.joinToString(", "))
    }
    var blockReasonText by remember(policy) {
        mutableStateOf(policy.blockReason.orEmpty())
    }
    var updateUrlText by remember(policy) {
        mutableStateOf(policy.updateUrl.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedBlockedCodes = remember(blockedCodesText) {
        blockedCodesText.split(",", " ", "\n")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it >= 1 }
            .distinct()
            .sorted()
    }
    val isCurrentCodeInBanList = currentCode in parsedBlockedCodes
    val trimmedUrl = updateUrlText.trim()
    val isUrlValid = trimmedUrl.isEmpty() || trimmedUrl.startsWith("https://")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PhonelinkLock,
                    contentDescription = null,
                    tint = DeveloperGoldBadge
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("App Version & Updates")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Installed APK: v${BuildConfig.VERSION_NAME} (Code $currentCode). Publish an update prompt for all users in real time, or ban old version codes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "Push Update Notice to Users",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = latestCodeText,
                    onValueChange = { input ->
                        latestCodeText = input.filter { it.isDigit() }.take(7)
                        validationError = null
                    },
                    label = { Text("Latest available version code") },
                    placeholder = { Text("e.g. ${currentCode + 1}") },
                    supportingText = {
                        Text("Users below this code see an in-app 'Update Available' prompt immediately.")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("latest_version_code_input")
                )

                OutlinedTextField(
                    value = latestNameText,
                    onValueChange = { if (it.length <= 40) latestNameText = it },
                    label = { Text("Latest version name (optional)") },
                    placeholder = { Text("e.g. 2.0") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("latest_version_name_input")
                )

                OutlinedTextField(
                    value = releaseNotesText,
                    onValueChange = { if (it.length <= 400) releaseNotesText = it },
                    label = { Text("What's new / release notes (optional)") },
                    placeholder = { Text("New features & bug fixes in this update...") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("release_notes_input")
                )

                OutlinedTextField(
                    value = updateUrlText,
                    onValueChange = {
                        if (it.length <= 500) updateUrlText = it
                        validationError = null
                    },
                    label = { Text("Play Store or APK update URL (https://)") },
                    placeholder = { Text("https://play.google.com/store/apps/details?id=...") },
                    isError = !isUrlValid,
                    supportingText = if (!isUrlValid) {
                        { Text("URL must start with https://") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("version_update_url_input")
                )

                HorizontalDivider()

                Text(
                    text = "Force Update & Ban Old Versions",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )

                Button(
                    onClick = {
                        val updated = if (isCurrentCodeInBanList) {
                            parsedBlockedCodes.filter { it != currentCode }
                        } else {
                            (parsedBlockedCodes + currentCode).distinct().sorted()
                        }
                        blockedCodesText = updated.joinToString(", ")
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCurrentCodeInBanList) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        contentColor = if (isCurrentCodeInBanList) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onError
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("toggle_ban_current_version_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (isCurrentCodeInBanList) {
                            "Unban Version Code $currentCode"
                        } else {
                            "Ban Version Code $currentCode"
                        }
                    )
                }

                OutlinedTextField(
                    value = minCodeText,
                    onValueChange = { input ->
                        minCodeText = input.filter { it.isDigit() }.take(7)
                        validationError = null
                    },
                    label = { Text("Minimum supported version code") },
                    supportingText = {
                        Text("Users below this version code are locked out until they update.")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("min_version_code_input")
                )

                OutlinedTextField(
                    value = blockedCodesText,
                    onValueChange = {
                        blockedCodesText = it
                        validationError = null
                    },
                    label = { Text("Blocked version codes (comma-separated)") },
                    placeholder = { Text("e.g. 1, 2") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("blocked_version_codes_input")
                )

                OutlinedTextField(
                    value = blockReasonText,
                    onValueChange = { if (it.length <= 300) blockReasonText = it },
                    label = { Text("Block message (optional)") },
                    placeholder = { Text("This app version is no longer supported. Please update.") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("version_block_reason_input")
                )

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minCode = minCodeText.toIntOrNull()?.coerceIn(1, 1_000_000)
                    if (minCode == null) {
                        validationError = "Enter a valid minimum version code (1 or higher)."
                        return@Button
                    }
                    val trimmedLatestCode = latestCodeText.trim()
                    val latestCode = if (trimmedLatestCode.isEmpty()) {
                        null
                    } else {
                        trimmedLatestCode.toIntOrNull()?.coerceIn(1, 1_000_000) ?: run {
                            validationError = "Latest version code must be a valid number."
                            return@Button
                        }
                    }
                    if (!isUrlValid) {
                        validationError = "Update URL must start with https://"
                        return@Button
                    }
                    onSavePolicy(
                        minCode,
                        parsedBlockedCodes,
                        latestCode,
                        latestNameText.trim().ifEmpty { null },
                        releaseNotesText.trim().ifEmpty { null },
                        blockReasonText.trim().ifEmpty { null },
                        trimmedUrl.ifEmpty { null }
                    )
                },
                modifier = Modifier.testTag("save_version_policy_button")
            ) {
                Text("Save Policy")
            }
        }
    )
}
