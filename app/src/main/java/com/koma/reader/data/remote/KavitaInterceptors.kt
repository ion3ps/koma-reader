package com.koma.reader.data.remote

import com.koma.reader.data.local.AuthStore
import com.koma.reader.data.model.RefreshTokenRequest
import com.koma.reader.data.model.RefreshTokenResponse
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BaseUrlInterceptor @Inject constructor(
    private val authStore: AuthStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val serverUrl = authStore.currentSession.serverUrl
        val targetBase = serverUrl.toHttpUrlOrNull() ?: return chain.proceed(original)

        val newUrlBuilder = original.url.newBuilder()
            .scheme(targetBase.scheme)
            .host(targetBase.host)
            .port(targetBase.port)

        if (targetBase.encodedPath != "/" && targetBase.encodedPath.isNotEmpty()) {
            val prefix = targetBase.encodedPath.trimEnd('/')
            val currentPath = original.url.encodedPath
            if (!currentPath.startsWith(prefix)) {
                newUrlBuilder.encodedPath(prefix + currentPath)
            }
        }

        val updated = original.newBuilder().url(newUrlBuilder.build()).build()
        return chain.proceed(updated)
    }
}

@Singleton
class AuthInterceptor @Inject constructor(
    private val authStore: AuthStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath
        if (path.endsWith("/api/Account/login") || path.endsWith("/api/Account/refresh-token")) {
            return chain.proceed(request)
        }
        val token = authStore.currentSession.token
        val authed = if (token.isNotBlank()) {
            request.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            request
        }
        return chain.proceed(authed)
    }
}

class TokenAuthenticator(
    private val authStore: AuthStore,
    private val refreshClient: OkHttpClient,
    private val json: Json
) : Authenticator {

    private val lock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.request.url.encodedPath.endsWith("/api/Account/login") ||
            response.request.url.encodedPath.endsWith("/api/Account/refresh-token")
        ) {
            return null
        }

        if (responseCount(response) >= 2) {
            return null
        }

        synchronized(lock) {
            val session = authStore.currentSession
            if (session.token.isBlank() || session.refreshToken.isBlank() || session.serverUrl.isBlank()) {
                return null
            }

            val requestToken = response.request.header("Authorization")?.removePrefix("Bearer ")
            if (requestToken != null && requestToken != session.token) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer ${session.token}")
                    .build()
            }

            val refreshUrl = "${session.serverUrl.trimEnd('/')}/api/Account/refresh-token"
            val payload = json.encodeToString(
                RefreshTokenRequest.serializer(),
                RefreshTokenRequest(token = session.token, refreshToken = session.refreshToken)
            )
            val refreshRequest = Request.Builder()
                .url(refreshUrl)
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            val refreshResponse = runCatching { refreshClient.newCall(refreshRequest).execute() }.getOrNull()
                ?: return null

            refreshResponse.use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string().orEmpty()
                val parsed = runCatching {
                    json.decodeFromString(RefreshTokenResponse.serializer(), body)
                }.getOrNull() ?: return null

                if (parsed.token.isBlank()) return null

                val updatedRefresh = parsed.refreshToken.ifBlank { session.refreshToken }
                authStore.updateTokens(parsed.token, updatedRefresh)

                return response.request.newBuilder()
                    .header("Authorization", "Bearer ${parsed.token}")
                    .build()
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
