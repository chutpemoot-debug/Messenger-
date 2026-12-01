package com.example.calls

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class CallForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val hasMicPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMicPermission) {
            stopSelf()
            return START_NOT_STICKY
        }

        val callId = intent?.getStringExtra(MessengerNotificationHelper.EXTRA_CALL_ID).orEmpty()
        val peerName = intent?.getStringExtra(EXTRA_PEER_NAME).orEmpty().ifBlank { "Messenger Contact" }
        val callType = intent?.getStringExtra(EXTRA_CALL_TYPE).orEmpty().ifBlank { "AUDIO" }
        val statusText = intent?.getStringExtra(EXTRA_STATUS_TEXT).orEmpty().ifBlank { "Call in progress" }

        if (callId.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = MessengerNotificationHelper.buildOngoingCallNotification(
            context = this,
            callId = callId,
            peerName = peerName,
            callType = callType,
            statusText = statusText
        )

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(
                this,
                MessengerNotificationHelper.notificationIdForCall(callId),
                notification,
                serviceType
            )
        } catch (_: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        }

        return START_NOT_STICKY
    }

    companion object {
        private const val ACTION_START = "com.example.calls.FOREGROUND_START"
        private const val ACTION_STOP = "com.example.calls.FOREGROUND_STOP"
        private const val EXTRA_PEER_NAME = "extra_peer_name"
        private const val EXTRA_CALL_TYPE = "extra_call_type"
        private const val EXTRA_STATUS_TEXT = "extra_status_text"

        fun startOrUpdate(
            context: Context,
            callId: String,
            peerName: String,
            callType: String,
            statusText: String
        ) {
            val hasMicPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicPermission) {
                MessengerNotificationHelper.showOutgoingOrOngoingNotification(
                    context = context,
                    callId = callId,
                    peerName = peerName,
                    callType = callType,
                    statusText = statusText
                )
                return
            }

            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(MessengerNotificationHelper.EXTRA_CALL_ID, callId)
                putExtra(EXTRA_PEER_NAME, peerName)
                putExtra(EXTRA_CALL_TYPE, callType)
                putExtra(EXTRA_STATUS_TEXT, statusText)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                context.stopService(intent)
            }
        }
    }
}
