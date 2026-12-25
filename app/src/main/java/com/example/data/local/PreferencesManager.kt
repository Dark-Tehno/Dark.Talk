package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig
import com.example.util.isEnglishLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import java.util.UUID

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("darktalk_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SERVER_DOMAIN = "server_domain"
        private const val KEY_USE_SSL = "use_ssl"
        private const val KEY_AUTH_TOKEN = "auth_token"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USERNAME = "username"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_AVATAR = "user_avatar"
        private const val KEY_2FA_ENABLED = "2fa_enabled"
        private const val KEY_MAX_CACHE_MB = "max_cache_mb"
        private const val KEY_CUSTOM_CACHE_GB = "custom_cache_gb"
        private const val KEY_APP_THEME = "app_theme"
        private const val KEY_REACTION_EMOJIS = "reaction_emojis"
        private const val KEY_USER_LANGUAGE = "user_language"
        private const val KEY_APP_FONT = "app_font"
        private const val KEY_CUSTOM_FONT_PATH = "custom_font_path"
        private const val KEY_CHAT_WALLPAPER_PREFIX = "chat_wallpaper_"
        private const val KEY_PUSH_TOKEN_REGISTERED = "push_token_registered"
        private const val KEY_ASKED_NOTIFICATION_PERMISSION = "asked_notification_permission"
        private const val KEY_BOT_ACCESS = "bot_access_allowed"
        const val DEFAULT_THEME = "telegram"
    }

    private val _appThemeFlow = MutableStateFlow(prefs.getString(KEY_APP_THEME, DEFAULT_THEME) ?: DEFAULT_THEME)
    /** Реактивная тема – вместо опроса SharedPreferences каждые 300 мс. */
    val appThemeFlow: StateFlow<String> = _appThemeFlow

    private val _appFontFlow = MutableStateFlow(prefs.getString(KEY_APP_FONT, "default") ?: "default")
    val appFontFlow: StateFlow<String> = _appFontFlow

    private val _customFontPathFlow = MutableStateFlow(prefs.getString(KEY_CUSTOM_FONT_PATH, null))
    val customFontPathFlow: StateFlow<String?> = _customFontPathFlow

    private val _userLanguageFlow = MutableStateFlow(prefs.getString(KEY_USER_LANGUAGE, "Russian") ?: "Russian")
    val userLanguageFlow: StateFlow<String> = _userLanguageFlow

    private val _isLoggedInFlow = MutableStateFlow(!prefs.getString(KEY_AUTH_TOKEN, null).isNullOrBlank())
    val isLoggedInFlow: StateFlow<Boolean> = _isLoggedInFlow

    private val _userIdFlow = MutableStateFlow(prefs.getLong(KEY_USER_ID, -1L))
    val userIdFlow: StateFlow<Long> = _userIdFlow

    /**
     * Есть ли у аккаунта доступ к ботам (GET chat/api/bots/ -> 200, 403 -> нет).
     * Последнее известное значение хранится на диске, чтобы бот-чаты не мигали при старте,
     * пока идёт повторная проверка. При выходе из аккаунта сбрасывается.
     */
    private val _botAccessFlow = MutableStateFlow(prefs.getBoolean(KEY_BOT_ACCESS, false))
    val botAccessFlow: StateFlow<Boolean> = _botAccessFlow

    var botAccessAllowed: Boolean
        get() = _botAccessFlow.value
        set(value) {
            prefs.edit().putBoolean(KEY_BOT_ACCESS, value).apply()
            _botAccessFlow.value = value
        }

    var serverDomain: String
        get() {
            val saved = prefs.getString(KEY_SERVER_DOMAIN, null)
            return if (!saved.isNullOrBlank()) {
                saved
            } else {
                runCatching { BuildConfig.SERVER_DOMAIN }.getOrNull()?.takeIf { it.isNotBlank() } ?: "vsp210.ru"
            }
        }
        set(value) {
            val trimmed = value.trim()
            prefs.edit().putString(KEY_SERVER_DOMAIN, trimmed).apply()
            val lower = trimmed.lowercase()
            if (lower.startsWith("http://") || lower.startsWith("ws://") || lower.contains(":8000") || lower.contains(":8080") || lower.contains(":5000") || lower.contains("10.0.2.2") || lower.contains("localhost")) {
                useSsl = false
            } else if (lower.startsWith("https://") || lower.startsWith("wss://")) {
                useSsl = true
            }
        }

    var useSsl: Boolean
        get() {
            val raw = serverDomain.trim().lowercase()
            if (raw.contains(":8000") || raw.contains(":8080") || raw.contains(":5000") || raw.contains(":3000") || raw.contains("10.0.2.2") || raw.contains("localhost") || raw.contains("127.0.0.1")) {
                return false
            }
            return prefs.getBoolean(KEY_USE_SSL, true)
        }
        set(value) = prefs.edit().putBoolean(KEY_USE_SSL, value).apply()

    val httpBaseUrl: String
        get() {
            val raw = serverDomain.trim()
            val lower = raw.lowercase()

            val isLocal = lower.contains(":8000") || lower.contains(":8080") || lower.contains(":5000") || lower.contains(":3000") || lower.contains("10.0.2.2") || lower.contains("localhost") || lower.contains("127.0.0.1")

            val scheme = when {
                lower.startsWith("http://") || lower.startsWith("ws://") -> "http"
                lower.startsWith("https://") || lower.startsWith("wss://") -> "https"
                isLocal -> "http"
                useSsl -> "https"
                else -> "http"
            }

            val cleanDomain = raw
                .removePrefix("http://").removePrefix("HTTP://")
                .removePrefix("https://").removePrefix("HTTPS://")
                .removePrefix("ws://").removePrefix("WS://")
                .removePrefix("wss://").removePrefix("WSS://")
                .trim('/')
                .trim()

            val hostPort = if (cleanDomain.isNotBlank()) cleanDomain else "vsp210.ru"
            val parsed = "$scheme://$hostPort/".toHttpUrlOrNull()
            return parsed?.toString() ?: "https://vsp210.ru/"
        }

    val wsBaseUrl: String
        get() {
            val httpUrl = httpBaseUrl.toHttpUrlOrNull() ?: "https://vsp210.ru/".toHttpUrl()
            val wsScheme = if (httpUrl.scheme == "https") "wss" else "ws"
            val portSuffix = if ((httpUrl.scheme == "http" && httpUrl.port == 80) ||
                (httpUrl.scheme == "https" && httpUrl.port == 443)
            ) "" else ":${httpUrl.port}"
            return "$wsScheme://${httpUrl.host}$portSuffix"
        }

    var authToken: String?
        get() = prefs.getString(KEY_AUTH_TOKEN, null)
        set(value) {
            prefs.edit().putString(KEY_AUTH_TOKEN, value).apply()
            _isLoggedInFlow.value = !value.isNullOrBlank()
        }

    val isLoggedIn: Boolean
        get() = !authToken.isNullOrBlank()

    var deviceId: String
        get() {
            val existing = prefs.getString(KEY_DEVICE_ID, null)
            if (!existing.isNullOrBlank()) return existing
            val fromEnv = runCatching { BuildConfig.DEFAULT_DEVICE_ID }.getOrNull()?.takeIf { it.isNotBlank() }
            val newId = fromEnv ?: "android-${UUID.randomUUID().toString().take(8)}"
            prefs.edit().putString(KEY_DEVICE_ID, newId).apply()
            return newId
        }
        set(value) = prefs.edit().putString(KEY_DEVICE_ID, value).apply()

    var userId: Long
        get() = prefs.getLong(KEY_USER_ID, -1L)
        set(value) {
            prefs.edit().putLong(KEY_USER_ID, value).apply()
            _userIdFlow.value = value
        }

    var username: String?
        get() = prefs.getString(KEY_USERNAME, null)
        set(value) = prefs.edit().putString(KEY_USERNAME, value).apply()

    var userEmail: String?
        get() = prefs.getString(KEY_USER_EMAIL, null)
        set(value) = prefs.edit().putString(KEY_USER_EMAIL, value).apply()

    var userAvatar: String?
        get() = prefs.getString(KEY_USER_AVATAR, null)
        set(value) = prefs.edit().putString(KEY_USER_AVATAR, value).apply()

    var userLanguage: String
        get() = prefs.getString(KEY_USER_LANGUAGE, "Russian") ?: "Russian"
        set(value) {
            val trimmed = value.trim()
            prefs.edit().putString(KEY_USER_LANGUAGE, trimmed).apply()
            _userLanguageFlow.value = trimmed
            applyAppLocale(trimmed)
        }

    fun applyAppLocale(languageName: String?) {
        if (languageName.isNullOrBlank()) return
        val tag = if (isEnglishLanguage(languageName)) "en" else "ru"
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
    }

    /** FCM-токен, уже принятый сервером для текущего входа (сбрасывается при выходе). */
    var pushTokenRegistered: String?
        get() = prefs.getString(KEY_PUSH_TOKEN_REGISTERED, null)
        set(value) = prefs.edit().putString(KEY_PUSH_TOKEN_REGISTERED, value).apply()

    /** Системный запрос разрешения на уведомления (Android 13+) показываем один раз. */
    var askedNotificationPermission: Boolean
        get() = prefs.getBoolean(KEY_ASKED_NOTIFICATION_PERMISSION, false)
        set(value) = prefs.edit().putBoolean(KEY_ASKED_NOTIFICATION_PERMISSION, value).apply()

    var twoFactorEnabled: Boolean
        get() = prefs.getBoolean(KEY_2FA_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_2FA_ENABLED, value).apply()

    var maxCacheMb: Long
        get() = prefs.getLong(KEY_MAX_CACHE_MB, 4096L)
        set(value) = prefs.edit().putLong(KEY_MAX_CACHE_MB, value).apply()

    var customCacheGb: String
        get() = prefs.getString(KEY_CUSTOM_CACHE_GB, "4") ?: "4"
        set(value) = prefs.edit().putString(KEY_CUSTOM_CACHE_GB, value.trim()).apply()

    var appTheme: String
        get() = prefs.getString(KEY_APP_THEME, DEFAULT_THEME) ?: DEFAULT_THEME
        set(value) {
            val v = value.trim()
            prefs.edit().putString(KEY_APP_THEME, v).apply()
            _appThemeFlow.value = v
        }

    var customReactionEmojis: String
        get() = prefs.getString(KEY_REACTION_EMOJIS, "❤️,🔥,👍,😂,😮,👏") ?: "❤️,🔥,👍,😂,😮,👏"
        set(value) = prefs.edit().putString(KEY_REACTION_EMOJIS, value.trim()).apply()

    var appFont: String
        get() = prefs.getString(KEY_APP_FONT, "default") ?: "default"
        set(value) {
            val v = value.trim()
            prefs.edit().putString(KEY_APP_FONT, v).apply()
            _appFontFlow.value = v
        }

    var customFontPath: String?
        get() = prefs.getString(KEY_CUSTOM_FONT_PATH, null)
        set(value) {
            prefs.edit().putString(KEY_CUSTOM_FONT_PATH, value).apply()
            _customFontPathFlow.value = value
        }

    fun getChatWallpaper(chatId: Long): String? {
        return prefs.getString(KEY_CHAT_WALLPAPER_PREFIX + chatId, null)
    }

    fun setChatWallpaper(chatId: Long, path: String?) {
        if (path.isNullOrBlank()) {
            prefs.edit().remove(KEY_CHAT_WALLPAPER_PREFIX + chatId).apply()
        } else {
            prefs.edit().putString(KEY_CHAT_WALLPAPER_PREFIX + chatId, path).apply()
        }
    }

    val maxCacheSizeBytes: Long
        get() {
            val mb = maxCacheMb
            return if (mb <= 0L || mb >= 50000L) Long.MAX_VALUE else mb * 1024L * 1024L
        }

    fun clearAuth() {
        prefs.edit()
            .remove(KEY_AUTH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USERNAME)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_AVATAR)
            .remove(KEY_2FA_ENABLED)
            .remove(KEY_PUSH_TOKEN_REGISTERED)
            .remove(KEY_BOT_ACCESS)
            .apply()
        _botAccessFlow.value = false
        _isLoggedInFlow.value = false
        _userIdFlow.value = -1L
    }
}
