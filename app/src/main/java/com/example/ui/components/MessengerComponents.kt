package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.ImageCompression
import com.example.data.model.ChatTheme
import com.example.data.model.Conversation
import com.example.data.model.StoryGradient
import com.example.data.model.UserPublic
import com.example.data.model.isMutuallyBlockedWith
import com.example.ui.theme.BerryEnd
import com.example.ui.theme.BerryStart
import com.example.ui.theme.DeveloperGoldBadge
import com.example.ui.theme.DeveloperGoldDarkTheme
import com.example.ui.theme.DeveloperGoldLightTheme
import com.example.ui.theme.MessengerBlue
import com.example.ui.theme.MessengerOnlineGreen
import com.example.ui.theme.MessengerPink
import com.example.ui.theme.MessengerPurple
import com.example.ui.theme.MessengerRoyalBlue
import com.example.ui.theme.OceanEnd
import com.example.ui.theme.OceanStart
import com.example.ui.theme.SunsetEnd
import com.example.ui.theme.SunsetStart
import com.example.ui.theme.VioletEnd
import com.example.ui.theme.VioletStart
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val AvatarColors = listOf(
    Color(0xFF0084FF),
    Color(0xFFA033FF),
    Color(0xFFFF5280),
    Color(0xFF00B4DB),
    Color(0xFF31A24C),
    Color(0xFFFF7A00)
)

