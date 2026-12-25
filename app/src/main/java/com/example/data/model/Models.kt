package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class User(
    @Json(name = "id") val id: Long,
    @Json(name = "username") val username: String,
    @Json(name = "email") val email: String? = null,
    @Json(name = "avatar") val avatar: String? = null,
    @Json(name = "info") val info: String? = null,
    @Json(name = "date_of_birth") val dateOfBirth: String? = null,
    @Json(name = "language") val language: String? = null,
    @Json(name = "is_online") val isOnline: Boolean? = null,
    @Json(name = "last_online") val lastOnline: String? = null,
    @Json(name = "email_confirmed") val emailConfirmed: Boolean? = null,
    @Json(name = "two_factor_enabled") val twoFactorEnabled: Boolean? = null,
    @Json(name = "date_joined") val dateJoined: String? = null
)

@JsonClass(generateAdapter = true)
data class Device(
    @Json(name = "id") val id: String? = null,
    @Json(name = "device_id") val deviceId: String,
    @Json(name = "name") val name: String? = null,
    @Json(name = "device_type") val deviceType: String? = null,
    @Json(name = "trusted") val trusted: Boolean? = null,
    @Json(name = "blocked") val blocked: Boolean? = null,
    @Json(name = "last_seen") val lastSeen: String? = null,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "token") val token: String? = null,
    @Json(name = "user") val user: User? = null,
    @Json(name = "device") val device: Device? = null,
    @Json(name = "challenge_id") val challengeId: String? = null,
    @Json(name = "expires_at") val expiresAt: String? = null,
    @Json(name = "detail") val detail: String? = null
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "username") val username: String? = null,
    @Json(name = "language") val language: String = "Russian",
    @Json(name = "date_of_birth") val dateOfBirth: String? = null,
    @Json(name = "device_id") val deviceId: String? = null
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    @Json(name = "username") val username: String,
    @Json(name = "password") val password: String,
    @Json(name = "device_id") val deviceId: String? = null
)

@JsonClass(generateAdapter = true)
data class TwoFactorVerifyRequest(
    @Json(name = "challenge_id") val challengeId: String,
    @Json(name = "code") val code: String,
    @Json(name = "device_id") val deviceId: String? = null
)

@JsonClass(generateAdapter = true)
data class TwoFactorResendRequest(
    @Json(name = "challenge_id") val challengeId: String
)

@JsonClass(generateAdapter = true)
data class TwoFactorStateResponse(
    @Json(name = "two_factor_enabled") val twoFactorEnabled: Boolean
)

@JsonClass(generateAdapter = true)
data class TwoFactorToggleRequest(
    @Json(name = "enabled") val enabled: Boolean
)

@JsonClass(generateAdapter = true)
data class LogoutRequest(
    @Json(name = "device_id") val deviceId: String
)

@JsonClass(generateAdapter = true)
data class PushTokenRequest(
    @Json(name = "fcm_token") val fcmToken: String
)

@JsonClass(generateAdapter = true)
data class ProfileResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "user") val user: User
)

@JsonClass(generateAdapter = true)
data class DevicesListResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "devices") val devices: List<Device> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LoginHistoryItem(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "device") val device: String? = null,
    @Json(name = "ip") val ip: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "city") val city: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "reason") val reason: String? = null,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class LoginHistoryResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "login_history") val loginHistory: List<LoginHistoryItem> = emptyList()
)

/** Публичная карточка бота (chat.bot, message.sender_bot, элементы users/search `bots`). */
@JsonClass(generateAdapter = true)
data class Bot(
    /** Внутренний id бота: используется в /bots/{pk}/webapp/launch/, /chats/{id}/bots/{pk}/ и в bot_read_by. */
    @Json(name = "id") val id: Long,
    /** Публичный идентификатор вида `helperbot`: по нему бота запускают и добавляют в группы. */
    @Json(name = "bot_id") val botId: String,
    @Json(name = "name") val name: String,
    @Json(name = "type") val type: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "avatar") val avatar: String? = null,
    @Json(name = "web_app_url") val webAppUrl: String? = null
)

/** Бот прочитал сообщение (message.bot_read_by). */
@JsonClass(generateAdapter = true)
data class BotMessageRead(
    @Json(name = "bot_id") val botId: Long,
    @Json(name = "read_at") val readAt: String? = null
)

