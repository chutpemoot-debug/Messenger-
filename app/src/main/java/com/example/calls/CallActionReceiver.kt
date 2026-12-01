package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.MessengerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CallActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(MessengerNotificationHelper.EXTRA_CALL_ID) ?: return
        val action = intent.action ?: return
        if (
            action != MessengerNotificationHelper.ACTION_DECLINE_CALL &&
            action != MessengerNotificationHelper.ACTION_HANGUP_CALL
        ) {
            return
        }

        MessengerNotificationHelper.cancelCallNotification(context, callId)
        CallForegroundService.stop(context)

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = MessengerRepository(appContext)
                if (action == MessengerNotificationHelper.ACTION_DECLINE_CALL) {
                    repo.declineCall(callId)
                } else {
                    repo.endCall(callId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
