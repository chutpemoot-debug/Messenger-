package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.calls.MessengerNotificationHelper
import com.example.ui.MessengerApp

class MainActivity : ComponentActivity() {
    private var incomingProfileUrl by mutableStateOf<String?>(null)
    private var incomingCallNotification by mutableStateOf<Pair<String, String>?>(null)
    private var incomingConversationId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingProfileUrl = extractProfileDeepLink(intent)
        incomingCallNotification = extractCallAction(intent)
        incomingConversationId = extractConversationId(intent)
        setContent {
            MessengerApp(
                incomingProfileUrl = incomingProfileUrl,
                onConsumeIncomingProfileUrl = { incomingProfileUrl = null },
                incomingCallNotification = incomingCallNotification,
                onConsumeIncomingCallNotification = { incomingCallNotification = null },
                incomingConversationId = incomingConversationId,
                onConsumeIncomingConversationId = { incomingConversationId = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractProfileDeepLink(intent)?.let { incomingProfileUrl = it }
        extractCallAction(intent)?.let { incomingCallNotification = it }
        extractConversationId(intent)?.let { incomingConversationId = it }
    }

    private fun extractProfileDeepLink(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_VIEW) return null
        return intent.dataString?.takeIf { it.isNotBlank() }
    }

    private fun extractCallAction(intent: Intent?): Pair<String, String>? {
        val callId = intent?.getStringExtra(MessengerNotificationHelper.EXTRA_CALL_ID)
            ?.takeIf { it.isNotBlank() } ?: return null
        val action = intent.getStringExtra(MessengerNotificationHelper.EXTRA_CALL_ACTION)
            ?.takeIf { it.isNotBlank() } ?: MessengerNotificationHelper.CALL_ACTION_OPEN
        return callId to action
    }

    private fun extractConversationId(intent: Intent?): String? {
        return intent?.getStringExtra(MessengerNotificationHelper.EXTRA_CONVERSATION_ID)
            ?.takeIf { it.isNotBlank() }
    }
}
