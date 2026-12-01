package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class ChatTheme(val label: String) {
    CLASSIC_BLUE("Classic Blue"),
    BERRY("Berry"),
    SUNSET("Sunset"),
    OCEAN("Ocean"),
    VIOLET("Messenger Gradient");

    companion object {
        fun fromRaw(raw: String?): ChatTheme =
            entries.firstOrNull { it.name == raw } ?: CLASSIC_BLUE
    }
}

enum class StoryGradient(val label: String) {
    BLUE_VIOLET("Messenger"),
    SUNSET("Sunset"),
    EMERALD("Emerald"),
    MIDNIGHT("Midnight");

    companion object {
        fun fromRaw(raw: String?): StoryGradient =
            entries.firstOrNull { it.name == raw } ?: BLUE_VIOLET
    }
}

@Keep
@IgnoreExtraProperties
data class UserPrivate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val themeMode: String = ThemeMode.SYSTEM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPublic(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val avatarBase64: String? = null,
    val customProfileSet: Boolean = false,
    val developerVerified: Boolean = false,
    val showEmailPublicly: Boolean = false,
    val publicEmail: String? = null,
    val lastNameChangedAt: Timestamp? = null,
    val profileHandle: String? = null,
    val profileUrl: String? = null,
    val noteText: String? = null,
    @ServerTimestamp val noteUpdatedAt: Timestamp? = null,
    val activeStatusVisible: Boolean = true,
    val discoverable: Boolean = true,
    val accountBanned: Boolean = false,
    val messagesBlocked: Boolean = false,
    val callsBlocked: Boolean = false,
    val banReason: String? = null,
    val bannedAt: Timestamp? = null,
    val moderatedBy: String? = null,
    val blockedUserIds: List<String> = emptyList(),
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun UserPublic.hasBlocked(otherUserId: String?): Boolean =
    !otherUserId.isNullOrBlank() && otherUserId in blockedUserIds

fun UserPublic?.isMutuallyBlockedWith(other: UserPublic?): Boolean {
    if (this == null || other == null) return false
    if (this.userId == other.userId) return false
    return this.hasBlocked(other.userId) || other.hasBlocked(this.userId)
}

object ProfileLinks {
    const val BASE_URL = "https://m.me/"
    const val CUSTOM_SCHEME_PREFIX = "messenger://u/"

    fun generateDefaultHandle(displayName: String, userId: String): String {
        val cleanedSlug = displayName
            .trim()
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), ".")
            .trim('.')
            .take(24)
            .ifBlank { "user" }
        val uidSuffix = userId
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(5)
            .ifBlank { "id001" }
        val combined = "$cleanedSlug.$uidSuffix".take(40).trimEnd('.', '-', '_')
        return if (combined.length >= 3 && combined.first().isLetterOrDigit()) {
            combined
        } else {
            "u.$uidSuffix".padEnd(4, '0')
        }
    }

    fun buildProfileUrl(handle: String): String = "$BASE_URL$handle"

    fun extractHandle(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val noQuery = trimmed.substringBefore("?").substringBefore("#").trim().trimEnd('/')
        val lower = noQuery.lowercase()
        val stripped = when {
            lower.startsWith("https://m.me/") -> noQuery.substring("https://m.me/".length)
            lower.startsWith("http://m.me/") -> noQuery.substring("http://m.me/".length)
            lower.startsWith("https://www.m.me/") -> noQuery.substring("https://www.m.me/".length)
            lower.startsWith("m.me/") -> noQuery.substring("m.me/".length)
            lower.startsWith("messenger://u/") -> noQuery.substring("messenger://u/".length)
            lower.startsWith("messenger://profile/") -> noQuery.substring("messenger://profile/".length)
            else -> noQuery
        }.trim().trim('/').removePrefix("@").lowercase()
        return stripped.takeIf { it.isNotBlank() }
    }
}

fun UserPublic.resolvedHandle(): String =
    profileHandle?.takeIf { it.isNotBlank() }
        ?: ProfileLinks.generateDefaultHandle(displayName, userId)

fun UserPublic.resolvedProfileUrl(): String =
    profileUrl?.takeIf { it.isNotBlank() }
        ?: ProfileLinks.buildProfileUrl(resolvedHandle())

fun UserPublic.matchesSearchOrUrl(rawQuery: String): Boolean {
    val q = rawQuery.trim().lowercase()
    if (q.isEmpty()) return true
    if (displayName.lowercase().contains(q)) return true
    if (resolvedHandle().lowercase().contains(q)) return true
    if (resolvedProfileUrl().lowercase().contains(q)) return true
    if (showEmailPublicly && publicEmail?.lowercase()?.contains(q) == true) return true
    val extracted = ProfileLinks.extractHandle(rawQuery)
    if (extracted != null && (resolvedHandle().equals(extracted, ignoreCase = true) || userId.equals(extracted, ignoreCase = true))) {
        return true
    }
    return false
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val conversationType: String = "DM",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantPhotos: Map<String, String> = emptyMap(),
    val groupTitle: String? = null,
    val createdBy: String = "",
    val themeId: String = ChatTheme.CLASSIC_BLUE.name,
    val quickEmoji: String = "👍",
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageSenderName: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val readByUids: List<String> = emptyList(),
    val mutedByUids: List<String> = emptyList(),
    val pinnedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val participantUids: List<String> = emptyList(),
    val messageType: String = "TEXT",
    val text: String = "",
    val imageBase64: String? = null,
    val audioBase64: String? = null,
    val audioDurationMs: Long? = null,
    val audioWaveform: List<Int> = emptyList(),
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    val unsent: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TypingIndicator(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val participantUids: List<String> = emptyList(),
    val composing: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Story(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val storyType: String = "TEXT",
    val caption: String = "",
    val gradientId: String = StoryGradient.BLUE_VIOLET.name,
    val imageBase64: String? = null,
    val discoverable: Boolean = true,
    val viewedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String? = null,
    val participantUids: List<String> = emptyList(),
    val callType: String = "AUDIO",
    val status: String = "RINGING",
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val connectedAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    val durationSeconds: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallIceCandidate(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun CallSession.resolvedDurationSeconds(): Long? {
    if (connectedAt != null && endedAt != null) {
        return (endedAt.seconds - connectedAt.seconds).coerceAtLeast(0L)
    }
    return durationSeconds?.coerceAtLeast(0L)
}

fun formatCallDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val mins = (safe % 3600L) / 60L
    val secs = safe % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins, secs)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
}

@Keep
@IgnoreExtraProperties
data class AppVersionPolicy(
    val minSupportedVersionCode: Int = 1,
    val blockedVersionCodes: List<Int> = emptyList(),
    val latestVersionCode: Int? = null,
    val latestVersionName: String? = null,
    val releaseNotes: String? = null,
    val blockReason: String? = null,
    val updateUrl: String? = null,
    val updatedBy: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun AppVersionPolicy.isVersionBlocked(versionCode: Int): Boolean {
    return versionCode < minSupportedVersionCode.coerceAtLeast(1) ||
        versionCode in blockedVersionCodes
}

fun AppVersionPolicy.hasRecommendedUpdate(versionCode: Int): Boolean {
    val latest = latestVersionCode ?: return false
    return latest > versionCode && !isVersionBlocked(versionCode)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
