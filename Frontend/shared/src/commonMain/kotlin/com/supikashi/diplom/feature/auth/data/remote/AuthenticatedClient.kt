package com.supikashi.diplom.feature.auth.data.remote

import com.supikashi.diplom.feature.auth.data.AccountSession
import com.supikashi.diplom.feature.auth.data.SessionManager
import com.supikashi.diplom.feature.auth.data.local.StoredSession
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.request
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.completeWith
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

internal class AuthenticatedClient(
    private val http: HttpClient,
    private val api: AuthApi,
    private val sessions: SessionManager,
    private val clock: Clock = Clock.System,
) {
    private val lock = Mutex()
    private val refreshes = mutableMapOf<AccountSession, CompletableDeferred<StoredSession?>>()

    suspend fun request(configure: HttpRequestBuilder.() -> Unit): HttpResponse? {
        val (account, saved) = sessions.credentialsForRequest() ?: return null

        suspend fun send(record: StoredSession) = http.request {
            configure(this)
            bearerAuth(record.accessToken)
        }

        val response = if (saved.expiresAtEpochSeconds <= clock.now().epochSeconds) {
            send(refresh(account, saved) ?: return null)
        } else {
            val first = send(saved)
            if (first.status == HttpStatusCode.Unauthorized) {
                send(refresh(account, saved) ?: return null)
            } else first
        }
        return response.takeIf { sessions.recordFor(account) != null }
    }

    private suspend fun refresh(account: AccountSession, used: StoredSession): StoredSession? {
        val attempt = CompletableDeferred<StoredSession?>()
        val pending = lock.withLock { refreshes.getOrPut(account) { attempt } }
        if (pending !== attempt) return pending.await()

        return withContext(NonCancellable) {
            try {
                val result = runCatching { rotate(account, used) }
                attempt.completeWith(result)
                result.getOrThrow()
            } finally {
                lock.withLock { refreshes.remove(account) }
            }
        }
    }

    private suspend fun rotate(account: AccountSession, used: StoredSession): StoredSession? {
        val current = sessions.recordFor(account) ?: return null
        if (current !== used) return current

        val tokens = api.refresh(current.refreshToken)
        if (tokens == null) {
            sessions.clear(account)
            return null
        }
        return sessions.replaceTokens(account, tokens.toStoredSession(current.user, clock))
    }
}
