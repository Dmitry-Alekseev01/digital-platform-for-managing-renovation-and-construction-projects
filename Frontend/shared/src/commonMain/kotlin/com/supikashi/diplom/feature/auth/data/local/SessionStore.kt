package com.supikashi.diplom.feature.auth.data.local

import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.SessionUser
import kotlinx.serialization.Serializable

internal interface SessionStore {
    suspend fun read(): StoredSession?
    suspend fun write(session: StoredSession)
    suspend fun clear()
}

@Serializable
internal data class StoredSession(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresAtEpochSeconds: Long,
    val user: StoredSessionUser,
) {
    override fun toString(): String = "StoredSession"
}

@Serializable
internal data class StoredSessionUser(
    val id: String,
    val displayName: String,
    val role: String,
)

internal fun StoredSessionUser.toSessionUser() = SessionUser(id, displayName, checkNotNull(AccountRole.fromWireName(role)))
