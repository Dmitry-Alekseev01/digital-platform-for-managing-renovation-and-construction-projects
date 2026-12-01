package com.supikashi.diplom.feature.auth.data

import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.local.StoredSession
import com.supikashi.diplom.feature.auth.data.local.toSessionUser
import com.supikashi.diplom.feature.auth.domain.SessionState
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class AccountSession(initial: StoredSession) {
    val user = initial.user.toSessionUser()
    var record = initial
        internal set
}

internal enum class SessionStartResult { Started, StateChanged, StoreWriteFailed }

internal class SessionManager(private val store: SessionStore) {
    private val lock = Mutex()
    private var active: AccountSession? = null
    private var tokensNeedSaving = false
    private val mutableState = MutableStateFlow<SessionState>(SessionState.Checking)
    val state = mutableState.asStateFlow()

    suspend fun restore() = lock.withLock {
        if (state.value != SessionState.Checking && state.value != SessionState.Unavailable) return@withLock
        val account = authAttempt { store.read()?.let(::AccountSession) }.getOrElse {
            mutableState.value = SessionState.Unavailable
            return@withLock
        }
        publish(account)
    }

    suspend fun start(account: AccountSession): SessionStartResult = withContext(NonCancellable) {
        lock.withLock {
            if (state.value != SessionState.Guest) return@withLock SessionStartResult.StateChanged
            if (authAttempt { store.write(account.record) }.isFailure) return@withLock SessionStartResult.StoreWriteFailed

            publish(account)
            SessionStartResult.Started
        }
    }

    private fun publish(account: AccountSession?) {
        active = account
        tokensNeedSaving = false
        mutableState.value = if (account == null) SessionState.Guest else SessionState.Active(account.user)
    }

    suspend fun credentialsForRequest(): Pair<AccountSession, StoredSession>? = lock.withLock {
        val account = active?.takeIf { state.value is SessionState.Active } ?: return@withLock null
        if (tokensNeedSaving) saveTokens(account.record)
        account to account.record
    }

    suspend fun recordFor(account: AccountSession): StoredSession? = lock.withLock {
        account.record.takeIf { active === account && state.value is SessionState.Active }
    }

    suspend fun replaceTokens(account: AccountSession, record: StoredSession): StoredSession? = withContext(NonCancellable) {
        lock.withLock {
            if (active !== account || state.value !is SessionState.Active) return@withLock null
            account.record = record
            saveTokens(record)
            record
        }
    }

    private suspend fun saveTokens(record: StoredSession) {
        tokensNeedSaving = authAttempt { store.write(record) }.isFailure
    }

    suspend fun clear(account: AccountSession? = null): StoredSession? = withContext(NonCancellable) {
        lock.withLock {
            if (account != null && active !== account) return@withLock null
            authAttempt { store.clear() }.getOrElse {
                mutableState.value = SessionState.LogoutFailed
                return@withLock null
            }
            val previous = active?.record
            publish(null)
            previous
        }
    }
}
