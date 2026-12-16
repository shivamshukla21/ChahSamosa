package com.chahsamosa.data.remote

import com.chahsamosa.data.local.SessionDataStore
import com.squareup.moshi.Moshi
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route

class AuthHeaderInterceptor(
    private val sessionDataStore: SessionDataStore,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val token = runBlocking { sessionDataStore.getAccessToken() }
        val builder = chain.request().newBuilder()
            .header("X-Correlation-Id", UUID.randomUUID().toString())
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        return chain.proceed(builder.build())
    }
}

/**
 * OkHttp Authenticator protected by a Kotlin Mutex so concurrent 401 responses
 * perform exactly ONE silent Refresh Token Rotation request, preventing false
 * Refresh Token Reuse Detection lockouts on flaky mobile networks.
 */
class MutexTokenRefreshAuthenticator(
    private val baseUrl: String,
    private val sessionDataStore: SessionDataStore,
    private val moshi: Moshi,
    private val onSessionInvalidated: suspend () -> Unit,
) : Authenticator {

    private val refreshMutex = Mutex()
    private val bareClient = OkHttpClient.Builder().build()

    override fun authenticate(route: Route?, response: Response): Request? {
        val path = response.request.url.encodedPath
        if (
            path.endsWith("/api/v1/auth/google") ||
            path.endsWith("/api/v1/auth/refresh") ||
            path.contains("/api/v1/auth/otp/")
        ) {
            return null
        }
        if (responseCount(response) >= 2) return null
        val failedAuthHeader = response.request.header("Authorization")

        return runBlocking {
            refreshMutex.withLock {
                val latestAccess = sessionDataStore.getAccessToken()
                // Another coroutine already rotated the token while we waited on the Mutex
                if (!latestAccess.isNullOrBlank() && "Bearer $latestAccess" != failedAuthHeader) {
                    return@withLock response.request.newBuilder()
                        .header("Authorization", "Bearer $latestAccess")
                        .build()
                }

                val refreshToken = sessionDataStore.getRefreshToken()
                if (refreshToken.isNullOrBlank()) {
                    onSessionInvalidated()
                    return@withLock null
                }

                val reqAdapter = moshi.adapter(RefreshRequestDto::class.java)
                val respAdapter = moshi.adapter(AuthSessionResponseDto::class.java)
                val body = reqAdapter.toJson(RefreshRequestDto(refreshToken))
                    .toRequestBody("application/json".toMediaType())

                val refreshRequest = Request.Builder()
                    .url("${baseUrl.trimEnd('/')}/api/v1/auth/refresh")
                    .post(body)
                    .build()

                val refreshResp = runCatching { bareClient.newCall(refreshRequest).execute() }.getOrNull()
                if (refreshResp != null && refreshResp.isSuccessful) {
                    val parsed = refreshResp.body?.string()?.let { respAdapter.fromJson(it) }
                    refreshResp.close()
                    if (parsed != null) {
                        sessionDataStore.updateRotatedTokens(parsed.accessToken, parsed.refreshToken)
                        return@withLock response.request.newBuilder()
                            .header("Authorization", "Bearer ${parsed.accessToken}")
                            .build()
                    }
                } else {
                    refreshResp?.close()
                }

                onSessionInvalidated()
                null
            }
        }
    }

    private fun responseCount(response: Response): Int {
        var count = 1
        var prior = response.priorResponse
        while (prior != null) {
            count++
            prior = prior.priorResponse
        }
        return count
    }
}
