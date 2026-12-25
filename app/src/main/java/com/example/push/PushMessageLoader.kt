package com.example.push

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.core.graphics.drawable.toBitmap
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.transform.CircleCropTransformation
import com.example.DarkTalkApplication
import com.example.data.model.Message
import com.example.util.MediaUrlUtils
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Для уведомления: текст сообщения (из локальной базы, иначе запросом на сервер) и аватарка отправителя
 * (из кэша Coil, иначе с сервера). Всё ограничено по времени, чтобы уложиться в окно FCM (около 10 секунд):
 * не успели за 5 секунд, значит уведомление показывается без текста с сервера / с буквой вместо аватарки.
 */
object PushMessageLoader {
    private const val MESSAGE_TIMEOUT_MS = 5_000L
    private const val AVATAR_TIMEOUT_MS = 5_000L
    private const val TOTAL_BUDGET_MS = 8_000L
    private const val AVATAR_SIZE_PX = 192

    class Result(val message: Message?, val avatar: Bitmap?)

    suspend fun load(
        app: DarkTalkApplication,
        chatId: Long,
        messageId: Long,
        senderId: Long?
    ): Result = coroutineScope {
        val startedAt = SystemClock.elapsedRealtime()
        fun remaining() = (TOTAL_BUDGET_MS - (SystemClock.elapsedRealtime() - startedAt)).coerceAtLeast(0L)

        val repository = app.repository
        val cachedUrl = senderId?.let { runCatching { repository.cachedAvatarUrl(it) }.getOrNull() }

        // Сообщение и аватарка из кэша грузятся одновременно.
        val messageJob = async {
            withTimeoutOrNull(MESSAGE_TIMEOUT_MS) {
                runCatching { repository.fetchMessageForNotification(chatId, messageId) }.getOrNull()
            }
        }
        val cachedAvatarJob = cachedUrl?.let { url -> async { loadAvatar(app, url, AVATAR_TIMEOUT_MS) } }

        val message = messageJob.await()
        val freshUrl = (message?.sender?.avatar ?: message?.senderBot?.avatar)?.takeIf { it.isNotBlank() }

        val avatar = if (freshUrl != null && freshUrl != cachedUrl) {
            // Сервер говорит, что аватарка сменилась: берём новую.
            cachedAvatarJob?.cancel()
            loadAvatar(app, freshUrl, minOf(AVATAR_TIMEOUT_MS, remaining()))
        } else {
            cachedAvatarJob?.await()
        }
        Result(message, avatar)
    }

    private suspend fun loadAvatar(app: DarkTalkApplication, rawUrl: String, timeoutMs: Long): Bitmap? {
        if (timeoutMs <= 0L) return null
        val url = MediaUrlUtils.resolveUrl(rawUrl) ?: return null
        return withTimeoutOrNull(timeoutMs) {
            runCatching {
                // Тот же ImageLoader и тот же URL, что у AvatarView: сначала кэш (память, диск), потом сеть.
                val request = ImageRequest.Builder(app)
                    .data(url)
                    .size(AVATAR_SIZE_PX)
                    .allowHardware(false)
                    .transformations(CircleCropTransformation())
                    .build()
                (Coil.imageLoader(app).execute(request) as? SuccessResult)?.drawable?.toBitmap()
            }.getOrNull()
        }
    }
}
