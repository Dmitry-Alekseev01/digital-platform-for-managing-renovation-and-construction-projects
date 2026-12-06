package com.supikashi.diplom.development.auth

import com.supikashi.diplom.feature.auth.data.remote.*
import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.feature.auth.domain.isValidAuthEmail
import com.supikashi.diplom.feature.auth.domain.isValidNewPassword
import com.supikashi.diplom.feature.auth.domain.invalidLoginFields
import com.supikashi.diplom.feature.auth.domain.invalidRegistrationFields
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.uuid.Uuid

internal fun createMockAuthClient(
    store: MockAuthStore,
    clock: Clock = Clock.System,
    responseDelay: Duration = Duration.ZERO,
): HttpClient {
    val server = MockAuthServer(store, clock)
    return createMockHttpClient("https://mock-auth.invalid/api/v1/") {
        addHandler { request ->
            delay(responseDelay)
            val authorization = request.headers[HttpHeaders.Authorization].orEmpty()
            val token = authorization.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7).orEmpty()
            val reply = server.handle(
                request.method,
                request.url.encodedPath,
                token,
                request.body.toByteArray().decodeToString(),
            )
            respond(reply.json, reply.status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }
    }
}

private class MockReply(val status: HttpStatusCode, val json: String)

private class DemoAccount(val user: AuthUserDto, val password: String)

private val demoAccounts = listOf(
    DemoAccount(
        AuthUserDto(
            id = "e1540741-a0aa-4ba1-80ed-c8c101c350c0",
            displayName = "Анна",
            role = "customer",
            email = "customer@example.com",
            createdAt = "2026-01-01T00:00:00Z",
        ),
        password = "customer-demo",
    ),
    DemoAccount(
        AuthUserDto(
            id = "e8f384a9-98d6-4f3a-adcc-f44d37b01358",
            displayName = "Алексей",
            role = "contractor",
            email = "contractor@example.com",
            createdAt = "2026-01-01T00:00:00Z",
        ),
        password = "contractor-demo",
    ),
)

private class MockAuthServer(private val store: MockAuthStore, private val clock: Clock) {
    private val lock = Mutex()
    private val sessions = MockSessions(store, clock, ::findUser)

    suspend fun handle(method: HttpMethod, path: String, token: String, json: String): MockReply = withContext(Dispatchers.IO) {
        lock.withLock {
            when (method to path) {
                HttpMethod.Post to "/api/v1/auth/login" -> login(json)
                HttpMethod.Post to "/api/v1/auth/register" -> register(json)
                HttpMethod.Post to "/api/v1/auth/refresh" -> refresh(json)
                HttpMethod.Post to "/api/v1/auth/logout" -> logout(token, json)
                HttpMethod.Post to "/api/v1/auth/password/forgot" -> requestPasswordReset(json)
                HttpMethod.Post to "/api/v1/auth/password/reset" -> resetPassword(json)
                HttpMethod.Get to "/api/v1/users/me" ->
                    sessions.currentUser(token)?.let { jsonReply(HttpStatusCode.OK, it) } ?: unauthorized()
                else -> routeNotFound()
            }
        }
    }

    private fun refresh(json: String): MockReply {
        val tokens = decode<RefreshRequestDto>(json)?.let { sessions.refresh(it.refreshToken) }
        return tokens?.let { jsonReply(HttpStatusCode.OK, it) } ?: unauthorized()
    }

    private fun logout(token: String, json: String): MockReply {
        val request = if (json.isEmpty()) LogoutRequestDto() else decode<LogoutRequestDto>(json) ?: return unauthorized()
        return if (sessions.logout(token, request.refreshToken)) MockReply(HttpStatusCode.NoContent, "") else unauthorized()
    }

    private fun findUser(id: String): AuthUserDto? =
        store.readAccounts().firstOrNull { it.user.id == id }?.user ?: demoAccounts.firstOrNull { it.user.id == id }?.user

    private fun login(json: String): MockReply {
        val request = decode<LoginRequestDto>(json) ?: return validationError(emptySet())
        val email = request.email.trim()
        val invalidFields = invalidLoginFields(email, request.password)
        if (invalidFields.isNotEmpty()) return validationError(invalidFields)

        val saved = store.readAccounts().firstOrNull { it.user.email.equals(email, ignoreCase = true) }
        val user = if (saved != null) {
            saved.user.takeIf { saved.matches(request.password) }
        } else {
            demoAccounts.firstOrNull { it.user.email.equals(email, ignoreCase = true) && it.password == request.password }?.user
        }
        return if (user != null) authReply(HttpStatusCode.OK, user)
        else mockError(HttpStatusCode.Unauthorized, "invalid_credentials", "Invalid email or password")
    }

