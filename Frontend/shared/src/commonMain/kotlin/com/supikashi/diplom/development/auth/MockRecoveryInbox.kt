package com.supikashi.diplom.development.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal class MockPasswordReset(val token: String, val expiresAt: Long)

internal class MockRecoveryEmail(val address: String, val token: String)

internal class MockRecoveryInbox(private val store: MockAuthStore) {
    suspend fun read(): List<MockRecoveryEmail> = withContext(Dispatchers.IO) {
        store.readAccounts().asReversed().mapNotNull { account ->
            account.passwordReset?.let { MockRecoveryEmail(account.user.email, it.token) }
        }
    }
}
