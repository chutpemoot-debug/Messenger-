package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.ImageCompression
import com.example.data.model.Story
import com.example.data.model.StoryGradient
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.isMutuallyBlockedWith
import com.example.ui.components.Base64Image
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.components.formatMessengerTimestamp
import com.example.ui.components.storyGradientBrush
import com.example.ui.theme.DeveloperGoldDarkTheme
import com.example.ui.theme.MessengerBlue
import kotlinx.coroutines.launch

@Composable
fun StoriesScreen(
    currentUserId: String,
    selfProfile: UserPublic,
    usersById: Map<String, UserPublic>,
    storiesState: UiState<List<Story>>,
    onCreateStory: (storyType: String, caption: String, gradient: StoryGradient, imageBase64: String?) -> Unit,
    onMarkViewed: (Story) -> Unit,
    onDeleteStory: (String) -> Unit,
    onSendReply: (author: UserPublic, replyText: String, onDone: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showComposer by remember { mutableStateOf(false) }
    var pendingImageBase64 by remember { mutableStateOf<String?>(null) }
    var viewingStory by remember { mutableStateOf<Story?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val compressed = ImageCompression.compressUriToBase64(context, uri)
                if (compressed != null) {
                    pendingImageBase64 = compressed
                    showComposer = true
                }
            }
        }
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
                text = stringResource(R.string.tab_stories),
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
                    onClick = {
                        pendingImageBase64 = null
                        showComposer = true
                    },
                    modifier = Modifier.testTag("add_text_story_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Create text story",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        when (storiesState) {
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
                        text = storiesState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(key = "add_story_card") {
                        AddStoryCard(
                            selfProfile = selfProfile,
                            onPickPhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onCreateTextStory = {
                                pendingImageBase64 = null
                                showComposer = true
                            }
                        )
                    }

                    items(storiesState.data, key = { it.id }) { story ->
                        val isViewed = currentUserId in story.viewedByUids
                        val authorProfile = usersById[story.authorId]
                        val isBlocked = selfProfile.isMutuallyBlockedWith(authorProfile)
                        StoryGridCard(
                            story = story,
                            authorProfile = authorProfile,
                            isViewed = isViewed,
                            isBlocked = isBlocked,
                            onClick = {
                                onMarkViewed(story)
                                viewingStory = story
                            }
                        )
                    }
                }
            }
        }
    }

    if (showComposer) {
        StoryComposerDialog(
            initialImageBase64 = pendingImageBase64,
            onPickPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = {
                showComposer = false
                pendingImageBase64 = null
            },
            onPublish = { type, caption, gradient, img ->
                onCreateStory(type, caption, gradient, img)
                showComposer = false
                pendingImageBase64 = null
            }
        )
    }

    viewingStory?.let { activeStory ->
        val authorProfile = usersById[activeStory.authorId]
        val isBlocked = selfProfile.isMutuallyBlockedWith(authorProfile)
        StoryViewerDialog(
            story = activeStory,
            authorProfile = authorProfile,
            currentUserId = currentUserId,
            isBlocked = isBlocked,
            onDismiss = { viewingStory = null },
            onDelete = {
                onDeleteStory(activeStory.id)
                viewingStory = null
            },
            onReply = { reply ->
                val author = authorProfile ?: UserPublic(
                    userId = activeStory.authorId,
                    displayName = activeStory.authorName,
                    photoUrl = activeStory.authorPhotoUrl
                )
                onSendReply(author, reply) {
                    viewingStory = null
                }
            }
        )
    }
}

