package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.AutoAwesomeMotion
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.BuildConfig
import com.example.R
import com.example.calls.MessengerNotificationHelper
import com.example.data.MessengerRepository
import com.example.data.NetworkStatus
import com.example.data.PlayUpdateController
import com.example.data.PlayUpdateUiState
import com.example.data.attemptAutoSignIn
import com.example.data.checkPendingFacebookAuth
import com.example.data.model.AppVersionPolicy
import com.example.data.model.CallSession
import com.example.data.model.Conversation
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserPublic
import com.example.data.model.formatCallDuration
import com.example.data.model.hasRecommendedUpdate
import com.example.data.model.isMutuallyBlockedWith
import com.example.data.model.isVersionBlocked
import com.example.data.model.resolvedDurationSeconds
import com.example.data.model.resolvedProfileUrl
import com.example.data.rememberNetworkStatus
import com.example.data.signOut
import com.example.ui.components.MessengerAvatar
import com.example.ui.components.MessengerDisplayName
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.NewMessageScreen
import com.example.ui.screens.PeopleScreen
import com.example.ui.screens.PoisonHologramIntroScreen
import com.example.ui.screens.StoriesScreen
import com.example.ui.theme.MessengerBlue
import com.example.ui.theme.MessengerPink
import com.example.ui.theme.MessengerPurple
import com.example.ui.theme.MessengerTheme
import com.example.ui.viewmodel.ChatThreadViewModel
import com.example.ui.viewmodel.IncomingMessageBanner
import com.example.ui.viewmodel.MessengerHomeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

private object Routes {
    const val MAIN = "main"
    const val NEW_MESSAGE = "new_message?group={group}"
    const val CHAT_THREAD = "chat_thread/{conversationId}"

    fun newMessage(group: Boolean = false) = "new_message?group=$group"
    fun chatThread(conversationId: String) = "chat_thread/$conversationId"
}

private enum class HomeTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHATS(
        labelRes = R.string.tab_chats,
        selectedIcon = Icons.AutoMirrored.Filled.Chat,
        unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
        testTag = "nav_tab_chats"
    ),
    PEOPLE(
        labelRes = R.string.tab_people,
        selectedIcon = Icons.Filled.People,
        unselectedIcon = Icons.Outlined.People,
        testTag = "nav_tab_people"
    ),
    STORIES(
        labelRes = R.string.tab_stories,
        selectedIcon = Icons.Filled.AutoAwesomeMotion,
        unselectedIcon = Icons.Outlined.AutoAwesomeMotion,
        testTag = "nav_tab_stories"
    ),
    MENU(
        labelRes = R.string.tab_menu,
        selectedIcon = Icons.Filled.Menu,
        unselectedIcon = Icons.Outlined.Menu,
        testTag = "nav_tab_menu"
    )
}

private data class PendingOutgoingCall(
    val conversation: Conversation,
    val callType: String,
    val otherUser: UserPublic?
)