    private fun register(json: String): MockReply {
        val request = decode<RegisterRequestDto>(json) ?: return validationError(emptySet())
        val displayName = request.displayName.trim()
        val email = request.email.trim().lowercase()
        val role = AccountRole.fromWireName(request.role)
        val invalidFields = invalidRegistrationFields(displayName, email, request.password)
        if (role == null) return validationError(invalidFields + AuthField.Role)
        if (invalidFields.isNotEmpty()) return validationError(invalidFields)

        val accounts = store.readAccounts()
        if (demoAccounts.any { it.user.email == email } || accounts.any { it.user.email == email }) {
            return mockError(HttpStatusCode.Conflict, "email_already_registered", "Email already registered")
        }

        val user = AuthUserDto(Uuid.random().toString(), displayName, role.wireName, email, clock.now().toString())
        store.writeAccounts(accounts + MockAccount.create(user, request.password))
        return authReply(HttpStatusCode.Created, user)
    }

    private fun requestPasswordReset(json: String): MockReply {
        val email = decode<ForgotPasswordRequestDto>(json)?.email?.trim().orEmpty()
        if (!isValidAuthEmail(email)) return validationError("email")

        val accounts = store.readAccounts()
        val account = accounts.firstOrNull { it.user.email.equals(email, ignoreCase = true) }
            ?: demoAccounts.firstOrNull { it.user.email.equals(email, ignoreCase = true) }
                ?.let { MockAccount.create(it.user, it.password) }
        if (account != null) {
            val reset = MockPasswordReset(Uuid.random().toString(), clock.now().epochSeconds + 30 * 60)
            store.writeAccounts(accounts.filterNot { it.user.id == account.user.id } + account.withPasswordReset(reset))
        }
        return jsonReply(HttpStatusCode.Accepted, MessageDto("If the account exists, a reset link will be sent"))
    }

    private fun resetPassword(json: String): MockReply {
        val request = decode<ResetPasswordRequestDto>(json) ?: return validationError()
        if (!isValidNewPassword(request.newPassword)) return validationError("newPassword")

        val now = clock.now().epochSeconds
        val accounts = store.readAccounts()
        val account = accounts.firstOrNull {
            val reset = it.passwordReset
            reset != null && reset.token == request.token && reset.expiresAt > now
        } ?: return mockError(HttpStatusCode.BadRequest, "invalid_reset_token", "Invalid or expired reset token")
        val updated = MockAccount.create(account.user, request.newPassword)
        store.writeAccounts(accounts.map { if (it.user.id == account.user.id) updated else it })
        return MockReply(HttpStatusCode.NoContent, "")
    }

    private fun authReply(status: HttpStatusCode, user: AuthUserDto): MockReply {
        val tokens = sessions.issue(user.id)
        return jsonReply(status, AuthResponseDto(tokens.accessToken, tokens.refreshToken, tokens.tokenType, tokens.expiresIn, user))
    }
}

private inline fun <reified T> decode(json: String): T? = try {
    Json.decodeFromString<T>(json)
} catch (_: SerializationException) {
    null
}

private inline fun <reified T> jsonReply(status: HttpStatusCode, body: T): MockReply =
    MockReply(status, Json.encodeToString(body))

private fun unauthorized() = mockError(HttpStatusCode.Unauthorized, "unauthorized", "Session is not active")

private fun mockError(status: HttpStatusCode, code: String, message: String): MockReply =
    MockReply(status, Json.encodeToString(ApiErrorDto(code, message)))

private fun routeNotFound() = mockError(HttpStatusCode.NotFound, "not_found", "Route not found")

private fun validationError(fields: Set<AuthField>): MockReply =
    validationError(*fields.map { it.name.replaceFirstChar(Char::lowercaseChar) }.toTypedArray())

private fun validationError(vararg fields: String): MockReply {
    val errors = fields.map { FieldErrorDto(it, "Invalid value") }
    return MockReply(
        HttpStatusCode.UnprocessableEntity,
        Json.encodeToString(ValidationErrorDto("validation_error", "Check the request fields", errors)),
    )
}