@Composable
fun MessengerAvatar(
    name: String,
    photoUrl: String?,
    avatarBase64: String? = null,
    size: Dp = 52.dp,
    isOnline: Boolean = false,
    hasStoryRing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bgColor = remember(name) {
        AvatarColors[abs(name.hashCode()) % AvatarColors.size]
    }
    val ringPadding = if (hasStoryRing) 3.dp else 0.dp
    val ringBrush = Brush.linearGradient(listOf(MessengerBlue, MessengerPurple, MessengerPink))

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hasStoryRing) {
                        Modifier
                            .border(2.5.dp, ringBrush, CircleShape)
                            .padding(ringPadding)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            val initials = remember(name) {
                name.trim()
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { "M" }
            }
            Text(
                text = initials,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp
            )
            if (!avatarBase64.isNullOrBlank()) {
                Base64Image(
                    base64 = avatarBase64,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (!photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = "$name avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (isOnline) {
            val dotSize = (size.value * 0.28f).dp.coerceIn(11.dp, 18.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(MessengerOnlineGreen)
            )
        }
    }
}

@Composable
fun MessengerDisplayName(
    name: String,
    isDeveloperVerified: Boolean,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    normalColor: Color = MaterialTheme.colorScheme.onBackground,
    goldColorOverride: Color? = null,
    fontWeight: FontWeight? = style.fontWeight,
    maxLines: Int = 1,
    badgeSize: Dp = 17.dp,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val textColor = if (isDeveloperVerified) {
        goldColorOverride ?: if (isDark) DeveloperGoldDarkTheme else DeveloperGoldLightTheme
    } else {
        normalColor
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Text(
            text = name,
            style = style,
            fontWeight = if (isDeveloperVerified) FontWeight.Bold else fontWeight,
            color = textColor,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (isDeveloperVerified) {
            Spacer(modifier = Modifier.width(5.dp))
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = "Verified Developer",
                tint = DeveloperGoldBadge,
                modifier = Modifier.size(badgeSize)
            )
        }
    }
}

@Composable
fun GroupConversationAvatar(
    conversation: Conversation,
    currentUserId: String,
    usersById: Map<String, UserPublic> = emptyMap(),
    size: Dp = 54.dp,
    modifier: Modifier = Modifier
) {
    val others = remember(conversation, currentUserId) {
        conversation.participantUids.filter { it != currentUserId }.take(2)
    }
    val firstUid = others.getOrNull(0) ?: currentUserId
    val secondUid = others.getOrNull(1) ?: firstUid
    val smallSize = (size.value * 0.68f).dp
    val firstUser = usersById[firstUid]
    val secondUser = usersById[secondUid]

    Box(modifier = modifier.size(size)) {
        MessengerAvatar(
            name = secondUser?.displayName ?: conversation.participantNames[secondUid] ?: "Group",
            photoUrl = secondUser?.photoUrl ?: conversation.participantPhotos[secondUid],
            avatarBase64 = secondUser?.avatarBase64,
            size = smallSize,
            modifier = Modifier.align(Alignment.TopEnd)
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .size(smallSize + 3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.background)
                .padding(1.5.dp)
        ) {
            MessengerAvatar(
                name = firstUser?.displayName ?: conversation.participantNames[firstUid] ?: "Chat",
                photoUrl = firstUser?.photoUrl ?: conversation.participantPhotos[firstUid],
                avatarBase64 = firstUser?.avatarBase64,
                size = smallSize
            )
        }
    }
}

@Composable
fun NoteSpeechBubble(
    text: String,
    isPlaceholder: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shadowElevation = 2.dp,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isPlaceholder) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun Base64Image(
    base64: String,
    contentDescription: String,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier
) {
    val bitmap: Bitmap? = remember(base64) {
        ImageCompression.decodeBase64Bitmap(base64)
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Photo unavailable",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

fun chatThemeBrush(theme: ChatTheme): Brush = when (theme) {
    ChatTheme.CLASSIC_BLUE -> Brush.linearGradient(listOf(MessengerBlue, MessengerRoyalBlue))
    ChatTheme.BERRY -> Brush.linearGradient(listOf(BerryStart, BerryEnd))
    ChatTheme.SUNSET -> Brush.linearGradient(listOf(SunsetStart, SunsetEnd))
    ChatTheme.OCEAN -> Brush.linearGradient(listOf(OceanStart, OceanEnd))
    ChatTheme.VIOLET -> Brush.linearGradient(listOf(VioletStart, VioletEnd))
}

fun chatThemeAccentColor(theme: ChatTheme): Color = when (theme) {
    ChatTheme.CLASSIC_BLUE -> MessengerBlue
    ChatTheme.BERRY -> BerryEnd
    ChatTheme.SUNSET -> SunsetEnd
    ChatTheme.OCEAN -> OceanEnd
    ChatTheme.VIOLET -> VioletStart
}

fun storyGradientBrush(gradient: StoryGradient): Brush = when (gradient) {
    StoryGradient.BLUE_VIOLET -> Brush.linearGradient(listOf(MessengerBlue, MessengerPurple, MessengerPink))
    StoryGradient.SUNSET -> Brush.linearGradient(listOf(SunsetStart, SunsetEnd))
    StoryGradient.EMERALD -> Brush.linearGradient(listOf(Color(0xFF11998E), Color(0xFF38EF7D)))
    StoryGradient.MIDNIGHT -> Brush.linearGradient(listOf(Color(0xFF141E30), Color(0xFF243B55)))
}

fun conversationTitle(conversation: Conversation, currentUserId: String): String {
    if (conversation.conversationType == "GROUP") {
        return conversation.groupTitle?.takeIf { it.isNotBlank() } ?: "Group Chat"
    }
    val otherUid = conversation.participantUids.firstOrNull { it != currentUserId } ?: currentUserId
    return conversation.participantNames[otherUid] ?: "Messenger User"
}

fun conversationOtherUserId(conversation: Conversation, currentUserId: String): String? {
    if (conversation.conversationType == "GROUP") return null
    return conversation.participantUids.firstOrNull { it != currentUserId }
}

fun isUserRecentlyActive(user: UserPublic?): Boolean {
    if (user == null || !user.activeStatusVisible) return false
    val last = user.lastActiveAt?.toDate()?.time ?: return true
    val diffMinutes = (System.currentTimeMillis() - last) / 60_000L
    return diffMinutes <= 30
}

fun isUserRecentlyActiveFor(self: UserPublic?, other: UserPublic?): Boolean {
    if (self.isMutuallyBlockedWith(other)) return false
    return isUserRecentlyActive(other)
}

fun formatMessengerTimestamp(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return ""
    val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
    val diffMin = diffMs / 60_000L
    val diffHrs = diffMin / 60L
    val diffDays = diffHrs / 24L
    return when {
        diffMin < 1 -> "Now"
        diffMin < 60 -> "${diffMin}m"
        diffHrs < 24 -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        diffDays < 7 -> SimpleDateFormat("EEE", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun formatMessageBubbleTime(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return "Sending..."
    val now = Date()
    val msgCal = Calendar.getInstance().apply { time = date }
    val nowCal = Calendar.getInstance().apply { time = now }
    val sameYear = msgCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
    val sameDay = sameYear && msgCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    val olderThan24Hours = (now.time - date.time) >= 24L * 60L * 60L * 1000L

    return when {
        sameDay && !olderThan24Hours -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        sameYear -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(date)
        else -> SimpleDateFormat("MMM d, yyyy, h:mm a", Locale.getDefault()).format(date)
    }
}