@Composable
fun MessengerApp(
    incomingProfileUrl: String? = null,
    onConsumeIncomingProfileUrl: () -> Unit = {},
    incomingCallNotification: Pair<String, String>? = null,
    onConsumeIncomingCallNotification: () -> Unit = {},
    incomingConversationId: String? = null,
    onConsumeIncomingConversationId: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showHologramIntro by rememberSaveable { mutableStateOf(true) }
    val networkStatus by rememberNetworkStatus()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            checkPendingFacebookAuth(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onAuthError = {}
            )
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { currentUser = Firebase.auth.currentUser },
                scope = scope
            )
        }
    }

    val user = currentUser
    Box(modifier = Modifier.fillMaxSize()) {
        if (showHologramIntro) {
            MessengerTheme {
                PoisonHologramIntroScreen(
                    onFinished = { showHologramIntro = false }
                )
            }
        } else if (user == null) {
            MessengerTheme {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            }
        } else {
            key(user.uid) {
                AuthenticatedMessengerRoot(
                    user = user,
                    incomingProfileUrl = incomingProfileUrl,
                    onConsumeIncomingProfileUrl = onConsumeIncomingProfileUrl,
                    incomingCallNotification = incomingCallNotification,
                    onConsumeIncomingCallNotification = onConsumeIncomingCallNotification,
                    incomingConversationId = incomingConversationId,
                    onConsumeIncomingConversationId = onConsumeIncomingConversationId,
                    onSignOut = {
                        signOut(credentialManager = credentialManager, scope = scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = !showHologramIntro && networkStatus != NetworkStatus.CONNECTED,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 4.dp, start = 16.dp, end = 16.dp)
        ) {
            ConnectYourInternetPill(networkStatus = networkStatus)
        }
    }
}

@Composable
private fun ConnectYourInternetPill(networkStatus: NetworkStatus) {
    val isOffline = networkStatus == NetworkStatus.OFFLINE
    val bgColor = if (isOffline) Color(0xFFD32F2F) else Color(0xFFE65100)
    val label = stringResource(
        if (isOffline) R.string.connect_your_internet else R.string.connect_your_internet_slow
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        shadowElevation = 6.dp,
        modifier = Modifier.testTag("internet_status_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.NetworkCheck,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AuthenticatedMessengerRoot(
    user: FirebaseUser,
    incomingProfileUrl: String?,
    onConsumeIncomingProfileUrl: () -> Unit,
    incomingCallNotification: Pair<String, String>?,
    onConsumeIncomingCallNotification: () -> Unit,
    incomingConversationId: String?,
    onConsumeIncomingConversationId: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val homeViewModel: MessengerHomeViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MessengerHomeViewModel(
                    appContext = app.applicationContext,
                    repository = MessengerRepository(db),
                    currentUserId = user.uid,
                    firebaseUser = user
                )
            }
        }
    )

    val privateState by homeViewModel.privateProfile.collectAsStateWithLifecycle()
    val ownPublicState by homeViewModel.ownPublicProfile.collectAsStateWithLifecycle()
    val usersState by homeViewModel.publicUsers.collectAsStateWithLifecycle()
    val conversationsState by homeViewModel.conversations.collectAsStateWithLifecycle()
    val storiesState by homeViewModel.stories.collectAsStateWithLifecycle()
    val currentCall by homeViewModel.currentCallSession.collectAsStateWithLifecycle()
    val isMuted by homeViewModel.isMuted.collectAsStateWithLifecycle()
    val isSpeakerOn by homeViewModel.isSpeakerOn.collectAsStateWithLifecycle()
    val peerConnectionState by homeViewModel.peerConnectionState.collectAsStateWithLifecycle()
    val localVideoTrack by homeViewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by homeViewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val inAppBanner by homeViewModel.inAppMessageBanner.collectAsStateWithLifecycle()
    val versionPolicy by homeViewModel.versionPolicy.collectAsStateWithLifecycle()

    val playUpdateController = remember(context) { PlayUpdateController(context) }
    val playUpdateState by playUpdateController.uiState.collectAsStateWithLifecycle()

    val isDeveloperAccount = remember(user) { homeViewModel.isDeveloperAccount(user) }
    val isCurrentVersionBlocked = remember(versionPolicy, isDeveloperAccount) {
        !isDeveloperAccount && versionPolicy.isVersionBlocked(BuildConfig.VERSION_CODE)
    }
    val safeUpdateUrl = remember(versionPolicy.updateUrl) {
        versionPolicy.updateUrl?.trim()?.takeIf { it.startsWith("https://") }
    }
    val hasOptionalUpdate = remember(versionPolicy, playUpdateState, isDeveloperAccount, isCurrentVersionBlocked) {
        !isCurrentVersionBlocked && (
            playUpdateState.isUpdateDownloaded ||
                playUpdateState.isUpdateAvailable ||
                (!isDeveloperAccount && versionPolicy.hasRecommendedUpdate(BuildConfig.VERSION_CODE))
            )
    }
    val canTriggerDirectUpdate = remember(playUpdateState, safeUpdateUrl) {
        playUpdateState.isUpdateDownloaded || playUpdateState.isUpdateAvailable || safeUpdateUrl != null
    }
    var dismissedUpdateKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showUpdateDetailsDialog by remember { mutableStateOf(false) }
    val activeUpdateKey = remember(
        versionPolicy.latestVersionCode,
        playUpdateState.availableVersionCode,
        playUpdateState.isUpdateDownloaded
    ) {
        when {
            playUpdateState.isUpdateDownloaded -> "play_downloaded"
            playUpdateState.isUpdateAvailable -> "play_${playUpdateState.availableVersionCode ?: 0}"
            else -> "policy_${versionPolicy.latestVersionCode ?: 0}"
        }
    }
    val showUpdateBanner = hasOptionalUpdate &&
        (playUpdateState.isUpdateDownloaded || dismissedUpdateKey != activeUpdateKey)

    val themeMode = ThemeMode.fromRaw((privateState as? UiState.Success)?.data?.themeMode)
    val selfProfile = (ownPublicState as? UiState.Success)?.data
        ?: homeViewModel.fallbackSelfProfile(user)
    val allUsers = remember(usersState) {
        (usersState as? UiState.Success)?.data.orEmpty()
    }
    val usersById = remember(allUsers) {
        allUsers.associateBy { it.userId }
    }
    val visibleCall = remember(currentCall, selfProfile, usersById, isCurrentVersionBlocked) {
        if (isCurrentVersionBlocked) return@remember null
        val call = currentCall ?: return@remember null
        if (selfProfile.callsBlocked || selfProfile.accountBanned) return@remember null
        if (call.participantUids.size <= 2) {
            val peerUid = call.participantUids.firstOrNull { it != user.uid }
            val peerUser = peerUid?.let { usersById[it] }
            if (selfProfile.isMutuallyBlockedWith(peerUser)) return@remember null
        }
        call
    }

    val unreadCount = remember(conversationsState, user.uid) {
        (conversationsState as? UiState.Success)?.data.orEmpty().count { conv ->
            user.uid !in conv.readByUids &&
                conv.lastMessageSenderId != user.uid &&
                conv.lastMessageText.isNotBlank()
        }
    }

    val navController = rememberNavController()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK && !isCurrentVersionBlocked) {
            scope.launch {
                snackbarHostState.showSnackbar("Update postponed. You can update anytime from the banner.")
            }
        }
    }

    val triggerDirectUpdate: (Boolean) -> Unit = { preferImmediate ->
        when {
            playUpdateState.isUpdateDownloaded -> {
                playUpdateController.completeFlexibleUpdate()
            }
            playUpdateState.isUpdateAvailable &&
                playUpdateController.startInAppUpdate(playUpdateLauncher, preferImmediate) -> Unit
            safeUpdateUrl != null -> {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(safeUpdateUrl))
                    )
                }.onFailure {
                    scope.launch {
                        snackbarHostState.showSnackbar("Could not open update link.")
                    }
                }
            }
            else -> {
                scope.launch {
                    snackbarHostState.showSnackbar("Update link will appear once published.")
                }
            }
        }
    }

    DisposableEffect(playUpdateController) {
        playUpdateController.registerListener()
        onDispose { playUpdateController.unregisterListener() }
    }

    DisposableEffect(lifecycleOwner, homeViewModel, playUpdateController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    homeViewModel.setAppInForeground(true)
                    playUpdateController.checkForUpdate(
                        launcher = playUpdateLauncher,
                        resumeImmediateIfInProgress = true
                    )
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    homeViewModel.setAppInForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(currentBackStackEntry) {
        val route = currentBackStackEntry?.destination?.route
        val activeConvId = if (route == Routes.CHAT_THREAD) {
            currentBackStackEntry?.arguments?.getString("conversationId")
        } else {
            null
        }
        homeViewModel.setActiveConversationId(activeConvId)
    }

    LaunchedEffect(incomingConversationId, isCurrentVersionBlocked) {
        if (isCurrentVersionBlocked) return@LaunchedEffect
        val convId = incomingConversationId ?: return@LaunchedEffect
        onConsumeIncomingConversationId()
        MessengerNotificationHelper.cancelMessageNotification(context, convId)
        navController.navigate(Routes.chatThread(convId)) {
            launchSingleTop = true
        }
    }

    LaunchedEffect(inAppBanner) {
        if (inAppBanner != null) {
            delay(4500L)
            homeViewModel.dismissMessageBanner()
        }
    }

    var pendingOutgoingCall by remember { mutableStateOf<PendingOutgoingCall?>(null) }
    var pendingAnswerCallId by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val callPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (audioGranted) {
            pendingOutgoingCall?.let { pending ->
                homeViewModel.startCall(
                    conversation = pending.conversation,
                    caller = selfProfile,
                    callType = pending.callType,
                    otherUser = pending.otherUser
                )
            }
            pendingAnswerCallId?.let { callId ->
                homeViewModel.answerCall(callId)
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Microphone permission is required for live voice & video calls.")
            }
        }
        pendingOutgoingCall = null
        pendingAnswerCallId = null
    }

    fun launchStartCallWithPermissions(conv: Conversation, callType: String, other: UserPublic?) {
        val requiredPermissions = if (callType == "VIDEO") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            homeViewModel.startCall(conv, selfProfile, callType, other)
        } else {
            pendingOutgoingCall = PendingOutgoingCall(conv, callType, other)
            pendingAnswerCallId = null
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    fun launchAnswerCallWithPermissions(callId: String, callType: String) {
        val requiredPermissions = if (callType == "VIDEO") {
            arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        } else {
            arrayOf(Manifest.permission.RECORD_AUDIO)
        }
        val missing = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            homeViewModel.answerCall(callId)
        } else {
            pendingAnswerCallId = callId
            pendingOutgoingCall = null
            callPermissionsLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(user.uid) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(incomingCallNotification) {
        val (callId, action) = incomingCallNotification ?: return@LaunchedEffect
        onConsumeIncomingCallNotification()
        homeViewModel.focusCallById(callId)
        if (action == MessengerNotificationHelper.CALL_ACTION_ANSWER) {
            val type = currentCall?.takeIf { it.id == callId }?.callType ?: "AUDIO"
            launchAnswerCallWithPermissions(callId, type)
        }
    }

    LaunchedEffect(Unit) {
        homeViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(incomingProfileUrl, isCurrentVersionBlocked) {
        if (isCurrentVersionBlocked) return@LaunchedEffect
        val url = incomingProfileUrl ?: return@LaunchedEffect
        onConsumeIncomingProfileUrl()
        homeViewModel.findUserByProfileUrl(url) { targetUser ->
            if (targetUser != null) {
                if (targetUser.userId == user.uid) {
                    scope.launch { snackbarHostState.showSnackbar("That's your own Messenger profile link!") }
                } else if (selfProfile.isMutuallyBlockedWith(targetUser)) {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Messaging & calls are blocked with ${targetUser.displayName}. URL: ${targetUser.resolvedProfileUrl()}"
                        )
                    }
                } else {
                    homeViewModel.openDirectChat(targetUser, user) { convId ->
                        navController.navigate(Routes.chatThread(convId))
                    }
                }
            }
        }
    }

    MessengerTheme(themeMode = themeMode) {
        if (isCurrentVersionBlocked) {
            VersionBannedScreen(
                policy = versionPolicy,
                playUpdateState = playUpdateState,
                onStartUpdate = { triggerDirectUpdate(true) },
                onSignOut = onSignOut
            )
            return@MessengerTheme
        }

        if (selfProfile.accountBanned && !isDeveloperAccount) {
            BannedAccountScreen(
                selfProfile = selfProfile,
                onSignOut = onSignOut
            )
            return@MessengerTheme
        }

        NavHost(
            navController = navController,
            startDestination = Routes.MAIN
        ) {
            composable(Routes.MAIN) {
                var activeTab by rememberSaveable { mutableStateOf(HomeTab.CHATS) }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            if (!useRail) {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    tonalElevation = 2.dp
                                ) {
                                    HomeTab.entries.forEach { tab ->
                                        val selected = tab == activeTab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                TabIconWithBadge(
                                                    tab = tab,
                                                    selected = selected,
                                                    unreadCount = unreadCount
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                            ),
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .statusBarsPadding()
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    modifier = Modifier.fillMaxHeight()
                                ) {
                                    HomeTab.entries.forEach { tab ->
                                        val selected = tab == activeTab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { activeTab = tab },
                                            icon = {
                                                TabIconWithBadge(
                                                    tab = tab,
                                                    selected = selected,
                                                    unreadCount = unreadCount
                                                )
                                            },
                                            label = { Text(stringResource(tab.labelRes)) },
                                            modifier = Modifier.testTag(tab.testTag)
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                                AnimatedVisibility(
                                    visible = showUpdateBanner,
                                    enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                                    exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
                                ) {
                                    UpdateAvailableBannerCard(
                                        policy = versionPolicy,
                                        playUpdateState = playUpdateState,
                                        canTriggerDirectUpdate = canTriggerDirectUpdate,
                                        onUpdateClick = { triggerDirectUpdate(false) },
                                        onShowDetails = { showUpdateDetailsDialog = true },
                                        onDismiss = { dismissedUpdateKey = activeUpdateKey }
                                    )
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (activeTab) {
                                    HomeTab.CHATS -> ChatsScreen(
                                        currentUserId = user.uid,
                                        selfProfile = selfProfile,
                                        conversationsState = conversationsState,
                                        usersState = usersState,
                                        storiesState = storiesState,
                                        onOpenConversation = { convId ->
                                            navController.navigate(Routes.chatThread(convId))
                                        },
                                        onOpenNewMessage = {
                                            navController.navigate(Routes.newMessage(group = false))
                                        },
                                        onOpenPeopleTab = { activeTab = HomeTab.PEOPLE },
                                        onStartDirectChat = { person ->
                                            homeViewModel.openDirectChat(person, user) { convId ->
                                                navController.navigate(Routes.chatThread(convId))
                                            }
                                        },
                                        onSaveNote = { homeViewModel.saveNote(it) },
                                        onToggleRead = { homeViewModel.toggleReadState(it) },
                                        onToggleMute = { homeViewModel.toggleMute(it) },
                                        onTogglePin = { homeViewModel.togglePin(it) },
                                        onToggleBlockUser = { targetId, targetName, block ->
                                            homeViewModel.toggleBlockUser(targetId, targetName, block)
                                        },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        },
                                        onOpenAvatarMenu = { activeTab = HomeTab.MENU }
                                    )

                                    HomeTab.PEOPLE -> PeopleScreen(
                                        currentUserId = user.uid,
                                        selfProfile = selfProfile,
                                        usersState = usersState,
                                        isDeveloperAccount = isDeveloperAccount,
                                        onPersonClick = { person ->
                                            homeViewModel.openDirectChat(person, user) { convId ->
                                                navController.navigate(Routes.chatThread(convId))
                                            }
                                        },
                                        onCreateGroupClick = {
                                            navController.navigate(Routes.newMessage(group = true))
                                        },
                                        onFindByUrl = { url, onResult ->
                                            homeViewModel.findUserByProfileUrl(url, onResult)
                                        },
                                        onToggleBlockUser = { targetId, targetName, block ->
                                            homeViewModel.toggleBlockUser(targetId, targetName, block)
                                        },
                                        onModerateUser = { targetId, banned, msgBlocked, callsBlocked, reason ->
                                            homeViewModel.moderateUser(
                                                targetUserId = targetId,
                                                accountBanned = banned,
                                                messagesBlocked = msgBlocked,
                                                callsBlocked = callsBlocked,
                                                banReason = reason
                                            )
                                        },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    )

                                    HomeTab.STORIES -> StoriesScreen(
                                        currentUserId = user.uid,
                                        selfProfile = selfProfile,
                                        usersById = usersById,
                                        storiesState = storiesState,
                                        onCreateStory = { type, caption, gradient, img ->
                                            homeViewModel.createStory(type, caption, gradient, img, user)
                                        },
                                        onMarkViewed = { homeViewModel.markStoryViewed(it) },
                                        onDeleteStory = { homeViewModel.deleteStory(it) },
                                        onSendReply = { author, reply, onDone ->
                                            homeViewModel.sendStoryReply(author, reply, user, onDone)
                                        }
                                    )

                                    HomeTab.MENU -> MenuScreen(
                                        selfProfile = selfProfile,
                                        email = user.email,
                                        isDeveloperAccount = isDeveloperAccount,
                                        remainingNameChangeDays = homeViewModel.remainingNameChangeDays(selfProfile, user),
                                        allUsers = allUsers,
                                        versionPolicy = versionPolicy,
                                        themeMode = themeMode,
                                        onThemeModeChange = { homeViewModel.setThemeMode(it) },
                                        onActiveStatusChange = { homeViewModel.setActiveStatusVisible(it) },
                                        onDiscoverableChange = { homeViewModel.setDiscoverable(it) },
                                        onPublicEmailVisibilityChange = { homeViewModel.setPublicEmailVisibility(it) },
                                        onUpdateCustomProfile = { name, base64, clear ->
                                            homeViewModel.updateCustomProfile(name, base64, clear)
                                        },
                                        onToggleBlockUser = { targetId, targetName, block ->
                                            homeViewModel.toggleBlockUser(targetId, targetName, block)
                                        },
                                        onModerateUser = { targetId, banned, msgBlocked, callsBlocked, reason ->
                                            homeViewModel.moderateUser(
                                                targetUserId = targetId,
                                                accountBanned = banned,
                                                messagesBlocked = msgBlocked,
                                                callsBlocked = callsBlocked,
                                                banReason = reason
                                            )
                                        },
                                        onUpdateVersionPolicy = { minCode, blockedCodes, latestCode, latestName, notes, reason, updateUrl ->
                                            homeViewModel.updateVersionPolicy(
                                                minSupportedVersionCode = minCode,
                                                blockedVersionCodes = blockedCodes,
                                                latestVersionCode = latestCode,
                                                latestVersionName = latestName,
                                                releaseNotes = notes,
                                                blockReason = reason,
                                                updateUrl = updateUrl
                                            )
                                        },
                                        onSaveNote = { homeViewModel.saveNote(it) },
                                        onShowMessage = { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        },
                                        onSignOut = onSignOut
                                    )
                                }
                                }
                            }
                        }
                    }
                }
            }

            composable(
                route = Routes.NEW_MESSAGE,
                arguments = listOf(navArgument("group") {
                    type = NavType.BoolType
                    defaultValue = false
                })
            ) { backStackEntry ->
                val initialGroup = backStackEntry.arguments?.getBoolean("group") ?: false
                NewMessageScreen(
                    currentUserId = user.uid,
                    selfProfile = selfProfile,
                    usersState = usersState,
                    initialGroupMode = initialGroup,
                    onBack = { navController.popBackStack() },
                    onSelectDirectPerson = { person ->
                        homeViewModel.openDirectChat(person, user) { convId ->
                            navController.navigate(Routes.chatThread(convId)) {
                                popUpTo(Routes.MAIN)
                            }
                        }
                    },
                    onCreateGroup = { selected, title ->
                        homeViewModel.createGroupChat(selected, title, user) { convId ->
                            navController.navigate(Routes.chatThread(convId)) {
                                popUpTo(Routes.MAIN)
                            }
                        }
                    },
                    onShowMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }

            composable(
                route = Routes.CHAT_THREAD,
                arguments = listOf(navArgument("conversationId") {
                    type = NavType.StringType
                })
            ) { backStackEntry ->
                val conversationId = backStackEntry.arguments?.getString("conversationId") ?: return@composable
                val threadViewModel: ChatThreadViewModel = viewModel(
                    key = "${user.uid}_$conversationId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            ChatThreadViewModel(
                                repository = MessengerRepository(db),
                                currentUserId = user.uid,
                                conversationId = conversationId
                            )
                        }
                    }
                )

                ChatThreadScreen(
                    viewModel = threadViewModel,
                    selfProfile = selfProfile,
                    usersById = usersById,
                    isDeveloperAccount = isDeveloperAccount,
                    onStartCall = { conv, callType, other ->
                        launchStartCallWithPermissions(conv, callType, other)
                    },
                    onToggleBlockUser = { targetId, targetName, block ->
                        homeViewModel.toggleBlockUser(targetId, targetName, block)
                    },
                    onModerateUser = { targetId, banned, msgBlocked, callsBlocked, reason ->
                        homeViewModel.moderateUser(
                            targetUserId = targetId,
                            accountBanned = banned,
                            messagesBlocked = msgBlocked,
                            callsBlocked = callsBlocked,
                            banReason = reason
                        )
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = inAppBanner != null && visibleCall == null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                inAppBanner?.let { banner ->
                    StylishIncomingMessageBanner(
                        banner = banner,
                        onOpen = {
                            homeViewModel.dismissMessageBanner()
                            MessengerNotificationHelper.cancelMessageNotification(
                                context,
                                banner.conversationId
                            )
                            navController.navigate(Routes.chatThread(banner.conversationId)) {
                                launchSingleTop = true
                            }
                        },
                        onDismiss = { homeViewModel.dismissMessageBanner() }
                    )
                }
            }
        }

        visibleCall?.let { call ->
            ActiveOrIncomingCallDialog(
                call = call,
                currentUserId = user.uid,
                usersById = usersById,
                isMuted = isMuted,
                isSpeakerOn = isSpeakerOn,
                connectionLabel = peerConnectionState,
                eglContext = homeViewModel.getEglContext(),
                localVideoTrack = localVideoTrack,
                remoteVideoTrack = remoteVideoTrack,
                onToggleMute = { homeViewModel.toggleMute() },
                onToggleSpeaker = { homeViewModel.toggleSpeaker() },
                onSwitchCamera = { homeViewModel.switchCamera() },
                onAnswer = { launchAnswerCallWithPermissions(call.id, call.callType) },
                onDecline = { homeViewModel.declineCall(call.id) },
                onEnd = { homeViewModel.endCall(call.id) },
                onDismissSummary = { homeViewModel.dismissCallSummary() }
            )
        }

        if (showUpdateDetailsDialog) {
            UpdateDetailsDialog(
                policy = versionPolicy,
                playUpdateState = playUpdateState,
                canTriggerDirectUpdate = canTriggerDirectUpdate,
                onUpdateClick = { triggerDirectUpdate(false) },
                onDismiss = { showUpdateDetailsDialog = false }
            )
        }
    }
}

