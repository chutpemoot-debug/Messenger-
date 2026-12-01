package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.AppVersionPolicy
import com.example.data.model.CallIceCandidate
import com.example.data.model.CallSession
import com.example.data.model.ChatMessage
import com.example.data.model.ChatTheme
import com.example.data.model.Conversation
import com.example.data.model.ProfileLinks
import com.example.data.model.Story
import com.example.data.model.StoryGradient
import com.example.data.model.ThemeMode
import com.example.data.model.TypingIndicator
import com.example.data.model.UserPrivate
import com.example.data.model.UserPublic
import com.example.data.model.formatCallDuration
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.resolvedHandle
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MessengerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val DEVELOPER_EMAIL = "arshixqueen@gmail.com"
        const val NAME_CHANGE_COOLDOWN_DAYS = 30L
        private const val NAME_CHANGE_COOLDOWN_MILLIS = NAME_CHANGE_COOLDOWN_DAYS * 24L * 60L * 60L * 1000L
    }

    fun isDeveloperUser(user: FirebaseUser?): Boolean =
        user?.email == DEVELOPER_EMAIL && user.isEmailVerified

    fun remainingNameChangeDays(profile: UserPublic?, user: FirebaseUser?): Int {
        if (isDeveloperUser(user)) return 0
        val lastChangedMs = profile?.lastNameChangedAt?.toDate()?.time ?: return 0
        val elapsedMs = System.currentTimeMillis() - lastChangedMs
        if (elapsedMs >= NAME_CHANGE_COOLDOWN_MILLIS) return 0
        val remainingMs = NAME_CHANGE_COOLDOWN_MILLIS - elapsedMs
        val dayMs = 24L * 60L * 60L * 1000L
        return ((remainingMs + dayMs - 1L) / dayMs).toInt().coerceIn(1, NAME_CHANGE_COOLDOWN_DAYS.toInt())
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> Flow<T>.handleListenerErrors(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun syncUserProfileOnSignIn(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            check(requireUserId() == uid) { "Signed-in user mismatch" }
            val privateRef = db.collection("users_private").document(uid)
            val privateSnap = privateRef.get().await()
            if (!privateSnap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "themeMode" to ThemeMode.SYSTEM.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.email?.takeIf { it.isNotBlank() }?.let {
                    payload["email"] = it.take(254)
                }
                privateRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                user.email?.takeIf { it.isNotBlank() }?.let {
                    updates["email"] = it.take(254)
                }
                privateRef.update(updates).await()
            }

            val publicRef = db.collection("users_public").document(uid)
            val publicSnap = publicRef.get().await()
            val safeName = (
                user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                    ?: "Messenger User"
                ).take(60)
            val safePhoto = user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.take(500)
            val isDev = isDeveloperUser(user)

            if (!publicSnap.exists()) {
                val handle = ProfileLinks.generateDefaultHandle(safeName, uid)
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "customProfileSet" to false,
                    "developerVerified" to isDev,
                    "showEmailPublicly" to false,
                    "profileHandle" to handle,
                    "profileUrl" to ProfileLinks.buildProfileUrl(handle),
                    "activeStatusVisible" to true,
                    "discoverable" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                safePhoto?.let { payload["photoUrl"] = it }
                publicRef.set(payload).await()
            } else if (publicSnap.getBoolean("accountBanned") != true) {
                val customSet = publicSnap.getBoolean("customProfileSet") == true
                val existingName = publicSnap.getString("displayName")
                val existingHandle = publicSnap.getString("profileHandle")
                val existingUrl = publicSnap.getString("profileUrl")
                val updates = mutableMapOf<String, Any>(
                    "developerVerified" to isDev,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!customSet) {
                    if (existingName.isNullOrBlank()) {
                        updates["displayName"] = safeName
                    }
                    safePhoto?.let { updates["photoUrl"] = it }
                }
                if (existingHandle.isNullOrBlank() || existingUrl.isNullOrBlank()) {
                    val handleSourceName = existingName?.takeIf { it.isNotBlank() } ?: safeName
                    val handle = existingHandle?.takeIf { it.isNotBlank() }
                        ?: ProfileLinks.generateDefaultHandle(handleSourceName, uid)
                    updates["profileHandle"] = handle
                    updates["profileUrl"] = ProfileLinks.buildProfileUrl(handle)
                }
                publicRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users_public/$uid")
            Result.failure(e)
        }
    }

    fun observePrivateProfile(uid: String): Flow<UserPrivate?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user private profile read." }
        val path = "users_private/$uid"
        emitAll(
            db.collection("users_private").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPrivate::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    fun observePublicUsers(): Flow<List<UserPublic>> = flow {
        val uid = requireUserId()
        val path = "users_public"
        emitAll(
            db.collection("users_public")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserPublic::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun findUserByProfileUrl(rawInput: String): Result<UserPublic?> {
        val path = "users_public"
        return try {
            requireUserId()
            val handle = ProfileLinks.extractHandle(rawInput) ?: return Result.success(null)
            val directQuery = db.collection("users_public")
                .whereEqualTo("discoverable", true)
                .whereEqualTo("profileHandle", handle)
                .limit(1)
                .get()
                .await()
            val directMatch = directQuery.toObjects(
                UserPublic::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull()
            if (directMatch != null) return Result.success(directMatch)

            // Fallback match for legacy accounts that haven't backfilled profileHandle yet
            val discoverableSnap = db.collection("users_public")
                .whereEqualTo("discoverable", true)
                .limit(100)
                .get()
                .await()
            val fallbackMatch = discoverableSnap.toObjects(
                UserPublic::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull { user ->
                user.resolvedHandle().equals(handle, ignoreCase = true) ||
                    user.userId.equals(handle, ignoreCase = true)
            }
            Result.success(fallbackMatch)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeOwnPublicProfile(uid: String): Flow<UserPublic?> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user profile sync" }
        val path = "users_public/$uid"
        emitAll(
            db.collection("users_public").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPublic::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    fun observePublicUser(targetUserId: String): Flow<UserPublic?> = flow {
        val uid = requireUserId()
        val path = "users_public/$targetUserId"
        emitAll(
            db.collection("users_public").document(targetUserId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserPublic::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user conversation list" }
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Conversation> { uid in it.pinnedByUids }
                            .thenByDescending {
                                (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.seconds ?: 0L
                            }
                            .thenByDescending {
                                (it.lastMessageAt ?: it.updatedAt ?: it.createdAt)?.nanoseconds ?: 0
                            }
                    )
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeConversation(conversationId: String): Flow<Conversation?> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId"
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Conversation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user message observation" }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ChatMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                            .thenByDescending { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
                    )
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTypingUsers(conversationId: String, uid: String): Flow<List<TypingIndicator>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user typing observation" }
        val path = "conversations/$conversationId/typing"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("typing")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TypingIndicator::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun updateTypingStatus(
        conversation: Conversation,
        sender: UserPublic,
        composing: Boolean
    ): Result<Unit> {
        val convId = conversation.id
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (convId.isBlank() || conversation.participantUids.size < 2 || uid !in conversation.participantUids) {
            return Result.success(Unit)
        }
        if (!composing) {
            return clearTypingStatus(convId, uid)
        }
        val path = "conversations/$convId/typing/$uid"
        return try {
            check(requireUserId() == uid)
            val displayName = sender.displayName.ifBlank { "Messenger User" }.take(60)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to displayName,
                "participantUids" to conversation.participantUids,
                "composing" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("conversations").document(convId)
                .collection("typing").document(uid)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearTypingStatus(conversationId: String, uid: String): Result<Unit> {
        if (conversationId.isBlank() || uid.isBlank()) return Result.success(Unit)
        val path = "conversations/$conversationId/typing/$uid"
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (currentUid != uid) return Result.success(Unit)
            db.collection("conversations").document(conversationId)
                .collection("typing").document(uid)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeStories(): Flow<List<Story>> = flow {
        val uid = requireUserId()
        val path = "stories"
        emitAll(
            db.collection("stories")
                .whereEqualTo("discoverable", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Story::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun updateThemeMode(uid: String, mode: ThemeMode): Result<Unit> {
        val path = "users_private/$uid"
        return try {
            check(requireUserId() == uid)
            db.collection("users_private").document(uid)
                .update(
                    mapOf(
                        "themeMode" to mode.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveStatusVisible(uid: String, visible: Boolean): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            db.collection("users_public").document(uid)
                .update(
                    mapOf(
                        "activeStatusVisible" to visible,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDiscoverable(uid: String, discoverable: Boolean): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            db.collection("users_public").document(uid)
                .update(
                    mapOf(
                        "discoverable" to discoverable,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNote(uid: String, noteText: String): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            val trimmed = noteText.trim().take(60)
            val updates = if (trimmed.isEmpty()) {
                mapOf(
                    "noteText" to FieldValue.delete(),
                    "noteUpdatedAt" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "noteText" to trimmed,
                    "noteUpdatedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection("users_public").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomProfile(
        uid: String,
        displayName: String,
        avatarBase64: String? = null,
        clearCustomAvatar: Boolean = false
    ): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            val trimmedName = displayName.trim().take(60)
            require(trimmedName.isNotEmpty()) { "Name cannot be empty." }

            val publicRef = db.collection("users_public").document(uid)
            val publicSnap = publicRef.get().await()
            val existingName = publicSnap.getString("displayName")?.trim().orEmpty()
            val isDev = isDeveloperUser(auth.currentUser)
            val nameChanged = trimmedName != existingName

            val updates = mutableMapOf<String, Any>(
                "customProfileSet" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            if (nameChanged) {
                if (!isDev) {
                    val lastChangedTs = publicSnap.getTimestamp("lastNameChangedAt")
                    if (lastChangedTs != null) {
                        val elapsedMs = System.currentTimeMillis() - lastChangedTs.toDate().time
                        if (elapsedMs < NAME_CHANGE_COOLDOWN_MILLIS) {
                            val remainingMs = NAME_CHANGE_COOLDOWN_MILLIS - elapsedMs
                            val dayMs = 24L * 60L * 60L * 1000L
                            val remainingDays = ((remainingMs + dayMs - 1L) / dayMs)
                                .toInt()
                                .coerceIn(1, NAME_CHANGE_COOLDOWN_DAYS.toInt())
                            throw IllegalStateException(
                                "You can only change your name once every 30 days. Try again in $remainingDays day(s)."
                            )
                        }
                    }
                    updates["lastNameChangedAt"] = FieldValue.serverTimestamp()
                }
                updates["displayName"] = trimmedName
            }

            when {
                clearCustomAvatar -> updates["avatarBase64"] = FieldValue.delete()
                !avatarBase64.isNullOrBlank() -> updates["avatarBase64"] = avatarBase64.take(255_000)
            }
            publicRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePublicEmailVisibility(
        uid: String,
        showPublicly: Boolean
    ): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            val userEmail = auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() }?.take(254)
            val updates = if (showPublicly) {
                require(userEmail != null) {
                    "No email address is linked to this account."
                }
                mapOf(
                    "showEmailPublicly" to true,
                    "publicEmail" to userEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "showEmailPublicly" to false,
                    "publicEmail" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            db.collection("users_public").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun isMutuallyBlockedPair(uidA: String, uidB: String): Boolean {
        if (uidA == uidB) return false
        val snapA = runCatching { db.collection("users_public").document(uidA).get().await() }.getOrNull()
        val snapB = runCatching { db.collection("users_public").document(uidB).get().await() }.getOrNull()
        val userA = snapA?.toObject(UserPublic::class.java)
        val userB = snapB?.toObject(UserPublic::class.java)
        return (userA != null && uidB in userA.blockedUserIds) ||
            (userB != null && uidA in userB.blockedUserIds)
    }

    suspend fun toggleBlockUser(
        uid: String,
        targetUserId: String,
        block: Boolean
    ): Result<Unit> {
        val path = "users_public/$uid"
        return try {
            check(requireUserId() == uid)
            require(targetUserId.isNotBlank() && targetUserId != uid) {
                "You cannot block your own account."
            }
            val arrayOp = if (block) {
                FieldValue.arrayUnion(targetUserId)
            } else {
                FieldValue.arrayRemove(targetUserId)
            }
            db.collection("users_public").document(uid)
                .update(
                    mapOf(
                        "blockedUserIds" to arrayOp,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDirectConversation(
        currentUser: UserPublic,
        otherUser: UserPublic
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sorted = listOf(uid, otherUser.userId).distinct().sorted()
        if (sorted.size < 2) {
            return Result.failure(IllegalArgumentException("Select another person to message."))
        }
        val convId = "dm_${sorted[0]}_${sorted[1]}"
        val path = "conversations/$convId"
        return try {
            check(requireUserId() == uid)
            val docRef = db.collection("conversations").document(convId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                require(!currentUser.isMutuallyBlockedWith(otherUser) && !isMutuallyBlockedPair(uid, otherUser.userId)) {
                    "Messaging is disabled because one of you blocked the other."
                }
                val names = mapOf(
                    uid to currentUser.displayName.ifBlank { "Me" }.take(60),
                    otherUser.userId to otherUser.displayName.ifBlank { "Friend" }.take(60)
                )
                val photos = buildMap {
                    currentUser.photoUrl?.takeIf { it.isNotBlank() }?.let { put(uid, it.take(500)) }
                    otherUser.photoUrl?.takeIf { it.isNotBlank() }?.let { put(otherUser.userId, it.take(500)) }
                }
                val payload = mapOf(
                    "conversationType" to "DM",
                    "participantUids" to sorted,
                    "participantNames" to names,
                    "participantPhotos" to photos,
                    "createdBy" to uid,
                    "themeId" to ChatTheme.CLASSIC_BLUE.name,
                    "quickEmoji" to "👍",
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageSenderName" to "",
                    "readByUids" to listOf(uid),
                    "mutedByUids" to emptyList<String>(),
                    "pinnedByUids" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        currentUser: UserPublic,
        selectedUsers: List<UserPublic>,
        groupTitle: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val distinctOthers = selectedUsers.filter { it.userId != uid }.distinctBy { it.userId }.take(24)
        if (distinctOthers.isEmpty()) {
            return Result.failure(IllegalArgumentException("Pick at least one person for a group."))
        }
        val docRef = db.collection("conversations").document()
        val path = docRef.path
        return try {
            check(requireUserId() == uid)
            val allUsers = listOf(currentUser) + distinctOthers
            val uids = allUsers.map { it.userId }.distinct()
            val names = allUsers.associate { it.userId to it.displayName.ifBlank { "Member" }.take(60) }
            val photos = buildMap {
                allUsers.forEach { user ->
                    user.photoUrl?.takeIf { it.isNotBlank() }?.let { put(user.userId, it.take(500)) }
                }
            }
            val cleanTitle = groupTitle.trim().take(60)
                .ifBlank { distinctOthers.take(3).joinToString(", ") { it.displayName.substringBefore(" ") }.take(60) }

            val payload = mapOf(
                "conversationType" to "GROUP",
                "participantUids" to uids,
                "participantNames" to names,
                "participantPhotos" to photos,
                "groupTitle" to cleanTitle,
                "createdBy" to uid,
                "themeId" to ChatTheme.CLASSIC_BLUE.name,
                "quickEmoji" to "👍",
                "lastMessageText" to "${currentUser.displayName.substringBefore(" ")} created the group",
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to currentUser.displayName.take(60),
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "readByUids" to listOf(uid),
                "mutedByUids" to emptyList<String>(),
                "pinnedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        sender: UserPublic,
        messageType: String,
        text: String,
        imageBase64: String? = null,
        audioBase64: String? = null,
        audioDurationMs: Long? = null,
        audioWaveform: List<Int> = emptyList(),
        replyTo: ChatMessage? = null
    ): Result<Unit> {
        val convId = conversation.id
        val msgRef = db.collection("conversations").document(convId).collection("messages").document()
        val path = msgRef.path
        return try {
            val uid = requireUserId()
            require(convId.isNotBlank()) { "Conversation ID missing" }
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty() || !imageBase64.isNullOrBlank() || !audioBase64.isNullOrBlank()) {
                "Cannot send an empty message"
            }

            val senderName = sender.displayName.ifBlank { "Messenger User" }.take(60)
            val msgPayload = buildMap<String, Any> {
                put("conversationId", convId)
                put("senderId", uid)
                put("senderName", senderName)
                sender.photoUrl?.takeIf { it.isNotBlank() }?.let { put("senderPhotoUrl", it.take(500)) }
                put("participantUids", conversation.participantUids)
                put("messageType", messageType)
                put("text", cleanText)
                imageBase64?.takeIf { it.isNotBlank() }?.let { put("imageBase64", it.take(255_000)) }
                audioBase64?.takeIf { it.isNotBlank() }?.let { put("audioBase64", it.take(255_000)) }
                audioDurationMs?.let { put("audioDurationMs", it.coerceIn(0L, 65_000L)) }
                if (audioWaveform.isNotEmpty()) {
                    put("audioWaveform", audioWaveform.take(40).map { it.coerceIn(0, 100) })
                }
                replyTo?.id?.takeIf { it.isNotBlank() }?.let { replyId ->
                    put("replyToMessageId", replyId)
                    put("replyToSenderName", replyTo.senderName.ifBlank { "User" }.take(60))
                    val snippet = when (replyTo.messageType) {
                        "IMAGE" -> "Photo"
                        "VOICE" -> "Voice message"
                        else -> replyTo.text.take(200)
                    }
                    put("replyToText", snippet)
                }
                put("reactions", emptyMap<String, String>())
                put("unsent", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val preview = when (messageType) {
                "IMAGE" -> "Sent a photo"
                "VOICE" -> "Sent a voice message"
                else -> cleanText.take(300)
            }

            val convRef = db.collection("conversations").document(convId)
            val typingRef = convRef.collection("typing").document(uid)
            val convUpdate = mapOf(
                "lastMessageText" to preview,
                "lastMessageSenderId" to uid,
                "lastMessageSenderName" to senderName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "readByUids" to listOf(uid),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(msgRef, msgPayload)
                batch.update(convRef, convUpdate)
                batch.delete(typingRef)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversation: Conversation, uid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            check(requireUserId() == uid)
            if (uid in conversation.readByUids) return Result.success(Unit)
            val updatedRead = (conversation.readByUids + uid).distinct().take(25)
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "readByUids" to updatedRead,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markConversationUnread(conversation: Conversation, uid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            check(requireUserId() == uid)
            val updatedRead = conversation.readByUids.filterNot { it == uid }
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "readByUids" to updatedRead,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        conversationId: String,
        message: ChatMessage,
        uid: String,
        emoji: String
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            check(requireUserId() == uid)
            if (message.unsent) return Result.success(Unit)
            val docRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
            val current = message.reactions[uid]
            val updates = if (current == emoji) {
                mapOf(
                    "reactions.$uid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "reactions.$uid" to emoji.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unsendMessage(conversationId: String, message: ChatMessage): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            val uid = requireUserId()
            check(message.senderId == uid) { "Only the sender can unsend a message." }
            val docRef = db.collection("conversations").document(conversationId)
                .collection("messages").document(message.id)
            docRef.update(
                mapOf(
                    "unsent" to true,
                    "messageType" to "UNSENT",
                    "text" to "",
                    "imageBase64" to FieldValue.delete(),
                    "audioBase64" to FieldValue.delete(),
                    "audioDurationMs" to FieldValue.delete(),
                    "audioWaveform" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversationStyle(
        conversationId: String,
        theme: ChatTheme? = null,
        quickEmoji: String? = null,
        groupTitle: String? = null
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            requireUserId()
            val updates = buildMap<String, Any> {
                theme?.let { put("themeId", it.name) }
                quickEmoji?.takeIf { it.isNotBlank() }?.let { put("quickEmoji", it.take(16)) }
                groupTitle?.trim()?.takeIf { it.isNotBlank() }?.let { put("groupTitle", it.take(60)) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("conversations").document(conversationId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMuteConversation(conversation: Conversation, uid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            check(requireUserId() == uid)
            val next = if (uid in conversation.mutedByUids) {
                conversation.mutedByUids.filterNot { it == uid }
            } else {
                (conversation.mutedByUids + uid).distinct().take(25)
            }
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "mutedByUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinConversation(conversation: Conversation, uid: String): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            check(requireUserId() == uid)
            val next = if (uid in conversation.pinnedByUids) {
                conversation.pinnedByUids.filterNot { it == uid }
            } else {
                (conversation.pinnedByUids + uid).distinct().take(25)
            }
            db.collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "pinnedByUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createStory(
        author: UserPublic,
        storyType: String,
        caption: String,
        gradient: StoryGradient,
        imageBase64: String? = null
    ): Result<Unit> {
        val docRef = db.collection("stories").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(300)
            require(cleanCaption.isNotEmpty() || !imageBase64.isNullOrBlank()) {
                "Story needs text or a photo."
            }
            val payload = buildMap<String, Any> {
                put("authorId", uid)
                put("authorName", author.displayName.ifBlank { "Messenger User" }.take(60))
                author.photoUrl?.takeIf { it.isNotBlank() }?.let { put("authorPhotoUrl", it.take(500)) }
                put("storyType", storyType)
                put("caption", cleanCaption)
                put("gradientId", gradient.name)
                imageBase64?.takeIf { it.isNotBlank() }?.let { put("imageBase64", it.take(255_000)) }
                put("discoverable", true)
                put("viewedByUids", emptyList<String>())
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStoryViewed(story: Story, uid: String): Result<Unit> {
        val path = "stories/${story.id}"
        return try {
            check(requireUserId() == uid)
            if (uid in story.viewedByUids) return Result.success(Unit)
            val next = (story.viewedByUids + uid).distinct().take(100)
            db.collection("stories").document(story.id)
                .update(
                    mapOf(
                        "viewedByUids" to next,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserModeration(
        targetUserId: String,
        accountBanned: Boolean,
        messagesBlocked: Boolean,
        callsBlocked: Boolean,
        banReason: String? = null
    ): Result<Unit> {
        val path = "users_public/$targetUserId"
        return try {
            val currentUser = auth.currentUser
            val currentUid = requireUserId()
            check(isDeveloperUser(currentUser)) {
                "Only the verified Developer ID can moderate accounts."
            }
            require(targetUserId.isNotBlank() && targetUserId != currentUid) {
                "Cannot apply moderation actions to your own Developer account."
            }
            val effectiveMsgBlock = accountBanned || messagesBlocked
            val effectiveCallBlock = accountBanned || callsBlocked
            val cleanReason = banReason?.trim()?.takeIf { it.isNotEmpty() }?.take(200)

            val updates = mutableMapOf<String, Any>(
                "accountBanned" to accountBanned,
                "messagesBlocked" to effectiveMsgBlock,
                "callsBlocked" to effectiveCallBlock,
                "moderatedBy" to currentUid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (accountBanned) {
                updates["bannedAt"] = FieldValue.serverTimestamp()
            } else {
                updates["bannedAt"] = FieldValue.delete()
            }
            if (cleanReason != null) {
                updates["banReason"] = cleanReason
            } else {
                updates["banReason"] = FieldValue.delete()
            }
            db.collection("users_public").document(targetUserId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeActiveCalls(uid: String): Flow<List<CallSession>> = flow {
        val currentUid = requireUserId()
        check(currentUid == uid) { "Refusing cross-user call observation" }
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.status == "RINGING" || it.status == "CONNECTED" }
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeCallSession(callId: String): Flow<CallSession?> = flow {
        val uid = requireUserId()
        val path = "calls/$callId"
        emitAll(
            db.collection("calls").document(callId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            CallSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun startCall(
        conversation: Conversation,
        caller: UserPublic,
        callType: String
    ): Result<String> {
        val docRef = db.collection("calls").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            require(!caller.accountBanned) { "Your account has been permanently banned." }
            require(!caller.callsBlocked) { "Your calls have been blocked by the Developer." }
            require(callType == "AUDIO" || callType == "VIDEO") { "Invalid call type" }
            if (conversation.participantUids.size <= 2) {
                val otherUid = conversation.participantUids.firstOrNull { it != uid }
                if (otherUid != null) {
                    require(!isMutuallyBlockedPair(uid, otherUid)) {
                        "Calls are disabled because one of you blocked the other."
                    }
                }
            }
            val payload = buildMap<String, Any> {
                put("conversationId", conversation.id)
                put("callerId", uid)
                put("callerName", caller.displayName.ifBlank { "Messenger User" }.take(60))
                caller.photoUrl?.takeIf { it.isNotBlank() }?.let { put("callerPhotoUrl", it.take(500)) }
                put("participantUids", conversation.participantUids)
                put("callType", callType)
                put("status", "RINGING")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallOffer(callId: String, offerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId)
                .update(
                    mapOf(
                        "offerSdp" to offerSdp.take(40_000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun answerCall(callId: String, answerSdp: String? = null): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val callRef = db.collection("calls").document(callId)
            val snap = callRef.get().await()
            val existing = snap.toObject(CallSession::class.java)
            if (existing == null || existing.status != "RINGING") {
                return Result.success(Unit)
            }
            if (existing.participantUids.size <= 2) {
                val otherUid = existing.participantUids.firstOrNull { it != uid }
                if (otherUid != null) {
                    require(!isMutuallyBlockedPair(uid, otherUid)) {
                        "Calls are disabled because one of you blocked the other."
                    }
                }
            }
            val updates = mutableMapOf<String, Any>(
                "status" to "CONNECTED",
                "connectedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            answerSdp?.takeIf { it.isNotBlank() }?.let {
                updates["answerSdp"] = it.take(40_000)
            }
            callRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCallAnswer(callId: String, answerSdp: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId)
                .update(
                    mapOf(
                        "answerSdp" to answerSdp.take(40_000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIceCandidate(
        callId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidate: String
    ): Result<Unit> {
        val docRef = db.collection("calls").document(callId).collection("candidates").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val payload = mapOf(
                "senderId" to uid,
                "sdpMid" to sdpMid.take(64),
                "sdpMLineIndex" to sdpMLineIndex.coerceIn(0, 32),
                "candidate" to candidate.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeIceCandidates(callId: String): Flow<List<CallIceCandidate>> = flow {
        val uid = requireUserId()
        val path = "calls/$callId/candidates"
        emitAll(
            db.collection("calls").document(callId).collection("candidates")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CallIceCandidate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .handleListenerErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun declineCall(callId: String): Result<Unit> = finishCall(callId, "DECLINED")

    suspend fun endCall(callId: String): Result<Unit> = finishCall(callId, "ENDED")

    private suspend fun finishCall(callId: String, targetStatus: String): Result<Unit> {
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            require(targetStatus == "ENDED" || targetStatus == "DECLINED") { "Invalid end status" }
            val callRef = db.collection("calls").document(callId)
            val beforeSnap = callRef.get().await()
            val beforeCall = beforeSnap.toObject(
                CallSession::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)

            if (beforeCall.status == "ENDED" || beforeCall.status == "DECLINED") {
                if (beforeCall.status == "ENDED" && beforeCall.durationSeconds == null) {
                    val computed = if (beforeCall.connectedAt != null && beforeCall.endedAt != null) {
                        (beforeCall.endedAt.seconds - beforeCall.connectedAt.seconds).coerceAtLeast(0L)
                    } else 0L
                    runCatching {
                        callRef.update(
                            mapOf(
                                "durationSeconds" to computed,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
                return Result.success(Unit)
            }

            if (targetStatus == "DECLINED" && beforeCall.status != "RINGING") {
                return Result.success(Unit)
            }

            callRef.update(
                mapOf(
                    "status" to targetStatus,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val afterSnap = callRef.get().await()
            val afterCall = afterSnap.toObject(
                CallSession::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: beforeCall

            val durationSec = if (
                targetStatus == "ENDED" &&
                afterCall.connectedAt != null &&
                afterCall.endedAt != null
            ) {
                (afterCall.endedAt.seconds - afterCall.connectedAt.seconds).coerceAtLeast(0L)
            } else {
                0L
            }

            if (targetStatus == "ENDED" && afterCall.durationSeconds == null) {
                runCatching {
                    callRef.update(
                        mapOf(
                            "durationSeconds" to durationSec,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val isVideo = afterCall.callType == "VIDEO"
            val callLabel = if (isVideo) "Video call" else "Voice call"
            val callLogText = when {
                targetStatus == "DECLINED" -> "$callLabel declined"
                afterCall.connectedAt == null -> "Missed ${callLabel.lowercase()}"
                else -> "$callLabel · ${formatCallDuration(durationSec)}"
            }

            val senderName = (
                auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: afterCall.callerName.ifBlank { "Messenger User" }
                ).take(60)
            val convId = afterCall.conversationId
            if (convId.isNotBlank() && afterCall.participantUids.isNotEmpty()) {
                val msgRef = db.collection("conversations").document(convId)
                    .collection("messages").document("calllog_$callId")
                val msgPayload = buildMap<String, Any> {
                    put("conversationId", convId)
                    put("senderId", uid)
                    put("senderName", senderName)
                    put("participantUids", afterCall.participantUids)
                    put("messageType", "CALL_LOG")
                    put("text", callLogText.take(2000))
                    put("reactions", emptyMap<String, String>())
                    put("unsent", false)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                // Deterministic ID ensures at most one CALL_LOG entry even if both users tap End together
                runCatching { msgRef.set(msgPayload).await() }

                val convRef = db.collection("conversations").document(convId)
                runCatching {
                    convRef.update(
                        mapOf(
                            "lastMessageText" to callLogText.take(300),
                            "lastMessageSenderId" to uid,
                            "lastMessageSenderName" to senderName,
                            "lastMessageAt" to FieldValue.serverTimestamp(),
                            "readByUids" to listOf(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun handleNotificationReply(conversationId: String, replyText: String): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val cleanReply = replyText.trim().take(2000)
            require(cleanReply.isNotEmpty()) { "Reply cannot be empty" }

            val convSnap = db.collection("conversations").document(conversationId).get().await()
            val conversation = convSnap.toObject(
                Conversation::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Conversation not found"))

            val profileSnap = db.collection("users_public").document(uid).get().await()
            val sender = profileSnap.toObject(
                UserPublic::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserPublic(
                userId = uid,
                displayName = auth.currentUser?.displayName ?: "Messenger User",
                photoUrl = auth.currentUser?.photoUrl?.toString()
            )
            require(!sender.accountBanned) { "Account banned" }
            require(!sender.messagesBlocked) { "Messages blocked" }
            if (conversation.conversationType == "DM") {
                val otherUid = conversation.participantUids.firstOrNull { it != uid }
                if (otherUid != null) {
                    require(!isMutuallyBlockedPair(uid, otherUid)) {
                        "Messaging is disabled because one of you blocked the other."
                    }
                }
            }

            sendMessage(
                conversation = conversation,
                sender = sender,
                messageType = "TEXT",
                text = cleanReply
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun handleNotificationMarkRead(conversationId: String): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val convSnap = db.collection("conversations").document(conversationId).get().await()
            val conversation = convSnap.toObject(
                Conversation::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.success(Unit)
            markConversationRead(conversation, uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeVersionPolicy(): Flow<AppVersionPolicy> = flow {
        val uid = requireUserId()
        val path = "app_config/version_control"
        emitAll(
            db.collection("app_config").document("version_control")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            AppVersionPolicy::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: AppVersionPolicy()
                    } else {
                        AppVersionPolicy()
                    }
                }
                .handleListenerErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun updateVersionPolicy(
        minSupportedVersionCode: Int,
        blockedVersionCodes: List<Int>,
        latestVersionCode: Int? = null,
        latestVersionName: String? = null,
        releaseNotes: String? = null,
        blockReason: String? = null,
        updateUrl: String? = null
    ): Result<Unit> {
        val path = "app_config/version_control"
        return try {
            val currentUser = auth.currentUser
            val currentUid = requireUserId()
            check(isDeveloperUser(currentUser)) {
                "Only the verified Developer ID can manage app versions."
            }
            val safeMinCode = minSupportedVersionCode.coerceIn(1, 1_000_000)
            val safeBlockedCodes = blockedVersionCodes
                .filter { it >= 1 }
                .distinct()
                .sorted()
                .take(100)
            val safeLatestCode = latestVersionCode?.coerceIn(1, 1_000_000)
            val cleanLatestName = latestVersionName?.trim()?.takeIf { it.isNotEmpty() }?.take(40)
            val cleanReleaseNotes = releaseNotes?.trim()?.takeIf { it.isNotEmpty() }?.take(400)
            val cleanReason = blockReason?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            val cleanUrl = updateUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            if (cleanUrl != null) {
                require(cleanUrl.startsWith("https://")) {
                    "Update URL must start with https://"
                }
            }

            val payload = buildMap<String, Any> {
                put("minSupportedVersionCode", safeMinCode)
                put("blockedVersionCodes", safeBlockedCodes)
                put("updatedBy", currentUid)
                put("updatedAt", FieldValue.serverTimestamp())
                if (safeLatestCode != null) {
                    put("latestVersionCode", safeLatestCode)
                }
                if (cleanLatestName != null) {
                    put("latestVersionName", cleanLatestName)
                }
                if (cleanReleaseNotes != null) {
                    put("releaseNotes", cleanReleaseNotes)
                }
                if (cleanReason != null) {
                    put("blockReason", cleanReason)
                }
                if (cleanUrl != null) {
                    put("updateUrl", cleanUrl)
                }
            }
            db.collection("app_config").document("version_control").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
