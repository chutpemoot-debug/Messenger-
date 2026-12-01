package com.example.calls

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ImageCompression
import java.util.concurrent.ConcurrentHashMap

object MessengerNotificationHelper {
    const val CHANNEL_CALLS_INCOMING = "messenger_calls_incoming_v1"
    const val CHANNEL_CALLS_ONGOING = "messenger_calls_ongoing_v1"
    const val CHANNEL_MESSAGES = "messenger_messages_v1"

    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALL_ACTION = "extra_call_action"
    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
    const val KEY_TEXT_REPLY = "key_text_reply"

    const val CALL_ACTION_ANSWER = "ANSWER"
    const val CALL_ACTION_OPEN = "OPEN"

    const val ACTION_DECLINE_CALL = "com.example.calls.ACTION_DECLINE_CALL"
    const val ACTION_HANGUP_CALL = "com.example.calls.ACTION_HANGUP_CALL"
    const val ACTION_REPLY_MESSAGE = "com.example.calls.ACTION_REPLY_MESSAGE"
    const val ACTION_MARK_READ = "com.example.calls.ACTION_MARK_READ"

    private const val MESSENGER_BLUE_COLOR = 0xFF0084FF.toInt()
    private const val MESSENGER_PURPLE_COLOR = 0xFFA033FF.toInt()

    private data class MessageBubbleEntry(
        val senderName: String,
        val senderAvatarBase64: String?,
        val text: String,
        val timestampMs: Long
    )

    private val recentMessagesByConv = ConcurrentHashMap<String, MutableList<MessageBubbleEntry>>()

    fun notificationIdForCall(callId: String): Int {
        return 40_000 + (callId.hashCode() and 0x0FFF_FFFF) % 10_000
    }

