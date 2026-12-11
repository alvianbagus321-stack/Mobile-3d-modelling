package com.example.mcp

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.mcpPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "meshforge_mcp_prefs"
)

data class McpPersistedConfig(
    val bearerToken: String,
    val bindMode: McpBindMode,
    val requireAuth: Boolean = false
)

enum class McpAuthSource {
    AUTH_DISABLED,
    BEARER_HEADER,
    QUERY_PARAM,
    PATH_PARAM,
    REJECTED
}

/**
 * Persists MCP server Bearer token, bind mode, and optional auth enforcement in Android DataStore Preferences.
 * Generates cryptographically strong random tokens and validates tokens in constant time.
 */
class McpConfigStore(context: Context) {
    private val appContext = context.applicationContext

    suspend fun getOrCreateConfig(): McpPersistedConfig {
        val prefs = appContext.mcpPrefsDataStore.data.first()
        val existingToken = prefs[KEY_BEARER_TOKEN]?.takeIf { it.length >= 24 }
        val bindMode = McpBindMode.fromName(prefs[KEY_BIND_MODE])
        val requireAuth = prefs[KEY_REQUIRE_AUTH] ?: false

        val token = if (existingToken != null) {
            existingToken
        } else {
            val fresh = generateSecureToken()
            appContext.mcpPrefsDataStore.edit { editPrefs ->
                editPrefs[KEY_BEARER_TOKEN] = fresh
            }
            fresh
        }
        return McpPersistedConfig(
            bearerToken = token,
            bindMode = bindMode,
            requireAuth = requireAuth
        )
    }

    suspend fun setBindMode(mode: McpBindMode) {
        appContext.mcpPrefsDataStore.edit { prefs ->
            prefs[KEY_BIND_MODE] = mode.name
        }
    }

    suspend fun setRequireAuth(required: Boolean) {
        appContext.mcpPrefsDataStore.edit { prefs ->
            prefs[KEY_REQUIRE_AUTH] = required
        }
    }

    suspend fun regenerateToken(): String {
        val fresh = generateSecureToken()
        appContext.mcpPrefsDataStore.edit { prefs ->
            prefs[KEY_BEARER_TOKEN] = fresh
        }
        return fresh
    }

    companion object {
        private val KEY_BEARER_TOKEN = stringPreferencesKey("mcp_bearer_token")
        private val KEY_BIND_MODE = stringPreferencesKey("mcp_bind_mode")
        private val KEY_REQUIRE_AUTH = booleanPreferencesKey("mcp_require_auth")
        private val secureRandom = SecureRandom()

        fun generateSecureToken(): String {
            val bytes = ByteArray(32)
            secureRandom.nextBytes(bytes)
            val encoded = Base64.encodeToString(
                bytes,
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            return "mf_$encoded"
        }

        /**
         * Constant-time raw token equality check.
         */
        fun verifyTokenConstantTime(expectedToken: String, providedToken: String?): Boolean {
            if (expectedToken.isBlank() || providedToken.isNullOrBlank()) return false
            val trimmed = providedToken.trim()
            if (trimmed.isEmpty()) return false
            return MessageDigest.isEqual(
                expectedToken.toByteArray(StandardCharsets.UTF_8),
                trimmed.toByteArray(StandardCharsets.UTF_8)
            )
        }

        /**
         * Constant-time verification of `Authorization: Bearer <TOKEN>`.
         */
        fun verifyBearerHeader(expectedToken: String, authorizationHeader: String?): Boolean {
            if (expectedToken.isBlank() || authorizationHeader.isNullOrBlank()) return false
            val prefix = "Bearer "
            if (!authorizationHeader.startsWith(prefix, ignoreCase = false)) return false
            val provided = authorizationHeader.substring(prefix.length).trim()
            return verifyTokenConstantTime(expectedToken, provided)
        }

        /**
         * Authenticates an incoming MCP HTTP request.
         * - When [requireAuth] is false, always succeeds with [McpAuthSource.AUTH_DISABLED].
         * - When [requireAuth] is true, validates in order:
         *   1. Header `Authorization: Bearer {TOKEN}`
         *   2. Query parameter `?token={TOKEN}`
         *   3. Path parameter `/mcp/{TOKEN}`
         */
        fun authenticateRequest(
            requireAuth: Boolean,
            expectedToken: String,
            authorizationHeader: String?,
            queryToken: String?,
            pathToken: String?
        ): McpAuthSource {
            if (!requireAuth) return McpAuthSource.AUTH_DISABLED
            if (verifyBearerHeader(expectedToken, authorizationHeader)) return McpAuthSource.BEARER_HEADER
            if (verifyTokenConstantTime(expectedToken, queryToken)) return McpAuthSource.QUERY_PARAM
            if (verifyTokenConstantTime(expectedToken, pathToken)) return McpAuthSource.PATH_PARAM
            return McpAuthSource.REJECTED
        }
    }
}