@Composable
private fun AddStoryCard(
    selfProfile: UserPublic,
    onPickPhoto: () -> Unit,
    onCreateTextStory: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCreateTextStory)
            .testTag("add_story_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MessengerBlue.copy(alpha = 0.25f),
                                MaterialTheme.colorScheme.surfaceContainer
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                MessengerAvatar(
                    name = selfProfile.displayName,
                    photoUrl = selfProfile.photoUrl,
                    avatarBase64 = selfProfile.avatarBase64,
                    size = 64.dp
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = MessengerBlue,
                    modifier = Modifier
                        .size(40.dp)
                        .border(3.dp, MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                        .clickable(onClick = onPickPhoto)
                        .testTag("add_photo_story_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_to_story),
                            tint = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.add_to_story),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun StoryGridCard(
    story: Story,
    authorProfile: UserPublic?,
    isViewed: Boolean,
    isBlocked: Boolean,
    onClick: () -> Unit
) {
    val gradient = remember(story.gradientId) { StoryGradient.fromRaw(story.gradientId) }
    val authorName = authorProfile?.displayName ?: story.authorName
    val authorPhotoUrl = authorProfile?.photoUrl ?: story.authorPhotoUrl

    Surface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("story_card_${story.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(storyGradientBrush(gradient))
        ) {
            if (!story.imageBase64.isNullOrBlank()) {
                Base64Image(
                    base64 = story.imageBase64,
                    contentDescription = "$authorName story",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Scrim for legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
            )

            // Author avatar ring top-left
            Box(
                modifier = Modifier
                    .padding(10.dp)
                    .align(Alignment.TopStart)
            ) {
                MessengerAvatar(
                    name = authorName,
                    photoUrl = authorPhotoUrl,
                    avatarBase64 = authorProfile?.avatarBase64,
                    size = 40.dp,
                    hasStoryRing = !isViewed && !isBlocked
                )
            }

            // Centered caption for text stories
            if (story.imageBase64.isNullOrBlank() && story.caption.isNotBlank()) {
                Text(
                    text = story.caption,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 14.dp)
                )
            }

            // Author name bottom-left
            MessengerDisplayName(
                name = authorName,
                isDeveloperVerified = authorProfile?.developerVerified == true,
                style = MaterialTheme.typography.titleSmall,
                normalColor = Color.White,
                goldColorOverride = DeveloperGoldDarkTheme,
                badgeSize = 15.dp,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun StoryComposerDialog(
    initialImageBase64: String?,
    onPickPhoto: () -> Unit,
    onDismiss: () -> Unit,
    onPublish: (type: String, caption: String, gradient: StoryGradient, imageBase64: String?) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var selectedGradient by remember { mutableStateOf(StoryGradient.BLUE_VIOLET) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create story") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!initialImageBase64.isNullOrBlank()) {
                    Base64Image(
                        base64 = initialImageBase64,
                        contentDescription = "Selected story photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(storyGradientBrush(selectedGradient))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = caption.ifBlank { "Your story text appears here" },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = if (caption.isBlank()) 0.7f else 1f),
                            textAlign = TextAlign.Center,
                            maxLines = 3
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StoryGradient.entries.forEach { grad ->
                            val selected = grad == selectedGradient
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(storyGradientBrush(grad))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier
                                    )
                                    .clickable { selectedGradient = grad }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 300) caption = it },
                    label = { Text(if (initialImageBase64 == null) "Story text" else "Caption (optional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("story_caption_input")
                )

                OutlinedButton(
                    onClick = onPickPhoto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (initialImageBase64 == null) "Pick a photo instead" else "Change photo")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            val canPost = !initialImageBase64.isNullOrBlank() || caption.isNotBlank()
            Button(
                onClick = {
                    val type = if (!initialImageBase64.isNullOrBlank()) "IMAGE" else "TEXT"
                    onPublish(type, caption, selectedGradient, initialImageBase64)
                },
                enabled = canPost,
                modifier = Modifier.testTag("story_publish_button")
            ) {
                Text("Share")
            }
        }
    )
}

@Composable
private fun StoryViewerDialog(
    story: Story,
    authorProfile: UserPublic?,
    currentUserId: String,
    isBlocked: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onReply: (String) -> Unit
) {
    var replyText by remember { mutableStateOf("") }
    val gradient = remember(story.gradientId) { StoryGradient.fromRaw(story.gradientId) }
    val authorName = authorProfile?.displayName ?: story.authorName
    val authorPhotoUrl = authorProfile?.photoUrl ?: story.authorPhotoUrl
    val authorEmailText = if (authorProfile?.showEmailPublicly == true && !authorProfile.publicEmail.isNullOrBlank()) {
        "${authorProfile.publicEmail} · ${formatMessengerTimestamp(story.createdAt)}"
    } else {
        formatMessengerTimestamp(story.createdAt)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(storyGradientBrush(gradient))
            ) {
                if (!story.imageBase64.isNullOrBlank()) {
                    Base64Image(
                        base64 = story.imageBase64,
                        contentDescription = "Story image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = story.caption,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(28.dp)
                    )
                }
            }

            // Top Header
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent))
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                LinearProgressIndicator(
                    progress = { 1f },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MessengerAvatar(
                        name = authorName,
                        photoUrl = authorPhotoUrl,
                        avatarBase64 = authorProfile?.avatarBase64,
                        size = 40.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MessengerDisplayName(
                            name = authorName,
                            isDeveloperVerified = authorProfile?.developerVerified == true,
                            style = MaterialTheme.typography.titleMedium,
                            normalColor = Color.White,
                            goldColorOverride = DeveloperGoldDarkTheme,
                            badgeSize = 16.dp
                        )
                        Text(
                            text = authorEmailText,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (story.authorId == currentUserId) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Delete story",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close story",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Caption + Reply Bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))
                    )
                    .padding(16.dp)
            ) {
                if (!story.imageBase64.isNullOrBlank() && story.caption.isNotBlank()) {
                    Text(
                        text = story.caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }

                if (story.authorId != currentUserId) {
                    if (isBlocked) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("story_reply_blocked_pill")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Messaging blocked",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = replyText,
                                onValueChange = { if (it.length <= 200) replyText = it },
                                placeholder = { Text("Send message...", color = Color.White.copy(alpha = 0.7f)) },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val trimmed = replyText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onReply(trimmed)
                                    }
                                },
                                enabled = replyText.isNotBlank()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Reply to story",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Seen by ${story.viewedByUids.filter { it != currentUserId }.size} people",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
