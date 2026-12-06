package com.supikashi.diplom.feature.auth.data

import com.supikashi.diplom.feature.auth.data.local.SessionStore
import com.supikashi.diplom.feature.auth.data.local.StoredSession
import com.supikashi.diplom.feature.auth.data.local.exampleSession
import com.supikashi.diplom.feature.auth.data.remote.AuthApi
import com.supikashi.diplom.feature.auth.data.remote.AuthResponseDto
import com.supikashi.diplom.feature.auth.data.remote.AuthTokensDto
import com.supikashi.diplom.feature.auth.data.remote.AuthUserDto
import com.supikashi.diplom.feature.auth.data.remote.LogoutRequestDto
import com.supikashi.diplom.feature.auth.data.remote.MockAccountFixture
import com.supikashi.diplom.feature.auth.data.remote.RefreshRequestDto
import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.development.auth.createMockHttpClient
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.SessionState
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ResponseException
import kotlin.test.assertFailsWith
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import io.ktor.client.request.url
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.time.Clock
import kotlin.time.Instant

class SessionRefreshTest {
    @Test
    fun startupRestoresExpiredSessionWithoutNetwork() = runTest {
        val disk = MemorySessionStore(exampleSession)
        withClient(mockClient { addHandler { error("Unexpected network request") } }) { client ->
            val repository = AuthFixture(client, disk, TestClock(exampleSession.expiresAtEpochSeconds + 1)).repository
            repository.restoreSession()
            assertEquals(exampleSession.user.id, assertIs<SessionState.Active>(repository.session.value).user.id)
            assertTrue((client.engine as MockEngine).requestHistory.isEmpty())
        }
    }

    @Test
    fun expiredSessionRotatesOnFirstProtectedRequestAndSurvivesRestart() = runTest {
        val clock = TestClock()
        val disk = MemorySessionStore(null)
        val fixture = MockAccountFixture()

        withClient(createMockAuthClient(fixture.store(), clock)) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertEquals(LoginResult.Success, repository.login("customer@example.com", "customer-demo"))
        }
        val original = checkNotNull(disk.record)
        clock.seconds += 3600

