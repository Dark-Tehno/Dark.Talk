package com.example

import android.app.Application
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.call.CallManager
import com.example.call.CallNotifications
import com.example.data.local.PreferencesManager
import com.example.data.local.db.AppDatabase
import com.example.data.network.DarkTalkWebSocketManager
import com.example.data.network.NetworkClient
import com.example.data.repository.DarkTalkRepository
import com.example.push.MessageNotifications
import com.example.push.PushRegistrar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DarkTalkApplication : Application(), ImageLoaderFactory {

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var networkClient: NetworkClient
        private set

    lateinit var webSocketManager: DarkTalkWebSocketManager
        private set

    lateinit var database: AppDatabase
        private set

    lateinit var callManager: CallManager
        private set

    lateinit var repository: DarkTalkRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        preferencesManager = PreferencesManager(this)
        networkClient = NetworkClient(preferencesManager)
        webSocketManager = DarkTalkWebSocketManager(
            preferencesManager = preferencesManager,
            moshi = networkClient.moshi,
            okHttpClient = networkClient.okHttpClient
        )
        database = AppDatabase.getInstance(this)
        repository = DarkTalkRepository(
            preferencesManager = preferencesManager,
            networkClient = networkClient,
            webSocketManager = webSocketManager,
            database = database
        )

        CallNotifications.ensureChannels(this)
        MessageNotifications.ensureChannel(this, preferencesManager.userLanguage)
        callManager = CallManager(
            context = this,
            repository = repository,
            webSocketManager = webSocketManager,
            prefs = preferencesManager
        )

        // Explicitly set Coil global ImageLoader so all image requests pass the Authorization token
        val imageLoader = newImageLoader()
        Coil.setImageLoader(imageLoader)

        // Apply saved account language
        preferencesManager.applyAppLocale(preferencesManager.userLanguage)

        // If user is already logged in, connect to global chats stream
        if (preferencesManager.isLoggedIn) {
            webSocketManager.connectChatsStream()
        }

        // Push-уведомления: при каждом входе (и при запуске уже вошедшего) отдаём серверу FCM-токен устройства.
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            preferencesManager.isLoggedInFlow.collect { loggedIn ->
                if (loggedIn) PushRegistrar.sync(this@DarkTalkApplication)
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        val maxSizeBytes = preferencesManager.maxCacheSizeBytes
        return ImageLoader.Builder(this)
            .okHttpClient(networkClient.okHttpClient)
            .respectCacheHeaders(false)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("media_cache"))
                    .maxSizeBytes(maxSizeBytes)
                    .build()
            }
            .crossfade(true)
            .build()
    }

    companion object {
        lateinit var instance: DarkTalkApplication
            private set
    }
}
