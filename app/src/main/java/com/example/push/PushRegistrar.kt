package com.example.push

import android.util.Log
import com.example.DarkTalkApplication
import com.google.firebase.messaging.FirebaseMessaging

/** Получает FCM-токен устройства и отправляет его на сервер (привязывается к текущему устройству/входу). */
object PushRegistrar {
    private const val TAG = "PushRegistrar"

    /** Безопасно вызывать сколько угодно раз: без google-services.json или без Google-сервисов просто ничего не делает. */
    fun sync(app: DarkTalkApplication) {
        if (!app.preferencesManager.isLoggedIn) return
        val messaging = runCatching { FirebaseMessaging.getInstance() }.getOrNull()
        if (messaging == null) {
            Log.w(TAG, "Firebase не настроен (нет google-services.json): push отключены")
            return
        }
        messaging.token.addOnCompleteListener { task ->
            val token = task.result?.takeIf { task.isSuccessful && it.isNotBlank() }
            if (token == null) {
                Log.w(TAG, "FCM-токен не получен: ${task.exception?.message}")
                return@addOnCompleteListener
            }
            app.repository.registerPushTokenAsync(token)
        }
    }
}