    fun notificationIdForConversation(conversationId: String): Int {
        return 60_000 + (conversationId.hashCode() and 0x0FFF_FFFF) % 10_000
    }

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        if (manager.getNotificationChannel(CHANNEL_CALLS_INCOMING) == null) {
            val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val incomingChannel = NotificationChannel(
                CHANNEL_CALLS_INCOMING,
                context.getString(R.string.channel_calls_incoming_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_calls_incoming_desc)
                setSound(ringtoneUri, audioAttrs)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 400, 500)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(incomingChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_CALLS_ONGOING) == null) {
            val ongoingChannel = NotificationChannel(
                CHANNEL_CALLS_ONGOING,
                context.getString(R.string.channel_calls_ongoing_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.channel_calls_ongoing_desc)
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(ongoingChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_MESSAGES) == null) {
            val msgSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val msgAudioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.channel_messages_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.channel_messages_desc)
                setSound(msgSound, msgAudioAttrs)
                enableLights(true)
                lightColor = MESSENGER_BLUE_COLOR
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 180, 100, 180)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(msgChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun showIncomingMessageNotification(
        context: Context,
        conversationId: String,
        selfName: String,
        senderName: String,
        senderAvatarBase64: String?,
        messageText: String,
        timestampMs: Long,
        isGroupChat: Boolean,
        groupTitle: String?
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val cleanSenderName = senderName.ifBlank { "Messenger Friend" }
        val cleanText = messageText.ifBlank { "Sent a message" }

        val entries = recentMessagesByConv.getOrPut(conversationId) { mutableListOf() }
        synchronized(entries) {
            entries.add(
                MessageBubbleEntry(
                    senderName = cleanSenderName,
                    senderAvatarBase64 = senderAvatarBase64,
                    text = cleanText,
                    timestampMs = timestampMs
                )
            )
            while (entries.size > 4) {
                entries.removeAt(0)
            }
        }

        val avatarBitmap = buildCircularAvatarBitmap(cleanSenderName, senderAvatarBase64)
        val senderIcon = IconCompat.createWithBitmap(avatarBitmap)

        val mePerson = Person.Builder()
            .setName(selfName.ifBlank { "Me" })
            .build()

        val messagingStyle = NotificationCompat.MessagingStyle(mePerson)
        if (isGroupChat && !groupTitle.isNullOrBlank()) {
            messagingStyle.isGroupConversation = true
            messagingStyle.conversationTitle = groupTitle
        }

        synchronized(entries) {
            entries.forEach { entry ->
                val entryAvatar = if (entry.senderName == cleanSenderName) {
                    senderIcon
                } else {
                    IconCompat.createWithBitmap(
                        buildCircularAvatarBitmap(entry.senderName, entry.senderAvatarBase64)
                    )
                }
                val senderPerson = Person.Builder()
                    .setName(entry.senderName)
                    .setIcon(entryAvatar)
                    .setImportant(true)
                    .build()
                messagingStyle.addMessage(entry.text, entry.timestampMs, senderPerson)
            }
        }

        val notifId = notificationIdForConversation(conversationId)

        val openIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Reply to $cleanSenderName...")
            .build()

        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 1,
            Intent(context, MessageReplyReceiver::class.java).apply {
                action = ACTION_REPLY_MESSAGE
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

        val replyAction = NotificationCompat.Action.Builder(
            R.mipmap.ic_launcher,
            context.getString(R.string.message_action_reply),
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val markReadPendingIntent = PendingIntent.getBroadcast(
            context,
            notifId + 2,
            Intent(context, MessageReplyReceiver::class.java).apply {
                action = ACTION_MARK_READ
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markReadAction = NotificationCompat.Action.Builder(
            R.mipmap.ic_launcher,
            context.getString(R.string.message_action_mark_read),
            markReadPendingIntent
        ).build()

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setLargeIcon(avatarBitmap)
            .setColor(MESSENGER_BLUE_COLOR)
            .setContentTitle(cleanSenderName)
            .setContentText(cleanText)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOnlyAlertOnce(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setWhen(timestampMs)
            .setShowWhen(true)
            .setContentIntent(openIntent)
            .setStyle(messagingStyle)
            .addAction(replyAction)
            .addAction(markReadAction)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    fun cancelMessageNotification(context: Context, conversationId: String) {
        recentMessagesByConv.remove(conversationId)
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdForConversation(conversationId))
        }
    }

    private fun buildCircularAvatarBitmap(name: String, avatarBase64: String?): Bitmap {
        val sizePx = 128
        val decoded = avatarBase64?.takeIf { it.isNotBlank() }?.let {
            runCatching { ImageCompression.decodeBase64Bitmap(it) }.getOrNull()
        }

        val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        if (decoded != null) {
            val minSide = minOf(decoded.width, decoded.height)
            val srcLeft = (decoded.width - minSide) / 2
            val srcTop = (decoded.height - minSide) / 2
            val srcRect = Rect(srcLeft, srcTop, srcLeft + minSide, srcTop + minSide)
            val dstRect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())

            canvas.drawOval(dstRect, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(decoded, srcRect, dstRect, paint)
            paint.xfermode = null

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 5f
                shader = LinearGradient(
                    0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                    MESSENGER_BLUE_COLOR, MESSENGER_PURPLE_COLOR, Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(RectF(2.5f, 2.5f, sizePx - 2.5f, sizePx - 2.5f), ringPaint)
            return output
        }

        paint.shader = LinearGradient(
            0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
            MESSENGER_BLUE_COLOR, MESSENGER_PURPLE_COLOR, Shader.TileMode.CLAMP
        )
        canvas.drawCircle(sizePx / 2f, sizePx / 2f, sizePx / 2f, paint)

        val initials = name.trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "M" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val textY = sizePx / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(initials, sizePx / 2f, textY, textPaint)
        return output
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        callType: String
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val callerPerson = Person.Builder()
            .setName(callerName.ifBlank { "Messenger Contact" })
            .setImportant(true)
            .build()

        val openIntent = buildActivityIntent(context, callId, CALL_ACTION_OPEN)
        val answerIntent = buildActivityIntent(context, callId, CALL_ACTION_ANSWER)
        val declineIntent = buildBroadcastIntent(context, ACTION_DECLINE_CALL, callId)

        val callSubtitle = if (callType == "VIDEO") {
            "Incoming Messenger video call"
        } else {
            "Incoming Messenger voice call"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS_INCOMING)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle(callerName.ifBlank { "Messenger Contact" })
            .setContentText(callSubtitle)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openIntent)
            .setFullScreenIntent(openIntent, true)
            .addPerson(callerPerson)
            .setStyle(
                NotificationCompat.CallStyle.forIncomingCall(
                    callerPerson,
                    declineIntent,
                    answerIntent
                ).setIsVideo(callType == "VIDEO")
            )
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForCall(callId), notification)
        }
    }

    fun buildOngoingCallNotification(
        context: Context,
        callId: String,
        peerName: String,
        callType: String,
        statusText: String
    ): Notification {
        ensureChannels(context)
        val peerPerson = Person.Builder()
            .setName(peerName.ifBlank { "Messenger Contact" })
            .setImportant(true)
            .build()

        val openIntent = buildActivityIntent(context, callId, CALL_ACTION_OPEN)
        val hangupIntent = buildBroadcastIntent(context, ACTION_HANGUP_CALL, callId)

        return NotificationCompat.Builder(context, CHANNEL_CALLS_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle(peerName.ifBlank { "Messenger Contact" })
            .setContentText(statusText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .addPerson(peerPerson)
            .setStyle(
                NotificationCompat.CallStyle.forOngoingCall(
                    peerPerson,
                    hangupIntent
                ).setIsVideo(callType == "VIDEO")
            )
            .build()
    }

    fun showOutgoingOrOngoingNotification(
        context: Context,
        callId: String,
        peerName: String,
        callType: String,
        statusText: String
    ) {
        if (!hasNotificationPermission(context)) return
        val notification = buildOngoingCallNotification(
            context = context,
            callId = callId,
            peerName = peerName,
            callType = callType,
            statusText = statusText
        )
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForCall(callId), notification)
        }
    }

    fun showCallEndedNotification(
        context: Context,
        callId: String,
        peerName: String,
        summaryText: String
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return
        val openIntent = PendingIntent.getActivity(
            context,
            notificationIdForCall(callId) + 3,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_CALLS_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_message)
            .setContentTitle(peerName.ifBlank { "Messenger Call" })
            .setContentText(summaryText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setOngoing(false)
            .setContentIntent(openIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForCall(callId) + 50_000, notification)
        }
    }

    fun cancelCallNotification(context: Context, callId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationIdForCall(callId))
        }
    }

    private fun buildActivityIntent(
        context: Context,
        callId: String,
        callAction: String
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALL_ACTION, callAction)
        }
        val reqCode = notificationIdForCall(callId) + if (callAction == CALL_ACTION_ANSWER) 1 else 0
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildBroadcastIntent(
        context: Context,
        action: String,
        callId: String
    ): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_CALL_ID, callId)
        }
        val reqCode = notificationIdForCall(callId) + if (action == ACTION_DECLINE_CALL) 2 else 3
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
