package com.supikashi.diplom.feature.auth.data.remote

import com.supikashi.diplom.feature.auth.data.local.StoredSessionUser
import com.supikashi.diplom.feature.auth.data.local.StoredSession
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import kotlin.time.Clock
import io.ktor.client.HttpClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType

internal sealed interface AuthReply<out E> {
    class Granted(val response: AuthResponseDto) : AuthReply<Nothing>
    class Rejected<E>(val reason: E) : AuthReply<E>
}

internal class AuthApi(private val client: HttpClient) {
    suspend fun refresh(refreshToken: String): AuthTokensDto? {
        val response = postJson("auth/refresh", RefreshRequestDto(refreshToken))
        return when (response.status) {
            HttpStatusCode.OK -> response.body<AuthTokensDto>()
            HttpStatusCode.Unauthorized -> null
            else -> response.unexpectedStatus()
        }
    }

    suspend fun logout(accessToken: String, refreshToken: String) {
        val response = postJson("auth/logout", LogoutRequestDto(refreshToken), accessToken)
        if (response.status != HttpStatusCode.NoContent && response.status != HttpStatusCode.Unauthorized) {
            response.unexpectedStatus()
        }
    }

    suspend fun login(email: String, password: String): AuthReply<LoginResult> {
        val response = postJson("auth/login", LoginRequestDto(email, password))
        return if (response.status == HttpStatusCode.OK) AuthReply.Granted(response.body())
        else AuthReply.Rejected(response.loginError())
    }

    suspend fun requestPasswordReset(email: String): ResetRequestResult {
        val response = postJson("auth/password/forgot", ForgotPasswordRequestDto(email))
        return if (response.status == HttpStatusCode.Accepted) ResetRequestResult.Success
        else response.resetRequestError()
    }

    suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult {
        val response = postJson("auth/password/reset", ResetPasswordRequestDto(token, newPassword))
        return if (response.status == HttpStatusCode.NoContent) ResetPasswordResult.Success
        else response.resetPasswordError()
    }

    suspend fun register(displayName: String, email: String, password: String, role: String): AuthReply<RegisterResult> {
        val response = postJson("auth/register", RegisterRequestDto(displayName, email, password, role))
        return if (response.status == HttpStatusCode.Created) AuthReply.Granted(response.body())
        else AuthReply.Rejected(response.registerError())
    }

    private suspend inline fun <reified T> postJson(path: String, body: T, accessToken: String? = null): HttpResponse =
        client.post(path) {
            contentType(ContentType.Application.Json)
            if (accessToken != null) bearerAuth(accessToken)
            setBody(body)
        }
}

internal fun AuthTokensDto.toStoredSession(user: StoredSessionUser, clock: Clock): StoredSession {
    val now = clock.now().epochSeconds
    require(expiresIn > 0 && expiresIn <= Long.MAX_VALUE - now)
    require(accessToken.isNotBlank() && refreshToken.isNotBlank() && tokenType.equals("Bearer", ignoreCase = true))
    return StoredSession(accessToken, refreshToken, tokenType, now + expiresIn, user)
}

internal fun AuthUserDto.toStoredUser() = StoredSessionUser(id, displayName, role)
