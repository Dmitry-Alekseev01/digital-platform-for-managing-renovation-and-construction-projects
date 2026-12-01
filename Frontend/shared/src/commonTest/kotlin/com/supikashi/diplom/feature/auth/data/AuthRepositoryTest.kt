package com.supikashi.diplom.feature.auth.data

import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.local.StoredSession
import com.supikashi.diplom.feature.auth.data.local.exampleSession
import com.supikashi.diplom.feature.auth.data.remote.AuthResponseDto
import com.supikashi.diplom.feature.auth.data.remote.AuthUserDto
import com.supikashi.diplom.feature.auth.data.remote.MockAccountFixture
import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.SessionState
import kotlinx.coroutines.test.runTest
import com.supikashi.diplom.development.auth.createMockHttpClient
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.url
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.serialization.json.Json
import kotlin.test.assertFailsWith
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

class AuthRepositoryTest {
    private val clock = object : Clock {
        override fun now() = Instant.fromEpochSeconds(1_750_000_000L)
    }

    @Test
    fun loginPersistsSessionAndNewRepositoryRestoresIt() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        val store = FakeSessionStore()
        try {
            val repository = AuthFixture(client, store, clock).repository
            repository.restoreSession()
            assertEquals(SessionState.Guest, repository.session.value)
            assertEquals(LoginResult.Success, repository.login("customer@example.com", "customer-demo"))
            val active = assertIs<SessionState.Active>(repository.session.value)
            assertEquals(AccountRole.Customer, active.user.role)
            assertEquals(clock.now().epochSeconds + 3600, store.record?.expiresAtEpochSeconds)

            val reopened = AuthFixture(client, store, clock).repository
            reopened.restoreSession()
            assertEquals(active, reopened.session.value)
            reopened.logout()
            assertEquals(SessionState.Guest, reopened.session.value)
            assertNull(store.record)
        } finally {
            client.close()
            client.engine.close()
        }
    }

    @Test
    fun distinguishesReadFailureFromARejectedRefresh() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        val store = FakeSessionStore().apply {
            record = exampleSession.copy(expiresAtEpochSeconds = clock.now().epochSeconds)
            readFails = true
        }
        try {
            val auth = AuthFixture(client, store, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertEquals(SessionState.Unavailable, repository.session.value)
            store.readFails = false
            repository.restoreSession()
            assertIs<SessionState.Active>(repository.session.value)
            assertNull(auth.protectedClient.request { url("users/me") })
            assertEquals(SessionState.Guest, repository.session.value)
            assertNull(store.record)
        } finally {
            client.close()
            client.engine.close()
        }
    }

    @Test
    fun registrationDoesNotActivateUntilSessionIsSaved() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        val store = FakeSessionStore().apply { writeFails = true }
        try {
            val repository = AuthFixture(client, store, clock).repository
            repository.restoreSession()
            assertEquals(
                RegisterResult.SessionWriteFailed,
                repository.register("Анна", "new@example.com", "test-password", AccountRole.Contractor),
            )
            assertEquals(SessionState.Guest, repository.session.value)
            assertNull(store.record)

            store.writeFails = false
            assertEquals(LoginResult.Success, repository.login("new@example.com", "test-password"))
            val active = assertIs<SessionState.Active>(repository.session.value)
            assertEquals(AccountRole.Contractor, active.user.role)
            assertEquals("Анна", active.user.displayName)
        } finally {
            client.close()
            client.engine.close()
        }
    }

    @Test
    fun damagedRecordCanBeDiscardedAndTemporaryClearFailureRetried() = runTest {
        createMockAuthClient(MockAccountFixture().store()).use { client ->
            val store = FakeSessionStore().apply { record = exampleSession; readFails = true }
            val repo = AuthFixture(client, store, clock).repository
            repo.restoreSession()
            assertEquals(SessionState.Unavailable, repo.session.value)
            store.clearFails = true
            repo.logout()
            assertEquals(SessionState.LogoutFailed, repo.session.value)
            store.clearFails = false
            repo.logout()
            assertEquals(SessionState.Guest, repo.session.value)
            assertNull(store.record)
        }
    }

    @Test
    fun serverFailureAndMalformedSuccessDoNotActivateAnAccount() = runTest {
        var status = HttpStatusCode.ServiceUnavailable
        createMockHttpClient("https://mock-auth.invalid/api/v1/") {
            addHandler { respond("{}", status, headersOf(HttpHeaders.ContentType, "application/json")) }
        }.use { client ->
            val store = FakeSessionStore()
            val repository = AuthFixture(client, store, clock).repository
            repository.restoreSession()
            assertEquals(LoginResult.RequestFailed, repository.login("test@example.com", "password"))
            assertEquals(ResetRequestResult.RequestFailed, repository.requestPasswordReset("test@example.com"))
            assertEquals(ResetPasswordResult.RequestFailed, repository.resetPassword("token", "password"))
            status = HttpStatusCode.Created
            assertEquals(RegisterResult.RequestFailed, repository.register("Test", "test@example.com", "password", AccountRole.Customer))
            assertEquals(SessionState.Guest, repository.session.value)
            assertNull(store.record)
        }
    }

    @Test
    fun lateLoginDoesNotStartASessionAfterAnErrorChangingState() = runTest {
        val loginEntered = CompletableDeferred<Unit>()
        val finishLogin = CompletableDeferred<Unit>()
        createMockHttpClient("https://mock-auth.invalid/api/v1/") {
            addHandler {
                loginEntered.complete(Unit)
                finishLogin.await()
                val user = AuthUserDto("user", "Анна", "customer", "test@example.com", clock.now().toString())
                val reply = AuthResponseDto("access", "refresh", "Bearer", 3600, user)
                respond(Json.encodeToString(reply), headers = headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }.use { client ->
            val store = FakeSessionStore().apply { clearFails = true }
            val repository = AuthFixture(client, store, clock).repository
            repository.restoreSession()
            val login = async { repository.login("test@example.com", "password") }
            loginEntered.await()
            repository.logout()
            finishLogin.complete(Unit)

            assertEquals(LoginResult.RequestFailed, login.await())
            assertEquals(SessionState.LogoutFailed, repository.session.value)
            assertNull(store.record)
        }
    }

    @Test
    fun cancelledLoginPropagatesCancellation() = runTest {
        createMockHttpClient("https://mock-auth.invalid/api/v1/") {
            addHandler { throw CancellationException("Cancelled request") }
        }.use { client ->
            val repository = AuthFixture(client, FakeSessionStore(), clock).repository
            repository.restoreSession()
            assertFailsWith<CancellationException> { repository.login("test@example.com", "password") }
            assertEquals(SessionState.Guest, repository.session.value)
        }
    }

    private class FakeSessionStore : SessionStore {
        var record: StoredSession? = null
        var readFails = false
        var writeFails = false
        var clearFails = false

        override suspend fun read(): StoredSession? {
            check(!readFails)
            return record
        }

        override suspend fun write(session: StoredSession) {
            check(!writeFails)
            record = session
        }

        override suspend fun clear() {
            check(!clearFails)
            record = null
        }
    }
}
