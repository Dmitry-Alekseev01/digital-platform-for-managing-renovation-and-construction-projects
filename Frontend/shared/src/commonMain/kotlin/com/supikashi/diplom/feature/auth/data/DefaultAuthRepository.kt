package com.supikashi.diplom.feature.auth.data

import com.supikashi.diplom.feature.auth.data.remote.AuthApi
import com.supikashi.diplom.feature.auth.data.remote.AuthReply
import com.supikashi.diplom.feature.auth.data.remote.toStoredSession
import com.supikashi.diplom.feature.auth.data.remote.toStoredUser
import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import com.supikashi.diplom.feature.auth.domain.SessionState
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

internal class DefaultAuthRepository(
    private val api: AuthApi,
    private val sessions: SessionManager,
    private val clock: Clock = Clock.System,
) : AuthRepository {
    private val authentication = Mutex()
    override val session = sessions.state

    override suspend fun restoreSession() = sessions.restore()

    override suspend fun logout() {
        val record = sessions.clear() ?: return
        withTimeoutOrNull(5_000.milliseconds) {
            authAttempt { api.logout(record.accessToken, record.refreshToken) }
        }
    }

    override suspend fun login(email: String, password: String): LoginResult =
        authenticate(LoginResult.Success, LoginResult.RequestFailed, LoginResult.SessionWriteFailed) {
            api.login(email, password)
        }

    override suspend fun register(displayName: String, email: String, password: String, role: AccountRole): RegisterResult =
        authenticate(RegisterResult.Success, RegisterResult.RequestFailed, RegisterResult.SessionWriteFailed) {
            api.register(displayName, email, password, role.wireName)
        }

    override suspend fun requestPasswordReset(email: String): ResetRequestResult =
        authAttempt { api.requestPasswordReset(email) }.getOrDefault(ResetRequestResult.RequestFailed)

    override suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult =
        authAttempt { api.resetPassword(token, newPassword) }.getOrDefault(ResetPasswordResult.RequestFailed)

    private suspend fun <R> authenticate(
        success: R,
        requestFailed: R,
        sessionWriteFailed: R,
        request: suspend () -> AuthReply<R>,
    ): R = authentication.withLock {
        if (session.value != SessionState.Guest) return@withLock requestFailed
        val account = authAttempt {
            when (val reply = request()) {
                is AuthReply.Rejected -> return@withLock reply.reason
                is AuthReply.Granted -> {
                    val response = reply.response
                    AccountSession(response.tokens.toStoredSession(response.user.toStoredUser(), clock))
                }
            }
        }.getOrElse { return@withLock requestFailed }
        when (sessions.start(account)) {
            SessionStartResult.Started -> success
            SessionStartResult.StateChanged -> requestFailed
            SessionStartResult.StoreWriteFailed -> sessionWriteFailed
        }
    }
}
