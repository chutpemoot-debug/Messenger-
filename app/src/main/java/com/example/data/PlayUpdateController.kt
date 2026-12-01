package com.example.data

import android.content.Context
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayUpdateUiState(
    val isUpdateAvailable: Boolean = false,
    val availableVersionCode: Int? = null,
    val isImmediateAllowed: Boolean = false,
    val isFlexibleAllowed: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val isUpdateDownloaded: Boolean = false
)

class PlayUpdateController(context: Context) {
    private val appContext = context.applicationContext
    private val appUpdateManager: AppUpdateManager? = runCatching {
        AppUpdateManagerFactory.create(appContext)
    }.getOrNull()

    private val _uiState = MutableStateFlow(PlayUpdateUiState())
    val uiState: StateFlow<PlayUpdateUiState> = _uiState.asStateFlow()

    private var cachedUpdateInfo: AppUpdateInfo? = null
    private var listenerRegistered = false

    private val installStateListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = state.totalBytesToDownload()
                val progress = if (total > 0L) {
                    (state.bytesDownloaded().toFloat() / total.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                _uiState.value = _uiState.value.copy(
                    isDownloading = true,
                    downloadProgress = progress,
                    isUpdateDownloaded = false
                )
            }
            InstallStatus.DOWNLOADED -> {
                _uiState.value = _uiState.value.copy(
                    isDownloading = false,
                    downloadProgress = 1f,
                    isUpdateDownloaded = true
                )
            }
            InstallStatus.INSTALLED, InstallStatus.CANCELED, InstallStatus.FAILED -> {
                _uiState.value = _uiState.value.copy(
                    isDownloading = false,
                    isUpdateDownloaded = false
                )
            }
            else -> Unit
        }
    }

    fun registerListener() {
        val manager = appUpdateManager ?: return
        if (!listenerRegistered) {
            runCatching {
                manager.registerListener(installStateListener)
                listenerRegistered = true
            }
        }
    }

    fun unregisterListener() {
        val manager = appUpdateManager ?: return
        if (listenerRegistered) {
            runCatching { manager.unregisterListener(installStateListener) }
            listenerRegistered = false
        }
    }

    fun checkForUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>? = null,
        resumeImmediateIfInProgress: Boolean = true
    ) {
        val manager = appUpdateManager ?: return
        runCatching {
            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    cachedUpdateInfo = info
                    val availability = info.updateAvailability()
                    val isDownloaded = info.installStatus() == InstallStatus.DOWNLOADED
                    val isAvailable = availability == UpdateAvailability.UPDATE_AVAILABLE ||
                        availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS

                    _uiState.value = _uiState.value.copy(
                        isUpdateAvailable = isAvailable,
                        availableVersionCode = if (isAvailable) info.availableVersionCode() else null,
                        isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                        isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                        isUpdateDownloaded = isDownloaded
                    )

                    if (
                        resumeImmediateIfInProgress &&
                        launcher != null &&
                        availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS &&
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                    ) {
                        runCatching {
                            manager.startUpdateFlowForResult(
                                info,
                                launcher,
                                AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
                            )
                        }
                    }
                }
                .addOnFailureListener { error ->
                    // Expected when app is sideloaded outside Google Play Store
                    Log.d(TAG, "Play in-app update check unavailable: ${error.localizedMessage}")
                }
        }
    }

    fun startInAppUpdate(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        preferImmediate: Boolean
    ): Boolean {
        val manager = appUpdateManager ?: return false
        val info = cachedUpdateInfo ?: return false
        val updateType = when {
            preferImmediate && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> return false
        }
        return runCatching {
            manager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        }.getOrDefault(false)
    }

    fun completeFlexibleUpdate(): Boolean {
        val manager = appUpdateManager ?: return false
        return runCatching {
            manager.completeUpdate()
            true
        }.getOrDefault(false)
    }

    private companion object {
        const val TAG = "PlayUpdateController"
    }
}
