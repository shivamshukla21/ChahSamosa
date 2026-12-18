package com.chahsamosa.data

import android.content.Context
import com.chahsamosa.BuildConfig
import com.chahsamosa.data.local.ChahSamosaDatabase
import com.chahsamosa.data.local.SessionDataStore
import com.chahsamosa.data.remote.AuthHeaderInterceptor
import com.chahsamosa.data.remote.ChahApiService
import com.chahsamosa.data.remote.MutexTokenRefreshAuthenticator
import com.chahsamosa.data.remote.VendorBoardWebSocketClient
import com.chahsamosa.data.repository.ChahSamosaRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class ChahContainer private constructor(context: Context) {
    private val appContext = context.applicationContext

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    val sessionDataStore: SessionDataStore = SessionDataStore(appContext)
    val networkMonitor: NetworkStatusMonitor = NetworkStatusMonitor(appContext)
    private val database: ChahSamosaDatabase = ChahSamosaDatabase.getInstance(appContext)

    private val normalizedBaseUrl: String = run {
        val raw = BuildConfig.CHAH_API_BASE_URL.trim()
        val safe = if (raw.startsWith("https://")) raw else "https://chahsamosa-api.example.workers.dev/"
        if (safe.endsWith("/")) safe else "$safe/"
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(AuthHeaderInterceptor(sessionDataStore))
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        redactHeader("Authorization")
                        level = HttpLoggingInterceptor.Level.BODY
                    },
                )
            }
        }
        .authenticator(
            MutexTokenRefreshAuthenticator(
                baseUrl = normalizedBaseUrl,
                sessionDataStore = sessionDataStore,
                moshi = moshi,
                onSessionInvalidated = {
                    sessionDataStore.clearSession()
                    database.chahCacheDao().clearAllCachedOrders()
                    database.chahCacheDao().clearAllCachedWallets()
                    database.chahCacheDao().clearAllSnapshots()
                },
            ),
        )
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(normalizedBaseUrl)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val apiService: ChahApiService = retrofit.create(ChahApiService::class.java)
    private val wsClient: VendorBoardWebSocketClient = VendorBoardWebSocketClient(okHttpClient, normalizedBaseUrl)

    val repository: ChahSamosaRepository = ChahSamosaRepository(
        appContext = appContext,
        api = apiService,
        cacheDao = database.chahCacheDao(),
        sessionStore = sessionDataStore,
        moshi = moshi,
        webSocketClient = wsClient,
        networkMonitor = networkMonitor,
    )

    companion object {
        @Volatile
        private var instance: ChahContainer? = null

        fun getInstance(context: Context): ChahContainer =
            instance ?: synchronized(this) {
                instance ?: ChahContainer(context.applicationContext).also { instance = it }
            }
    }
}