@JsonClass(generateAdapter = true)
data class ChatParticipant(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "user") val user: User? = null,
    @Json(name = "role") val role: String? = null, // "admin" or "member"
    @Json(name = "is_muted") val isMuted: Boolean? = null,
    @Json(name = "left_at") val leftAt: String? = null
)

@JsonClass(generateAdapter = true)
data class Chat(
    @Json(name = "id") val id: Long,
    @Json(name = "chat_type") val chatType: String, // "direct", "group" or "bot"
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null,
    @Json(name = "avatar") val avatar: String? = null,
    /** Только для chat_type == "bot": карточка бота (собеседник — сам бот, а не участник). */
    @Json(name = "bot") val bot: Bot? = null,
    /** Только для групп: боты, добавленные в группу. */
    @Json(name = "bots") val bots: List<Bot>? = null,
    @Json(name = "created_by") val createdBy: User? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    @Json(name = "unread_count") val unreadCount: Int = 0,
    @Json(name = "participants") val participants: List<ChatParticipant> = emptyList(),
    @Json(name = "last_message_id") val lastMessageId: Long? = null,
    @Json(name = "last_message") val lastMessage: Message? = null
)

@JsonClass(generateAdapter = true)
data class ChatsListResponse(
    @Json(name = "chats") val chats: List<Chat> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateChatResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "chat_id") val chatId: Long
)

@JsonClass(generateAdapter = true)
data class CreateDirectChatRequest(
    @Json(name = "chat_type") val chatType: String = "direct",
    @Json(name = "participant_name") val participantName: String
)

@JsonClass(generateAdapter = true)
data class CreateGroupChatRequest(
    @Json(name = "chat_type") val chatType: String = "group",
    @Json(name = "participant_names") val participantNames: String,
    @Json(name = "title") val title: String? = null,
    @Json(name = "description") val description: String? = null
)

@JsonClass(generateAdapter = true)
data class MessageReaction(
    @Json(name = "id") val id: Long? = null,
    @Json(name = "user_id") val userId: Long? = null,
    @Json(name = "emoji") val emoji: String,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class Message(
    @Json(name = "id") val id: Long,
    @Json(name = "chat_id") val chatId: Long,
    @Json(name = "sender") val sender: User? = null,
    /** Автор-бот: у сообщений ботов `sender == null`, а карточка бота лежит здесь. */
    @Json(name = "sender_bot") val senderBot: Bot? = null,
    @Json(name = "reply_to") val replyTo: Long? = null,
    /** Сообщение, на которое отвечали, удалено (replyTo при этом null). */
    @Json(name = "reply_deleted") val replyDeleted: Boolean = false,
    @Json(name = "message_type") val messageType: String = "text", // "text", "image", "file", "voice_message", "system"
    @Json(name = "text") val text: String? = null,
    @Json(name = "attachment") val attachment: String? = null,
    @Json(name = "attachment_name") val attachmentName: String? = null,
    @Json(name = "attachment_size") val attachmentSize: Long? = null,
    @Json(name = "metadata") val metadata: Map<String, Any?>? = null,
    @Json(name = "is_edited") val isEdited: Boolean = false,
    @Json(name = "is_deleted") val isDeleted: Boolean = false,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    @Json(name = "reactions") val reactions: List<MessageReaction> = emptyList(),
    @Json(name = "read_by") val readBy: List<Long> = emptyList(),
    /** Боты, прочитавшие сообщение (в группах и бот-чатах). */
    @Json(name = "bot_read_by") val botReadBy: List<BotMessageRead>? = null,
    @Json(name = "client_message_id") val clientMessageId: String? = null
)

/** Имя автора сообщения: пользователь или бот. */
val Message.senderName: String?
    get() = senderBot?.name?.takeIf { it.isNotBlank() } ?: sender?.username?.takeIf { it.isNotBlank() }

/** Сообщение прочитал кто-то, кроме автора: человек или бот. */
val Message.isReadByOthers: Boolean
    get() = readBy.any { it != sender?.id } || !botReadBy.isNullOrEmpty()

@JsonClass(generateAdapter = true)
data class MessagesPageResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "chat_id") val chatId: Long? = null,
    @Json(name = "messages") val messages: List<Message> = emptyList(),
    @Json(name = "has_more") val hasMore: Boolean = false,
    @Json(name = "next_before_id") val nextBeforeId: Long? = null
)