@Composable
private fun StylishIncomingMessageBanner(
    banner: IncomingMessageBanner,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val accentBrush = Brush.linearGradient(listOf(MessengerBlue, MessengerPurple, MessengerPink))
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
        tonalElevation = 6.dp,
        modifier = Modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .border(1.5.dp, accentBrush, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpen)
            .testTag("in_app_message_notification_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            MessengerAvatar(
                name = banner.senderName,
                photoUrl = banner.senderPhotoUrl,
                avatarBase64 = banner.senderAvatarBase64,
                size = 46.dp,
                isOnline = true,
                hasStoryRing = true
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MessengerDisplayName(
                        name = banner.senderName,
                        isDeveloperVerified = banner.senderDeveloperVerified,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        badgeSize = 14.dp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!banner.groupTitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "in ${banner.groupTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• Now",
                        style = MaterialTheme.typography.labelSmall,
                        color = MessengerBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = banner.messageText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss notification",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BannedAccountScreen(
    selfProfile: UserPublic,
    onSignOut: () -> Unit
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Account banned",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Account Permanently Banned",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Your Messenger ID (${selfProfile.displayName}) has been permanently banned by the Developer. Messaging and calling are disabled.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!selfProfile.banReason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Text(
                        text = "Reason: ${selfProfile.banReason}",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("banned_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}

@Composable
private fun VersionBannedScreen(
    policy: AppVersionPolicy,
    playUpdateState: PlayUpdateUiState,
    onStartUpdate: () -> Unit,
    onSignOut: () -> Unit
) {
    val safeUpdateUrl = policy.updateUrl?.trim()?.takeIf { it.startsWith("https://") }
    val showUpdateAction = playUpdateState.isUpdateAvailable ||
        playUpdateState.isUpdateDownloaded ||
        safeUpdateUrl != null

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.PhonelinkLock,
                        contentDescription = "App version disabled",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "App Version Disabled",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = policy.blockReason?.takeIf { it.isNotBlank() }
                    ?: "Version v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) has been disabled by the Developer. Minimum supported version code: ${policy.minSupportedVersionCode.coerceAtLeast(1)}.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) · Required: Code ${policy.minSupportedVersionCode.coerceAtLeast(1)}+",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            if (showUpdateAction) {
                Button(
                    onClick = onStartUpdate,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("version_banned_update_button")
                ) {
                    Icon(
                        imageVector = if (playUpdateState.isUpdateDownloaded) {
                            Icons.Rounded.RestartAlt
                        } else {
                            Icons.Rounded.SystemUpdate
                        },
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        when {
                            playUpdateState.isUpdateDownloaded -> "Restart & Install Update"
                            playUpdateState.isUpdateAvailable -> "Update Now on Google Play"
                            else -> "Download Latest Version"
                        }
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("version_banned_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
        }
    }
}

@Composable
private fun UpdateAvailableBannerCard(
    policy: AppVersionPolicy,
    playUpdateState: PlayUpdateUiState,
    canTriggerDirectUpdate: Boolean,
    onUpdateClick: () -> Unit,
    onShowDetails: () -> Unit,
    onDismiss: () -> Unit
) {
    val versionTag = policy.latestVersionName?.takeIf { it.isNotBlank() }?.let { "v$it" }
        ?: policy.latestVersionCode?.let { "Code $it" }
        ?: playUpdateState.availableVersionCode?.let { "Code $it" }
        ?: "New Version"

    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 3.dp,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable { onShowDetails() }
            .testTag("update_available_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = CircleShape,
                    color = MessengerBlue,
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playUpdateState.isUpdateDownloaded) {
                                Icons.Rounded.RestartAlt
                            } else {
                                Icons.Rounded.NewReleases
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            playUpdateState.isUpdateDownloaded -> "Update Ready to Install ($versionTag)"
                            playUpdateState.isDownloading -> "Downloading Update ($versionTag)..."
                            else -> "New Update Available · $versionTag"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = policy.releaseNotes?.takeIf { it.isNotBlank() }
                            ?: "Tap to see what's new in the latest release.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canTriggerDirectUpdate && !playUpdateState.isDownloading) {
                    Button(
                        onClick = onUpdateClick,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .testTag("update_banner_action_button")
                    ) {
                        Text(
                            text = if (playUpdateState.isUpdateDownloaded) "Restart" else "Update",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                if (!playUpdateState.isUpdateDownloaded && !playUpdateState.isDownloading) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("dismiss_update_banner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss update notice",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (playUpdateState.isDownloading) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { playUpdateState.downloadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun UpdateDetailsDialog(
    policy: AppVersionPolicy,
    playUpdateState: PlayUpdateUiState,
    canTriggerDirectUpdate: Boolean,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val versionLabel = policy.latestVersionName?.takeIf { it.isNotBlank() }?.let { "v$it" }
        ?: policy.latestVersionCode?.let { "Code $it" }
        ?: playUpdateState.availableVersionCode?.let { "Code $it" }
        ?: "Latest Version"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MessengerBlue
            )
        },
        title = { Text("Update Available · $versionLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = policy.releaseNotes?.takeIf { it.isNotBlank() }
                        ?: "A newer version of Messenger is available with improvements and fixes.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        },
        confirmButton = {
            if (canTriggerDirectUpdate) {
                Button(
                    onClick = {
                        onDismiss()
                        onUpdateClick()
                    },
                    modifier = Modifier.testTag("update_dialog_confirm_button")
                ) {
                    Text(
                        when {
                            playUpdateState.isUpdateDownloaded -> "Restart & Install"
                            playUpdateState.isUpdateAvailable -> "Update Now"
                            else -> "Open Update Link"
                        }
                    )
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Got it")
                }
            }
        }
    )
}

@Composable
private fun ActiveOrIncomingCallDialog(
    call: CallSession,
    currentUserId: String,
    usersById: Map<String, UserPublic>,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    connectionLabel: String,
    eglContext: EglBase.Context?,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onSwitchCamera: () -> Unit,
    onAnswer: () -> Unit,
    onDecline: () -> Unit,
    onEnd: () -> Unit,
    onDismissSummary: () -> Unit
) {
    val isOutgoing = call.callerId == currentUserId
    val otherUid = call.participantUids.firstOrNull { it != currentUserId }
    val peerProfile = otherUid?.let { usersById[it] }
    val displayPeerName = if (isOutgoing) {
        peerProfile?.displayName ?: "Contact"
    } else {
        usersById[call.callerId]?.displayName ?: call.callerName.ifBlank { "Caller" }
    }
    val displayPhoto = if (isOutgoing) {
        peerProfile?.photoUrl
    } else {
        usersById[call.callerId]?.photoUrl ?: call.callerPhotoUrl
    }
    val displayBase64 = if (isOutgoing) {
        peerProfile?.avatarBase64
    } else {
        usersById[call.callerId]?.avatarBase64
    }

    val isEnded = call.status == "ENDED" || call.status == "DECLINED"
    var liveElapsedSeconds by remember(call.id) { mutableLongStateOf(0L) }

    LaunchedEffect(call.id, call.status, call.connectedAt) {
        if (call.status == "CONNECTED") {
            while (true) {
                val connectedMs = call.connectedAt?.toDate()?.time
                liveElapsedSeconds = if (connectedMs != null) {
                    ((System.currentTimeMillis() - connectedMs) / 1000L).coerceAtLeast(0L)
                } else {
                    liveElapsedSeconds + 1L
                }
                delay(1000L)
            }
        }
    }

    val sharedDuration = call.resolvedDurationSeconds()
    val statusText = when (call.status) {
        "CONNECTED" -> "${formatCallDuration(liveElapsedSeconds)} · $connectionLabel"
        "DECLINED" -> "Call declined"
        "ENDED" -> when {
            sharedDuration != null && call.connectedAt != null ->
                "Call ended · ${formatCallDuration(sharedDuration)}"
            call.connectedAt == null -> "Missed call"
            else -> "Call ended"
        }
        else -> if (isOutgoing) "Ringing..." else {
            if (call.callType == "VIDEO") "Incoming video call..." else "Incoming voice call..."
        }
    }

    Dialog(
        onDismissRequest = { if (isEnded) onDismissSummary() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(MessengerBlue, MessengerPurple, Color(0xFF141828))))
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            if (call.callType == "VIDEO" && call.status == "CONNECTED" && eglContext != null && remoteVideoTrack != null) {
                WebRtcVideoSurface(
                    videoTrack = remoteVideoTrack,
                    eglContext = eglContext,
                    mirror = false,
                    isOverlay = false,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (call.callType == "VIDEO" && call.status == "CONNECTED" && eglContext != null && localVideoTrack != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 20.dp, end = 20.dp)
                        .size(width = 112.dp, height = 156.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    WebRtcVideoSurface(
                        videoTrack = localVideoTrack,
                        eglContext = eglContext,
                        mirror = true,
                        isOverlay = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onSwitchCamera,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Switch camera",
                            tint = Color.White
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 28.dp)
                    .padding(top = 56.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.28f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (call.callType == "VIDEO") Icons.Rounded.Videocam else Icons.Rounded.Call,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (call.callType == "VIDEO") "Messenger Video Call" else "Messenger Voice Call",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
                if (remoteVideoTrack == null || call.status != "CONNECTED") {
                    Spacer(modifier = Modifier.height(28.dp))
                    MessengerAvatar(
                        name = displayPeerName,
                        photoUrl = displayPhoto,
                        avatarBase64 = displayBase64,
                        size = 112.dp
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    MessengerDisplayName(
                        name = displayPeerName,
                        isDeveloperVerified = if (isOutgoing) peerProfile?.developerVerified == true else usersById[call.callerId]?.developerVerified == true,
                        style = MaterialTheme.typography.headlineSmall,
                        normalColor = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.28f)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("call_status_duration_text")
                    )
                }

                if (isEnded && sharedDuration != null && call.connectedAt != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp)
                        ) {
                            Text(
                                text = "Total Call Duration",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatCallDuration(sharedDuration),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("call_ended_shared_duration")
                            )
                        }
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 44.dp)
            ) {
                when {
                    isEnded -> {
                        Button(
                            onClick = onDismissSummary,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF141828)
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier
                                .height(52.dp)
                                .width(180.dp)
                                .testTag("call_summary_done_button")
                        ) {
                            Text(
                                text = "Done",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    !isOutgoing && call.status == "RINGING" -> {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFE53935),
                            modifier = Modifier.size(64.dp)
                        ) {
                            IconButton(
                                onClick = onDecline,
                                modifier = Modifier.testTag("call_decline_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "Decline call",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.size(64.dp)
                        ) {
                            IconButton(
                                onClick = onAnswer,
                                modifier = Modifier.testTag("call_answer_button")
                            ) {
                                Icon(
                                    imageVector = if (call.callType == "VIDEO") Icons.Rounded.Videocam else Icons.Rounded.Call,
                                    contentDescription = "Answer call",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }

                    else -> {
                        Surface(
                            shape = CircleShape,
                            color = if (isMuted) Color.White else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            IconButton(
                                onClick = onToggleMute,
                                modifier = Modifier.testTag("call_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = "Toggle mute",
                                    tint = if (isMuted) Color.Black else Color.White
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFE53935),
                            modifier = Modifier.size(64.dp)
                        ) {
                            IconButton(
                                onClick = onEnd,
                                modifier = Modifier.testTag("call_end_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CallEnd,
                                    contentDescription = "End call",
                                    tint = Color.White,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isSpeakerOn) Color.White else Color.White.copy(alpha = 0.22f),
                            modifier = Modifier.size(56.dp)
                        ) {
                            IconButton(
                                onClick = onToggleSpeaker,
                                modifier = Modifier.testTag("call_speaker_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VolumeUp,
                                    contentDescription = "Toggle speaker",
                                    tint = if (isSpeakerOn) Color.Black else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebRtcVideoSurface(
    videoTrack: VideoTrack,
    eglContext: EglBase.Context,
    mirror: Boolean,
    isOverlay: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val renderer = remember(eglContext) {
        SurfaceViewRenderer(context).apply {
            init(eglContext, null)
            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
            setEnableHardwareScaler(true)
            setMirror(mirror)
            if (isOverlay) {
                setZOrderMediaOverlay(true)
            }
        }
    }

    DisposableEffect(renderer, videoTrack) {
        runCatching { videoTrack.addSink(renderer) }
        onDispose {
            runCatching { videoTrack.removeSink(renderer) }
        }
    }

    DisposableEffect(renderer) {
        onDispose {
            runCatching { renderer.release() }
        }
    }

    AndroidView(
        factory = { renderer },
        modifier = modifier
    )
}

@Composable
private fun TabIconWithBadge(
    tab: HomeTab,
    selected: Boolean,
    unreadCount: Int
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    if (tab == HomeTab.CHATS && unreadCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadCount > 99) "99+" else unreadCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
