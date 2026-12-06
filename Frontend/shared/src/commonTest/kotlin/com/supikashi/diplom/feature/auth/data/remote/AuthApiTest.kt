package com.supikashi.diplom.feature.auth.data.remote

import com.supikashi.diplom.development.auth.createMockAuthClient
import com.supikashi.diplom.development.auth.MockAuthStore
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.development.auth.createMockHttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.headersOf
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

class AuthApiTest {
    private fun rejected(reply: AuthReply<*>) = assertIs<AuthReply.Rejected<*>>(reply).reason

    @Test
    fun registrationDistinguishesAKnownEmailConflictFromOtherServerConflicts() = runTest {
        var body = """{"code":"another_conflict","message":"Conflict"}"""
        createMockHttpClient("https://api.example.test/api/v1/") {
            addHandler {
                respond(body, HttpStatusCode.Conflict, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        }.use { client ->
            val api = AuthApi(client)
            suspend fun register() = rejected(api.register("Test", "test@example.com", "password", "customer"))
            assertEquals(RegisterResult.Conflict, register())
            body = """{"code":"email_already_registered","message":"Conflict"}"""
            assertEquals(RegisterResult.EmailInUse, register())
            body = """{"code":"resource_conflict","message":"Conflict"}"""
            assertEquals(RegisterResult.EmailInUse, register())
        }
    }

    @Test
    fun loginReportsARestrictedServerAccount() = runTest {
        createMockHttpClient("https://api.example.test/api/v1/") {
            addHandler {
                respond(
                    """{"code":"forbidden","message":"Account restricted"}""",
                    HttpStatusCode.Forbidden,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            }
        }.use { client ->
            assertEquals(LoginResult.AccountRestricted, rejected(AuthApi(client).login("test@example.com", "password")))
        }
    }

    @Test
    fun sendsLoginJsonAndDecodesBothMockProfiles() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        try {
            val api = AuthApi(client)
            val customer = assertIs<AuthReply.Granted>(api.login("customer@example.com", "customer-demo")).response
            val contractor = assertIs<AuthReply.Granted>(api.login("contractor@example.com", "contractor-demo")).response

            val request = (client.engine as MockEngine).requestHistory.first()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://mock-auth.invalid/api/v1/auth/login", request.url.toString())
            assertEquals(ContentType.Application.Json, request.body.contentType?.withoutParameters())
            assertNull(request.headers[HttpHeaders.Authorization])
            assertEquals(
                buildJsonObject {
                    put("email", "customer@example.com")
                    put("password", "customer-demo")
                },
                Json.parseToJsonElement(request.body.toByteArray().decodeToString()),
            )
            assertEquals("customer", customer.user.role)
            assertEquals("Анна", customer.user.displayName)
            assertEquals("contractor", contractor.user.role)
            assertEquals("Bearer", customer.tokenType)
            assertEquals(3600L, customer.expiresIn)
            assertNotEquals(customer.accessToken, contractor.accessToken)
            assertNotEquals(customer.refreshToken, contractor.refreshToken)
        } finally {
            client.close()
        }
    }

    @Test
    fun mapsUnauthorizedAndValidationErrors() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        try {
            val api = AuthApi(client)
            assertEquals(LoginResult.InvalidCredentials, rejected(api.login("customer@example.com", "wrong-password")))
            assertEquals(LoginResult.InvalidCredentials, rejected(api.login("unknown@example.com", "customer-demo")))

            val errors = assertIs<LoginResult.InvalidFields>(rejected(api.login("invalid-address", ""))).fields
            assertEquals(setOf(AuthField.Email, AuthField.Password), errors)
        } finally {
            client.close()
        }
    }

    @Test
    fun logoutRevokesARotatedSessionButLeavesANewLoginActive() = runTest {
        val fixture = MockAccountFixture()
        val client = createMockAuthClient(fixture.store())
        val revoked = try {
            val api = AuthApi(client)
            val original = assertIs<AuthReply.Granted>(api.login("customer@example.com", "customer-demo")).response
            val rotated = checkNotNull(api.refresh(original.refreshToken))
            assertEquals(HttpStatusCode.Unauthorized, client.get("users/me") { bearerAuth(original.accessToken) }.status)
            assertEquals(HttpStatusCode.OK, client.get("users/me") { bearerAuth(rotated.accessToken) }.status)
            api.logout(rotated.accessToken, rotated.refreshToken)
            rotated
        } finally {
            client.close()
        }

        val reopened = createMockAuthClient(fixture.store())
        try {
            val api = AuthApi(reopened)
            val next = assertIs<AuthReply.Granted>(api.login("customer@example.com", "customer-demo")).response
            assertEquals(HttpStatusCode.Unauthorized, reopened.get("users/me") { bearerAuth(revoked.accessToken) }.status)
            assertNull(api.refresh(revoked.refreshToken))
            assertEquals(HttpStatusCode.OK, reopened.get("users/me") { bearerAuth(next.accessToken) }.status)
        } finally {
            reopened.close()
        }
    }

    @Test
    fun registersBothRolesAndLogsInAfterRecreatingMock() = runTest {
        val accounts = MockAccountFixture()
        val password = "test-регистрация"
        val client = createMockAuthClient(accounts.store())
        val ids = try {
            val api = AuthApi(client)
            val customer = assertIs<AuthReply.Granted>(
                api.register("Анна", "New@example.com", password, "customer"),
            ).response
            val contractor = assertIs<AuthReply.Granted>(
                api.register("Алексей", "worker@example.com", password, "contractor"),
            ).response
            val request = (client.engine as MockEngine).requestHistory.first()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v1/auth/register", request.url.encodedPath)
            assertEquals(
                buildJsonObject {
                    put("displayName", "Анна")
                    put("email", "New@example.com")
                    put("password", password)
                    put("role", "customer")
                },
                Json.parseToJsonElement(request.body.toByteArray().decodeToString()),
            )
            assertEquals("customer", customer.user.role)
            assertEquals("contractor", contractor.user.role)
            assertFalse(password in accounts.json.orEmpty())
            listOf(customer.user.id, contractor.user.id)
        } finally {
            client.close()
        }

        val reopened = createMockAuthClient(accounts.store())
        try {
            val api = AuthApi(reopened)
            val customer = assertIs<AuthReply.Granted>(api.login("new@example.com", password)).response
            val contractor = assertIs<AuthReply.Granted>(api.login("worker@example.com", password)).response
            assertEquals(ids, listOf(customer.user.id, contractor.user.id))
            assertEquals(LoginResult.InvalidCredentials, rejected(api.login("new@example.com", "wrong-password")))
            assertEquals(RegisterResult.EmailInUse, rejected(api.register("Анна", " NEW@example.com ", password, "customer")))
        } finally {
            reopened.close()
        }
    }

    @Test
    fun validatesRegistrationFieldsAndLengthBoundaries() = runTest {
        val client = createMockAuthClient(MockAccountFixture().store())
        try {
            val api = AuthApi(client)
            val errors = assertIs<RegisterResult.InvalidFields>(rejected(
                api.register("а".repeat(121), "invalid", "a".repeat(7), "admin"),
            )).fields
            assertEquals(AuthField.entries.toSet(), errors)
            assertIs<AuthReply.Granted>(api.register("А", "min@example.com", "a".repeat(8), "customer"))
            assertIs<AuthReply.Granted>(
                api.register("а".repeat(120), "max@example.com", "a".repeat(128), "contractor"),
            )
            val tooLong = assertIs<RegisterResult.InvalidFields>(rejected(
                api.register("А", "long@example.com", "a".repeat(129), "customer"),
            )).fields
            assertEquals(setOf(AuthField.Password), tooLong)
        } finally {
            client.close()
        }
    }
}

internal class MockAccountFixture {
    private val values = mutableMapOf<String, String>()
    val json: String? get() = values["accounts_v1"]
    fun store() = MockAuthStore(readJson = { values[it] }, writeJson = { key, value -> values[key] = value })
}
