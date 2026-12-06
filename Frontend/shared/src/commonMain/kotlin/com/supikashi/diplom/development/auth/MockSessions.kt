package com.supikashi.diplom.development.auth

import com.supikashi.diplom.feature.auth.data.remote.AuthTokensDto
import com.supikashi.diplom.feature.auth.data.remote.AuthUserDto
import kotlinx.serialization.Serializable
import kotlin.time.Clock
import kotlin.uuid.Uuid

private const val ACCESS_TOKEN_PREFIX = "mock-access-"
private const val REFRESH_TOKEN_PREFIX = "mock-refresh-"
private const val ACCESS_LIFETIME_SECONDS = 3600L

@Serializable
internal data class MockSession(val userId: String, val expiresAt: Long)

internal class MockSessions(
    private val store: MockAuthStore,
    private val clock: Clock,
    private val findUser: (String) -> AuthUserDto?,
) {
    fun issue(userId: String): AuthTokensDto = saveNewSession(store.readSessions(), userId)

    fun refresh(token: String): AuthTokensDto? {
        val sessions = store.readSessions()
        val key = token.keyWithPrefix(REFRESH_TOKEN_PREFIX) ?: return null
        val session = sessions[key] ?: return null
        return saveNewSession(sessions - key, session.userId)
    }

    fun currentUser(token: String): AuthUserDto? {
        val key = token.keyWithPrefix(ACCESS_TOKEN_PREFIX) ?: return null
        val session = store.readSessions()[key] ?: return null
        return session.takeIf { it.expiresAt > clock.now().epochSeconds }?.let { findUser(it.userId) }
    }

    fun logout(accessToken: String, refreshToken: String?): Boolean {
        val sessions = store.readSessions()
        val key = accessToken.keyWithPrefix(ACCESS_TOKEN_PREFIX) ?: return false
        val session = sessions[key] ?: return false
        if (refreshToken == null && session.expiresAt <= clock.now().epochSeconds) return false
        if (refreshToken != null && refreshToken.keyWithPrefix(REFRESH_TOKEN_PREFIX) != key) return false

        store.writeSessions(sessions - key)
        return true
    }

    private fun saveNewSession(sessions: Map<String, MockSession>, userId: String): AuthTokensDto {
        val key = Uuid.random().toString()
        val session = MockSession(userId, clock.now().epochSeconds + ACCESS_LIFETIME_SECONDS)
        store.writeSessions(sessions + (key to session))
        return AuthTokensDto(
            "$ACCESS_TOKEN_PREFIX$key",
            "$REFRESH_TOKEN_PREFIX$key",
            "Bearer",
            ACCESS_LIFETIME_SECONDS,
        )
    }

    private fun String.keyWithPrefix(prefix: String): String? =
        takeIf { it.startsWith(prefix) }?.removePrefix(prefix)
}
