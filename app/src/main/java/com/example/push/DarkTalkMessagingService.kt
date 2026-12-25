package com.example.push

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.example.DarkTalkApplication
import com.example.call.CallPeer
import com.example.data.model.Message
import com.example.data.model.senderName
import com.example.util.isEnglishLanguage
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/**
 * Принимает push от сервера (только data-сообщения, высокий приоритет):
 *  - message       -> уведомление о новом сообщении;
 *  - call_incoming -> экран/уведомление входящего звонка (и рингтон) ещё до подключения сокета;
 *  - call_ended    -> убираем входящий звонок, если звонивший уже сбросил.
 *
 * Пока приложение открыто на экране, уведомления не показываем: события и так приходят по WebSocket.
 */
class DarkTalkMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        (application as? DarkTalkApplication)?.repository?.registerPushTokenAsync(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val app = application as? DarkTalkApplication ?: return
        if (!app.preferencesManager.isLoggedIn) return
        val data = message.data
        when (data["type"]) {
            "message" -> onChatMessage(app, data, message.sentTime)
            "call_incoming" -> onIncomingCall(app, data, message.sentTime)
            "call_ended" -> data["call_id"]?.let { app.callManager.onPushEnded(it) }
        }
    }

    private fun appInForeground(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun onChatMessage(app: DarkTalkApplication, data: Map<String, String>, sentTime: Long) {
        if (appInForeground()) return
        val chatId = data["chat_id"]?.toLongOrNull() ?: return
        val messageId = data["message_id"]?.toLongOrNull() ?: -1L
        val senderId = data["sender_id"]?.toLongOrNull()
        val isGroup = data["is_group"] == "1"
        val language = app.preferencesManager.userLanguage

        // Текст и аватарка не приходят через FCM: берём из локальной базы / кэша, иначе с сервера (не дольше ~8 с).
        // onMessageReceived выполняется не в главном потоке, блокироваться здесь можно.
        val loaded = runBlocking(Dispatchers.IO) { PushMessageLoader.load(app, chatId, messageId, senderId) }
        val message = loaded.message
        if (message?.isDeleted == true) return // удалили, пока шёл пуш
        if (appInForeground()) return // пока грузили, пользователь открыл приложение

        // у сообщений ботов sender == null, автор лежит в sender_bot
        val sender = message?.senderName ?: data["sender_name"].orEmpty()
        val title = if (isGroup) data["chat_title"].orEmpty().ifBlank { sender } else sender
        MessageNotifications.show(
            context = app,
            chatId = chatId,
            title = title.ifBlank { "Dark.Talk" },
            isGroup = isGroup,
            senderId = senderId,
            sender = sender,
            avatar = loaded.avatar,
            text = previewText(message, data["kind"].orEmpty(), data["text"].orEmpty(), language),
            whenMs = if (sentTime > 0) sentTime else System.currentTimeMillis(),
            language = language
        )
    }

    /** Текст уведомления: само сообщение; если его не удалось получить, то по типу из пуша («Фото», «Новое сообщение»). */
    private fun previewText(message: Message?, kind: String, hint: String, language: String): String {
        val en = isEnglishLanguage(language)
        val type = message?.messageType ?: kind.ifBlank { "text" }
        val body = message?.text?.trim().orEmpty()
        val fallback = hint.ifBlank { if (en) "New message" else "Новое сообщение" }
        val result = when (type) {
            "text", "system" -> body.ifBlank { fallback }
            "image" -> "📷 " + (if (en) "Photo" else "Фото") + if (body.isNotBlank()) " $body" else ""
            "voice_message" -> "🎤 " + if (en) "Voice message" else "Голосовое сообщение"
            "file" -> "📎 " + (message?.attachmentName?.takeIf { it.isNotBlank() } ?: if (en) "File" else "Файл")
            else -> fallback
        }
        return result.take(300)
    }

    private fun onIncomingCall(app: DarkTalkApplication, data: Map<String, String>, sentTime: Long) {
        val callId = data["call_id"] ?: return
        val chatId = data["chat_id"]?.toLongOrNull() ?: return
        val callerId = data["caller_id"]?.toLongOrNull() ?: return
        // Звонок мог устареть, пока push шёл (Doze): тогда не звоним.
        val age = if (sentTime > 0) System.currentTimeMillis() - sentTime else 0L
        if (age > STALE_AFTER_MS) return
        app.callManager.onPushIncoming(
            callId = callId,
            chatId = chatId,
            caller = CallPeer(callerId, data["caller_name"].orEmpty().ifBlank { "#$callerId" }),
            video = data["media"] == "video",
            group = data["is_group"] == "1",
            chatTitle = data["chat_title"].orEmpty(),
            ringMs = (RING_MS - age).coerceIn(5_000L, RING_MS)
        )
        // Процесс могли только что поднять этим push: подключаем сокет, он дошлёт полные данные звонка.
        app.webSocketManager.connectChatsStream()
    }

    private companion object {
        const val RING_MS = 45_000L
        const val STALE_AFTER_MS = 50_000L
    }
}
