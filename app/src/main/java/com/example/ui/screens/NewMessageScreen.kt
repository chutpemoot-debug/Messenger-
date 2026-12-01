package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.matchesSearchOrUrl
import com.example.data.model.resolvedHandle
import com.example.data.model.resolvedProfileUrl
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.components.isUserRecentlyActiveFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMessageScreen(
    currentUserId: String,
    selfProfile: UserPublic = UserPublic(userId = currentUserId),
    usersState: UiState<List<UserPublic>>,
    initialGroupMode: Boolean = false,
    onBack: () -> Unit,
    onSelectDirectPerson: (UserPublic) -> Unit,
    onCreateGroup: (selectedUsers: List<UserPublic>, groupTitle: String) -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    var groupMode by remember(initialGroupMode) { mutableStateOf(initialGroupMode) }
    var searchQuery by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val users = (usersState as? UiState.Success)?.data
        .orEmpty()
        .filter { it.userId != currentUserId }
    val filteredUsers = remember(users, searchQuery) {
        users.filter { it.matchesSearchOrUrl(searchQuery) }
    }
    val selectedUsers = remember(users, selectedIds) {
        users.filter { it.userId in selectedIds }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (groupMode) "New group" else stringResource(R.string.new_message_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("new_msg_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (groupMode && selectedUsers.isNotEmpty()) {
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Button(
                        onClick = { onCreateGroup(selectedUsers, groupTitle) },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(50.dp)
                            .testTag("create_group_confirm_button")
                    ) {
                        Text("Create group (${selectedUsers.size})")
                    }
                }
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search recipient field
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("To: Type a name or profile URL") },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("new_msg_search")
            )

            // Toggle Group Chat mode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { groupMode = !groupMode }
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.create_group),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = groupMode,
                    onCheckedChange = { groupMode = it },
                    modifier = Modifier.testTag("toggle_group_mode")
                )
            }

            if (groupMode) {
                OutlinedTextField(
                    value = groupTitle,
                    onValueChange = { if (it.length <= 60) groupTitle = it },
                    label = { Text(stringResource(R.string.group_name_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("group_title_input")
                )

                if (selectedUsers.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(selectedUsers, key = { it.userId }) { user ->
                            InputChip(
                                selected = true,
                                onClick = { selectedIds = selectedIds - user.userId },
                                label = { Text(user.displayName.substringBefore(" ")) }
                            )
                        }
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
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(usersState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
                is UiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(filteredUsers, key = { it.userId }) { user ->
                            val isSelected = user.userId in selectedIds
                            val isMutuallyBlocked = selfProfile.isMutuallyBlockedWith(user)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (groupMode) {
                                            selectedIds = if (isSelected) {
                                                selectedIds - user.userId
                                            } else {
                                                selectedIds + user.userId
                                            }
                                        } else if (isMutuallyBlocked) {
                                            clipboard.setText(AnnotatedString(user.resolvedProfileUrl()))
                                            onShowMessage("Messaging blocked · Profile URL copied")
                                        } else {
                                            onSelectDirectPerson(user)
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MessengerAvatar(
                                    name = user.displayName,
                                    photoUrl = user.photoUrl,
                                    avatarBase64 = user.avatarBase64,
                                    size = 46.dp,
                                    isOnline = isUserRecentlyActiveFor(selfProfile, user)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    MessengerDisplayName(
                                        name = user.displayName,
                                        isDeveloperVerified = user.developerVerified,
                                        style = MaterialTheme.typography.titleMedium,
                                        normalColor = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = if (!groupMode && isMutuallyBlocked) {
                                            "m.me/${user.resolvedHandle()} · Blocked · Tap to copy URL"
                                        } else {
                                            "m.me/${user.resolvedHandle()}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!groupMode && isMutuallyBlocked) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (groupMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
