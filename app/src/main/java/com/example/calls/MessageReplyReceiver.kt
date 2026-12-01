package com.example.calls

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.data.MessengerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MessageReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val conversationId = intent.getStringExtra(MessengerNotificationHelper.EXTRA_CONVERSATION_ID)
            ?.takeIf { it.isNotBlank() } ?: return
        val action = intent.action ?: return
        if (
            action != MessengerNotificationHelper.ACTION_REPLY_MESSAGE &&
            action != MessengerNotificationHelper.ACTION_MARK_READ
        ) {
            return
        }

        val replyText = if (action == MessengerNotificationHelper.ACTION_REPLY_MESSAGE) {
            RemoteInput.getResultsFromIntent(intent)
                ?.getCharSequence(MessengerNotificationHelper.KEY_TEXT_REPLY)
                ?.toString()
                ?.trim()
        } else {
            null
        }

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = MessengerRepository(appContext)
                if (action == MessengerNotificationHelper.ACTION_REPLY_MESSAGE && !replyText.isNullOrBlank()) {
                    repo.handleNotificationReply(conversationId, replyText)
                    MessengerNotificationHelper.cancelMessageNotification(appContext, conversationId)
                } else if (action == MessengerNotificationHelper.ACTION_MARK_READ) {
                    repo.handleNotificationMarkRead(conversationId)
                    MessengerNotificationHelper.cancelMessageNotification(appContext, conversationId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
