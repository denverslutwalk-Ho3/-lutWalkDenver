package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "swd_session")

data class SessionState(
    val role: UserRole? = null,
    val expiresAtMs: Long = 0L,
    val isLocalPreview: Boolean = false,
) {
    val isAuthenticated: Boolean
        get() = role != null && (expiresAtMs == 0L || System.currentTimeMillis() < expiresAtMs)
    val isAdmin: Boolean
        get() = isAuthenticated && role == UserRole.ADMIN
}

sealed class AuthResult {
    data class Success(val role: UserRole) : AuthResult()
    data class Failure(val message: String) : AuthResult()
    data class RateLimited(val retryAfterSeconds: Long) : AuthResult()
}

class SessionStore(private val context: Context) {
    private val keyRole = stringPreferencesKey("role")
    private val keyExpiresAt = longPreferencesKey("expires_at")
    private val keyIsPreview = stringPreferencesKey("is_preview")

    private fun attemptsKey(role: UserRole) = intPreferencesKey("rl_attempts_${role.key}")
    private fun windowKey(role: UserRole) = longPreferencesKey("rl_window_${role.key}")

    val sessionFlow: Flow<SessionState> = context.sessionDataStore.data.map { prefs ->
        val role = UserRole.fromKey(prefs[keyRole])
        val expiresAt = prefs[keyExpiresAt] ?: 0L
        val isPreview = prefs[keyIsPreview] == "true"
        if (role != null && expiresAt > 0L && System.currentTimeMillis() >= expiresAt) {
            SessionState()
        } else {
            SessionState(role = role, expiresAtMs = expiresAt, isLocalPreview = isPreview)
        }
    }

    suspend fun setSession(role: UserRole, isLocalPreview: Boolean) {
        val duration = if (role == UserRole.ADMIN) {
            AppConstants.ADMIN_SESSION_MAX_AGE_MS
        } else {
            AppConstants.MEMBER_SESSION_MAX_AGE_MS
        }
        context.sessionDataStore.edit { prefs ->
            // Mutually exclusive role sessions matching sw_auth / sw_admin behavior
            prefs[keyRole] = role.key
            prefs[keyExpiresAt] = System.currentTimeMillis() + duration
            prefs[keyIsPreview] = isLocalPreview.toString()
        }
    }

    suspend fun signOut() {
        context.sessionDataStore.edit { prefs ->
            prefs.remove(keyRole)
            prefs.remove(keyExpiresAt)
            prefs.remove(keyIsPreview)
        }
    }

    suspend fun verifyWithRateLimit(role: UserRole, candidate: String, expected: String): AuthResult {
        val now = System.currentTimeMillis()
        val prefs = context.sessionDataStore.data.first()
        val windowStart = prefs[windowKey(role)] ?: 0L
        val currentAttempts = prefs[attemptsKey(role)] ?: 0

        val withinWindow = windowStart > 0L && (now - windowStart) < AppConstants.RATE_LIMIT_WINDOW_MS
        val effectiveAttempts = if (withinWindow) currentAttempts else 0
        val effectiveWindowStart = if (withinWindow) windowStart else now

        if (effectiveAttempts >= AppConstants.RATE_LIMIT_MAX_ATTEMPTS) {
            val remainingMs = AppConstants.RATE_LIMIT_WINDOW_MS - (now - effectiveWindowStart)
            return AuthResult.RateLimited((remainingMs / 1000L).coerceAtLeast(1L))
        }

        // Consume attempt before comparing password
        context.sessionDataStore.edit { editPrefs ->
            editPrefs[attemptsKey(role)] = effectiveAttempts + 1
            editPrefs[windowKey(role)] = effectiveWindowStart
        }

        if (!constantTimePasswordEquals(candidate, expected)) {
            return AuthResult.Failure("Incorrect password.")
        }

        // Clear rate limit on success and establish isolated session
        context.sessionDataStore.edit { editPrefs ->
            editPrefs.remove(attemptsKey(role))
            editPrefs.remove(windowKey(role))
        }
        setSession(role, isLocalPreview = false)
        return AuthResult.Success(role)
    }
}
