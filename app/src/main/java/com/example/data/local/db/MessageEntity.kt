package com.example.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.Bot
import com.example.data.model.BotMessageRead
import com.example.data.model.Message
import com.example.data.model.MessageReaction
import com.example.data.model.User

@Entity(
    tableName = "messages",
    indices = [Index(value = ["chatId"]), Index(value = ["chatId", "id"])]
)
data class MessageEntity(
    @PrimaryKey val id: Long,
    val chatId: Long,
    val senderId: Long?,
    val senderUsername: String?,
    val senderAvatar: String?,
    val replyTo: Long?,
    val messageType: String,
    val text: String?,
    val attachment: String?,
    val attachmentName: String?,
    val attachmentSize: Long?,
    val isEdited: Boolean,
    val isDeleted: Boolean,
    val createdAt: String?,
    val clientMessageId: String?,
    val isRead: Boolean,
    val reactionsRaw: String? = null,
    val replyDeleted: Boolean = false,
    // Автор-бот (у таких сообщений senderId == null)
    val senderBotPk: Long? = null,
    val senderBotId: String? = null,
    val senderBotName: String? = null,
    val senderBotAvatar: String? = null,
    val senderBotDescription: String? = null,
    val senderBotWebAppUrl: String? = null,
    /** Хотя бы один бот прочитал сообщение. */
    val isBotRead: Boolean = false
) {
    fun toDomain(): Message {
        val parsedReactions = reactionsRaw?.split(";")?.filter { it.isNotBlank() }?.mapNotNull { item ->
            val parts = item.split(":")
            if (parts.size >= 2) {
                val emoji = parts[0]
                val uId = parts[1].toLongOrNull() ?: 0L
                MessageReaction(emoji = emoji, userId = uId)
            } else null
        } ?: emptyList()

        return Message(
            id = id,
            chatId = chatId,
            sender = senderId?.let {
                User(id = it, username = senderUsername ?: "user", avatar = senderAvatar)
            },
            senderBot = senderBotPk?.let {
                Bot(
                    id = it,
                    botId = senderBotId.orEmpty(),
                    name = senderBotName.orEmpty(),
                    description = senderBotDescription,
                    avatar = senderBotAvatar,
                    webAppUrl = senderBotWebAppUrl
                )
            },
            replyTo = replyTo,
            replyDeleted = replyDeleted,
            messageType = messageType,
            text = text,
            attachment = attachment,
            attachmentName = attachmentName,
            attachmentSize = attachmentSize,
            isEdited = isEdited,
            isDeleted = isDeleted,
            createdAt = createdAt,
            clientMessageId = clientMessageId,
            readBy = if (isRead) listOf(1L) else emptyList(),
            botReadBy = if (isBotRead) listOf(BotMessageRead(botId = senderBotPk ?: 0L)) else null,
            reactions = parsedReactions
        )
    }

    companion object {
        fun fromDomain(message: Message): MessageEntity {
            val reactionsString = message.reactions.joinToString(";") {
                "${it.emoji}:${it.userId ?: 0L}"
            }.takeIf { it.isNotBlank() }

            return MessageEntity(
                id = message.id,
                chatId = message.chatId,
                senderId = message.sender?.id,
                senderUsername = message.sender?.username,
                senderAvatar = message.sender?.avatar,
                replyTo = message.replyTo,
                replyDeleted = message.replyDeleted,
                messageType = message.messageType,
                text = message.text,
                attachment = message.attachment,
                attachmentName = message.attachmentName,
                attachmentSize = message.attachmentSize,
                isEdited = message.isEdited,
                isDeleted = message.isDeleted,
                createdAt = message.createdAt,
                clientMessageId = message.clientMessageId,
                isRead = message.readBy.isNotEmpty(),
                reactionsRaw = reactionsString,
                senderBotPk = message.senderBot?.id,
                senderBotId = message.senderBot?.botId,
                senderBotName = message.senderBot?.name,
                senderBotAvatar = message.senderBot?.avatar,
                senderBotDescription = message.senderBot?.description,
                senderBotWebAppUrl = message.senderBot?.webAppUrl,
                isBotRead = !message.botReadBy.isNullOrEmpty()
            )
        }
    }
}
