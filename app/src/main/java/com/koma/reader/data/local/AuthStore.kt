package com.koma.reader.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AuthSession(
    val serverUrl: String = "",
    val username: String = "",
    val token: String = "",
    val refreshToken: String = "",
    val apiKey: String = ""
) {
    val isAuthenticated: Boolean
        get() = serverUrl.isNotBlank() && token.isNotBlank()
}

@Singleton
class AuthStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _session = MutableStateFlow(loadSession())
    val session: StateFlow<AuthSession> = _session.asStateFlow()

    val currentSession: AuthSession
        get() = _session.value

    fun saveSession(
        serverUrl: String,
        username: String,
        token: String,
        refreshToken: String,
        apiKey: String
    ) {
        val normalized = normalizeServerUrl(serverUrl)
        prefs.edit()
            .putString(KEY_SERVER_URL, normalized)
            .putString(KEY_USERNAME, username)
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .putString(KEY_API_KEY, apiKey)
            .apply()
        _session.value = AuthSession(
            serverUrl = normalized,
            username = username,
            token = token,
            refreshToken = refreshToken,
            apiKey = apiKey
        )
    }

    fun updateTokens(token: String, refreshToken: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_REFRESH_TOKEN, refreshToken)
            .apply()
        _session.value = _session.value.copy(token = token, refreshToken = refreshToken)
    }

    fun setPendingServerUrl(serverUrl: String) {
        val normalized = normalizeServerUrl(serverUrl)
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        _session.value = _session.value.copy(serverUrl = normalized)
    }

    fun clearSession() {
        val lastUrl = _session.value.serverUrl
        prefs.edit().clear().putString(KEY_SERVER_URL, lastUrl).apply()
        _session.value = AuthSession(serverUrl = lastUrl)
    }

    private fun loadSession(): AuthSession {
        return AuthSession(
            serverUrl = prefs.getString(KEY_SERVER_URL, "").orEmpty(),
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            token = prefs.getString(KEY_TOKEN, "").orEmpty(),
            refreshToken = prefs.getString(KEY_REFRESH_TOKEN, "").orEmpty(),
            apiKey = prefs.getString(KEY_API_KEY, "").orEmpty()
        )
    }

    companion object {
        private const val PREFS_NAME = "koma_secure_auth"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_USERNAME = "username"
        private const val KEY_TOKEN = "token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_API_KEY = "api_key"

        fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return when {
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
                trimmed.startsWith("http://", ignoreCase = true) -> "https://" + trimmed.removePrefix("http://")
                else -> "https://$trimmed"
            }
        }

        private fun createEncryptedPrefs(context: Context): SharedPreferences {
            return try {
                val masterKey = MasterKey.Builder(context)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                EncryptedSharedPreferences.create(
                    context,
                    PREFS_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                )
            } catch (_: Exception) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
        }
    }
}
