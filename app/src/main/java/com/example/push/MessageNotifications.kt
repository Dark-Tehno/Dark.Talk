package com.example.push

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.R
import com.example.util.isEnglishLanguage

/** Уведомления о новых сообщениях (по одному «разговору» на чат, новые сообщения дописываются в него). */
object MessageNotifications {
    const val CHANNEL_MESSAGES = "messages"
    const val ACTION_OPEN_CHAT = "com.example.push.ACTION_OPEN_CHAT"
    const val EXTRA_CHAT_ID = "chat_id"
    const val EXTRA_CHAT_TITLE = "chat_title"
    private const val ID_BASE = 10_000

    private fun notificationId(chatId: Long) = ID_BASE + (chatId % 1_000_000L).toInt()

    fun ensureChannel(context: Context, language: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val name = if (isEnglishLanguage(language)) "Messages" else "Сообщения"
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_MESSAGES, name, NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
        )
    }

    private fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openChatIntent(context: Context, chatId: Long, title: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_CHAT
            putExtra(EXTRA_CHAT_ID, chatId)
            putExtra(EXTRA_CHAT_TITLE, title)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context, notificationId(chatId), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun show(
        context: Context,
        chatId: Long,
        title: String,
        isGroup: Boolean,
        senderId: Long?,
        sender: String,
        avatar: Bitmap?,
        text: String,
        whenMs: Long,
        language: String
    ) {
        if (!canNotify(context)) return
        ensureChannel(context, language)
        val id = notificationId(chatId)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val me = Person.Builder().setName(if (isEnglishLanguage(language)) "Me" else "Я").build()
        val previous = runCatching { nm.activeNotifications.firstOrNull { it.id == id }?.notification }.getOrNull()
        val style = previous?.let { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it) }
            ?: NotificationCompat.MessagingStyle(me)
        if (isGroup) {
            style.conversationTitle = title
            style.isGroupConversation = true
        }
        val senderName = sender.ifBlank { title }
        val avatarBitmap = avatar ?: AvatarBitmaps.initials(senderName) // не успели загрузить: буква
        val senderPerson = Person.Builder()
            .setName(senderName)
            .setKey(senderId?.let { "user:$it" } ?: "name:$senderName")
            .setIcon(IconCompat.createWithBitmap(avatarBitmap))
            .build()
        style.addMessage(text, whenMs, senderPerson)

        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_message)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(style)
            .setLargeIcon(avatarBitmap)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setWhen(whenMs)
            .setAutoCancel(true)
            .setContentIntent(openChatIntent(context, chatId, title))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    /** Чат открыт: убираем его уведомление. */
    fun cancelChat(context: Context, chatId: Long) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId(chatId)) }
    }
}