        withClient(createMockAuthClient(fixture.store(), clock)) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertIs<SessionState.Active>(repository.session.value)
            assertEquals(original, disk.record)
            auth.protectedClient.request { url("users/me") }
            val rotated = checkNotNull(disk.record)
            assertNotEquals(original.accessToken, rotated.accessToken)
            assertNotEquals(original.refreshToken, rotated.refreshToken)
            assertEquals(clock.seconds + 3600, rotated.expiresAtEpochSeconds)
            assertEquals(original.user, rotated.user)
            assertNull(AuthApi(client).refresh(original.refreshToken))
        }
        withClient(createMockAuthClient(fixture.store(), clock)) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertIs<SessionState.Active>(repository.session.value)
            repository.logout()
            assertEquals(SessionState.Guest, repository.session.value)
            assertNull(disk.record)
        }
    }

    @Test
    fun rotatedTokensWorkDuringAStorageFailureAndAreSavedOnTheNextRequest() = runTest {
        val clock = TestClock()
        val disk = MemorySessionStore(null)
        withClient(createMockAuthClient(MockAccountFixture().store(), clock)) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertEquals(LoginResult.Success, repository.login("customer@example.com", "customer-demo"))
            val original = checkNotNull(disk.record)
            clock.seconds = original.expiresAtEpochSeconds
            disk.writeFails = true

            assertEquals(HttpStatusCode.OK, auth.protectedClient.request { url("users/me") }?.status)
            assertSame(original, disk.record)
            assertIs<SessionState.Active>(repository.session.value)
            assertEquals(HttpStatusCode.OK, auth.protectedClient.request { url("users/me") }?.status)
            assertSame(original, disk.record)

            disk.writeFails = false
            assertEquals(HttpStatusCode.OK, auth.protectedClient.request { url("users/me") }?.status)
            assertNotEquals(original.refreshToken, disk.record?.refreshToken)
            val requests = (client.engine as MockEngine).requestHistory
            assertEquals(1, requests.count { it.url.encodedPath == "/api/v1/auth/refresh" })
            assertEquals(1, requests.filter { it.url.encodedPath == "/api/v1/users/me" }
                .map { it.headers[HttpHeaders.Authorization] }.distinct().size)

            val reopened = AuthFixture(client, disk, clock)
            reopened.repository.restoreSession()
            assertEquals(HttpStatusCode.OK, reopened.protectedClient.request { url("users/me") }?.status)
        }
    }

    @Test
    fun refreshFailureKeepsTheRecordForRetry() = runTest {
        val clock = TestClock().apply { seconds = exampleSession.expiresAtEpochSeconds }
        val disk = MemorySessionStore(exampleSession)
        var refreshCount = 0
        withClient(mockClient {
            addHandler { request ->
                when (request.url.encodedPath) {
                    "/api/v1/auth/refresh" -> if (++refreshCount == 1) {
                        respond("", HttpStatusCode.ServiceUnavailable)
                    } else {
                        respond(Json.encodeToString(rotatedTokens), headers = jsonHeaders)
                    }
                    "/api/v1/users/me" -> respond(Json.encodeToString(profile), headers = jsonHeaders)
                    else -> error("Unexpected path")
                }
            }
        }) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            assertEquals(0, refreshCount)
            assertFailsWith<ResponseException> { auth.protectedClient.request { url("users/me") } }
            assertIs<SessionState.Active>(repository.session.value)
            assertSame(exampleSession, disk.record)

            auth.protectedClient.request { url("users/me") }
            assertIs<SessionState.Active>(repository.session.value)
            assertEquals("new-refresh", disk.record?.refreshToken)
            assertEquals(2, refreshCount)
        }
    }

    @Test
    fun concurrentOfflineRequestsShareFailureAndKeepTheSavedAccount() = runTest {
        val disk = MemorySessionStore(exampleSession)
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var attempts = 0
        withClient(mockClient {
            addHandler { request ->
                assertEquals("/api/v1/auth/refresh", request.url.encodedPath)
                attempts++
                entered.complete(Unit)
                release.await()
                respond("", HttpStatusCode.ServiceUnavailable)
            }
        }) { client ->
            val auth = AuthFixture(client, disk, TestClock(exampleSession.expiresAtEpochSeconds))
            val repository = auth.repository
            repository.restoreSession()
            val first = async { assertFailsWith<ResponseException> { auth.protectedClient.request { url("users/me") } } }
            entered.await()
            val second = async(start = CoroutineStart.UNDISPATCHED) {
                assertFailsWith<ResponseException> { auth.protectedClient.request { url("users/me") } }
            }
            release.complete(Unit)
            first.await()
            second.await()
            assertEquals(1, attempts)
            assertSame(exampleSession, disk.record)
            assertIs<SessionState.Active>(repository.session.value)
        }
    }

    @Test
    fun unauthorizedAfterRefreshingAnExpiredTokenDoesNotRotateTwice() = runTest {
        val disk = MemorySessionStore(exampleSession)
        var rotations = 0
        withClient(mockClient {
            addHandler { request ->
                if (request.url.encodedPath == "/api/v1/auth/refresh") {
                    rotations++
                    respond(Json.encodeToString(rotatedTokens), headers = jsonHeaders)
                } else respond("", HttpStatusCode.Unauthorized)
            }
        }) { client ->
            val auth = AuthFixture(client, disk, TestClock(exampleSession.expiresAtEpochSeconds))
            auth.repository.restoreSession()
            assertEquals(HttpStatusCode.Unauthorized, auth.protectedClient.request { url("users/me") }?.status)
            assertEquals(1, rotations)
            assertIs<SessionState.Active>(auth.repository.session.value)
        }
    }

    @Test
    fun protectedRequestsShareOneRefreshAndRetryOnce() = runTest {
        val releaseRefresh = CompletableDeferred<Unit>()
        val refreshEntered = CompletableDeferred<Unit>()
        val disk = MemorySessionStore(exampleSession)
        withClient(mockClient {
            addHandler { request ->
                when (request.url.encodedPath) {
                    "/api/v1/users/me" -> when {
                        request.headers[HttpHeaders.Authorization] == "Bearer ${exampleSession.accessToken}" -> {
                            respond("", HttpStatusCode.Unauthorized)
                        }
                        else -> {
                            assertEquals("Bearer new-access", request.headers[HttpHeaders.Authorization])
                            respond("", HttpStatusCode.Unauthorized)
                        }
                    }
                    "/api/v1/auth/refresh" -> {
                        assertEquals(exampleSession.refreshToken, Json.decodeFromString<RefreshRequestDto>(
                            request.body.toByteArray().decodeToString(),
                        ).refreshToken)
                        refreshEntered.complete(Unit)
                        releaseRefresh.await()
                        respond(Json.encodeToString(rotatedTokens), headers = jsonHeaders)
                    }
                    else -> error("Unexpected path")
                }
            }
        }) { client ->
            val auth = AuthFixture(client, disk, TestClock())
            val repository = auth.repository
            repository.restoreSession()
            val first = async { assertEquals(HttpStatusCode.Unauthorized, auth.protectedClient.request { url("users/me") }?.status) }
            refreshEntered.await()
            val second = async(start = CoroutineStart.UNDISPATCHED) {
                assertEquals(HttpStatusCode.Unauthorized, auth.protectedClient.request { url("users/me") }?.status)
            }
            releaseRefresh.complete(Unit)
            first.await()
            second.await()

            val requests = (client.engine as MockEngine).requestHistory
            assertEquals(1, requests.count { it.url.encodedPath == "/api/v1/auth/refresh" })
            assertEquals(2, requests.count { it.headers[HttpHeaders.Authorization] == "Bearer ${exampleSession.accessToken}" })
            assertEquals(2, requests.count { it.headers[HttpHeaders.Authorization] == "Bearer new-access" })
            assertEquals("new-access", disk.record?.accessToken)
        }
    }

    @Test
    fun logoutClearsLocallyWithoutNetworkAndDiscardsALateRefresh() = runTest {
        val clock = TestClock()
        val disk = MemorySessionStore(exampleSession)
        val releaseRefresh = CompletableDeferred<Unit>()
        val refreshEntered = CompletableDeferred<Unit>()
        var logoutCalls = 0
        val nextProfile = AuthUserDto("another-user", "Другой пользователь", "contractor", "next@example.com", profile.createdAt)
        withClient(mockClient {
            addHandler { request ->
                when (request.url.encodedPath) {
                    "/api/v1/users/me" -> when {
                        request.headers[HttpHeaders.Authorization] == "Bearer next-access" ->
                            respond(Json.encodeToString(nextProfile), headers = jsonHeaders)
                        clock.seconds < exampleSession.expiresAtEpochSeconds ->
                            respond(Json.encodeToString(profile), headers = jsonHeaders)
                        else -> respond("", HttpStatusCode.Unauthorized)
                    }
                    "/api/v1/auth/login" -> respond(
                        Json.encodeToString(AuthResponseDto("next-access", "next-refresh", "Bearer", 3600, nextProfile)),
                        headers = jsonHeaders,
                    )
                    "/api/v1/auth/refresh" -> {
                        refreshEntered.complete(Unit)
                        releaseRefresh.await()
                        respond(Json.encodeToString(rotatedTokens), headers = jsonHeaders)
                    }
                    "/api/v1/auth/logout" -> {
                        logoutCalls++
                        assertEquals("Bearer ${exampleSession.accessToken}", request.headers[HttpHeaders.Authorization])
                        assertEquals(exampleSession.refreshToken, Json.decodeFromString<LogoutRequestDto>(
                            request.body.toByteArray().decodeToString(),
                        ).refreshToken)
                        respond("", HttpStatusCode.ServiceUnavailable)
                    }
                    else -> error("Unexpected path")
                }
            }
        }) { client ->
            val auth = AuthFixture(client, disk, clock)
            val repository = auth.repository
            repository.restoreSession()
            clock.seconds = exampleSession.expiresAtEpochSeconds
            val inFlight = async { auth.protectedClient.request { url("users/me") } }
            refreshEntered.await()
            repository.logout()
            assertEquals(1, logoutCalls)
            assertEquals(SessionState.Guest, repository.session.value)
            assertNull(disk.record)

            val reopened = AuthFixture(client, disk, clock).repository
            reopened.restoreSession()
            assertEquals(SessionState.Guest, reopened.session.value)

            assertEquals(LoginResult.Success, repository.login("next@example.com", "password"))
            releaseRefresh.complete(Unit)
            assertNull(inFlight.await())
            assertEquals(HttpStatusCode.OK, auth.protectedClient.request { url("users/me") }?.status)
            assertEquals(nextProfile.id, assertIs<SessionState.Active>(repository.session.value).user.id)
            assertEquals("next-access", disk.record?.accessToken)
        }
    }

    private suspend fun withClient(client: HttpClient, block: suspend (HttpClient) -> Unit) {
        try {
            block(client)
        } finally {
            client.close()
            client.engine.close()
        }
    }

    private fun TestScope.mockClient(configure: MockEngineConfig.() -> Unit) =
        createMockHttpClient("https://mock-auth.invalid/api/v1/") {
            dispatcher = StandardTestDispatcher(testScheduler)
            configure()
        }

    private class TestClock(var seconds: Long = 1_750_000_000L) : Clock {
        override fun now() = Instant.fromEpochSeconds(seconds)
    }

    private class MemorySessionStore(var record: StoredSession?) : SessionStore {
        var writeFails = false

        override suspend fun read() = record

        override suspend fun write(session: StoredSession) {
            check(!writeFails)
            record = session
        }

        override suspend fun clear() { record = null }
    }

    private val profile = exampleSession.user.run {
        AuthUserDto(id, displayName, role, "profile@example.com", "2026-01-01T00:00:00Z")
    }
    private val rotatedTokens = AuthTokensDto("new-access", "new-refresh", "Bearer", 3600)
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
}
