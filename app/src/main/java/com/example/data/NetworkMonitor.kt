package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class NetworkStatus {
    CONNECTED,
    SLOW,
    OFFLINE
}

private const val SLOW_DOWNSTREAM_KBPS_THRESHOLD = 450
private const val SLOW_UPSTREAM_KBPS_THRESHOLD = 150
private const val SLOW_PING_RTT_MS_THRESHOLD = 1500L
private const val PING_TIMEOUT_MS = 2500
private const val PING_INTERVAL_MS = 10_000L

@Composable
fun rememberNetworkStatus(): State<NetworkStatus> {
    val context = LocalContext.current.applicationContext
    val lifecycleOwner = LocalLifecycleOwner.current
    val connectivityManager = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    val statusFlow = remember(connectivityManager) {
        MutableStateFlow(evaluateBasicNetworkStatus(connectivityManager))
    }
    val probeRequests = remember {
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    }

    DisposableEffect(connectivityManager) {
        if (connectivityManager == null) {
            statusFlow.value = NetworkStatus.OFFLINE
            return@DisposableEffect onDispose {}
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                statusFlow.value = evaluateBasicNetworkStatus(connectivityManager)
                probeRequests.tryEmit(Unit)
            }

            override fun onLost(network: Network) {
                statusFlow.value = evaluateBasicNetworkStatus(connectivityManager)
                probeRequests.tryEmit(Unit)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                statusFlow.value = evaluateCapabilities(networkCapabilities)
                probeRequests.tryEmit(Unit)
            }

            override fun onUnavailable() {
                statusFlow.value = NetworkStatus.OFFLINE
                probeRequests.tryEmit(Unit)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
        }

        onDispose {
            runCatching {
                connectivityManager.unregisterNetworkCallback(callback)
            }
        }
    }

    LaunchedEffect(connectivityManager, probeRequests) {
        probeRequests.collectLatest {
            delay(250L)
            updateNetworkStatus(connectivityManager, statusFlow)
        }
    }

    LaunchedEffect(connectivityManager, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                updateNetworkStatus(connectivityManager, statusFlow)
                delay(PING_INTERVAL_MS)
            }
        }
    }

    return statusFlow.collectAsStateWithLifecycle()
}

private suspend fun updateNetworkStatus(
    connectivityManager: ConnectivityManager?,
    statusFlow: MutableStateFlow<NetworkStatus>
) {
    val baseStatus = evaluateBasicNetworkStatus(connectivityManager)
    if (baseStatus == NetworkStatus.OFFLINE) {
        statusFlow.value = NetworkStatus.OFFLINE
    } else {
        val probeResult = measureInternetReachability()
        statusFlow.value = when {
            probeResult == NetworkStatus.OFFLINE -> NetworkStatus.OFFLINE
            baseStatus == NetworkStatus.SLOW || probeResult == NetworkStatus.SLOW -> NetworkStatus.SLOW
            else -> NetworkStatus.CONNECTED
        }
    }
}

private fun evaluateBasicNetworkStatus(connectivityManager: ConnectivityManager?): NetworkStatus {
    val cm = connectivityManager ?: return NetworkStatus.OFFLINE
    val active = cm.activeNetwork ?: return NetworkStatus.OFFLINE
    val caps = cm.getNetworkCapabilities(active) ?: return NetworkStatus.OFFLINE
    return evaluateCapabilities(caps)
}

private fun evaluateCapabilities(caps: NetworkCapabilities): NetworkStatus {
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    if (!hasInternet) return NetworkStatus.OFFLINE

    val downKbps = caps.linkDownstreamBandwidthKbps
    val upKbps = caps.linkUpstreamBandwidthKbps
    val isSlowBandwidth = (downKbps in 1..SLOW_DOWNSTREAM_KBPS_THRESHOLD) ||
        (upKbps in 1..SLOW_UPSTREAM_KBPS_THRESHOLD)

    return if (isSlowBandwidth) NetworkStatus.SLOW else NetworkStatus.CONNECTED
}

private suspend fun measureInternetReachability(): NetworkStatus = withContext(Dispatchers.IO) {
    var connection: HttpURLConnection? = null
    try {
        val startMs = SystemClock.elapsedRealtime()
        val url = URL("https://clients3.google.com/generate_204")
        connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = PING_TIMEOUT_MS
            readTimeout = PING_TIMEOUT_MS
            useCaches = false
            instanceFollowRedirects = false
        }
        val code = connection.responseCode
        val elapsedMs = SystemClock.elapsedRealtime() - startMs
        when {
            code !in 200..399 -> NetworkStatus.OFFLINE
            elapsedMs > SLOW_PING_RTT_MS_THRESHOLD -> NetworkStatus.SLOW
            else -> NetworkStatus.CONNECTED
        }
    } catch (_: Throwable) {
        NetworkStatus.OFFLINE
    } finally {
        runCatching { connection?.disconnect() }
    }
}