@JsonClass(generateAdapter = true)
data class CreateMessageRequest(
    @Json(name = "chat_id") val chatId: Long,
    @Json(name = "text") val text: String,
    @Json(name = "message_type") val messageType: String = "text",
    @Json(name = "reply_to") val replyTo: Long? = null,
    @Json(name = "client_message_id") val clientMessageId: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateMessageResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "chat_id") val chatId: Long,
    @Json(name = "message_id") val messageId: Long
)

@JsonClass(generateAdapter = true)
data class EditMessageRequest(
    @Json(name = "text") val text: String
)

@JsonClass(generateAdapter = true)
data class ReadChatRequest(
    @Json(name = "last_message_id") val lastMessageId: Long? = null
)

@JsonClass(generateAdapter = true)
data class ReactionRequest(
    @Json(name = "emoji") val emoji: String
)

@JsonClass(generateAdapter = true)
data class ReactionResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "message_reaction") val messageReaction: MessageReaction? = null
)

@JsonClass(generateAdapter = true)
data class UserSearchResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "users") val users: List<User> = emptyList(),
    /** Доступные боты (приходят только если у аккаунта включён доступ к ботам). */
    @Json(name = "bots") val bots: List<Bot>? = null
)

/** POST chat/api/bots/{bot_id}/start/ */
@JsonClass(generateAdapter = true)
data class StartBotResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "chat_id") val chatId: Long,
    @Json(name = "bot") val bot: Bot? = null
)

/** POST chat/api/bots/{bot_id}/stop/ */
@JsonClass(generateAdapter = true)
data class StopBotResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "chat_id") val chatId: Long? = null
)

/** POST chat/api/bots/{bot_pk}/webapp/launch/ : одноразовый URL, открывать целиком (вместе с #fragment). */
@JsonClass(generateAdapter = true)
data class WebAppLaunchResponse(
    @Json(name = "launch_url") val launchUrl: String
)

/** POST chat/api/chats/{chat_id}/bots/ */
@JsonClass(generateAdapter = true)
data class AddBotToGroupRequest(
    @Json(name = "bot_id") val botId: String
)

@JsonClass(generateAdapter = true)
data class UpdateProfileRequest(
    @Json(name = "username") val username: String? = null,
    @Json(name = "info") val info: String? = null,
    @Json(name = "language") val language: String? = null,
    @Json(name = "date_of_birth") val dateOfBirth: String? = null,
    @Json(name = "avatar_access") val avatarAccess: String? = null
)

@JsonClass(generateAdapter = true)
data class AddParticipantsRequest(
    @Json(name = "usernames") val usernames: List<String>
)

@JsonClass(generateAdapter = true)
data class GenericStatusResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "detail") val detail: String? = null,
    @Json(name = "code") val code: String? = null
)

@JsonClass(generateAdapter = true)
data class PingResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "server_time") val serverTime: String? = null,
    @Json(name = "server_utc") val serverUtc: String? = null
)

@JsonClass(generateAdapter = true)
data class IceServerDto(
    @Json(name = "urls") val urls: List<String> = emptyList(),
    @Json(name = "username") val username: String? = null,
    @Json(name = "credential") val credential: String? = null
)

@JsonClass(generateAdapter = true)
data class IceServersResponse(
    @Json(name = "status") val status: String? = null,
    @Json(name = "ice_servers") val iceServers: List<IceServerDto> = emptyList(),
    @Json(name = "ttl") val ttl: Int? = null
)


/** GET call/api/active/?chat_id= : идёт ли групповой звонок в чате. */
@JsonClass(generateAdapter = true)
data class ActiveCallResponse(
    @Json(name = "active") val active: Boolean = false,
    @Json(name = "call_id") val callId: String? = null,
    @Json(name = "chat_id") val chatId: Long? = null,
    @Json(name = "media") val media: String? = null,
    @Json(name = "participants") val participants: List<Long> = emptyList(),
    @Json(name = "max_participants") val maxParticipants: Int? = null
)
