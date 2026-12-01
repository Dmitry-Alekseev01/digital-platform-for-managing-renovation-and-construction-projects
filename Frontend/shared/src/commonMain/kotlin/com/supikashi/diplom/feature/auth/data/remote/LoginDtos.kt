package com.supikashi.diplom.feature.auth.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal class LoginRequestDto(val email: String, val password: String)

@Serializable
internal class RegisterRequestDto(
    val displayName: String,
    val email: String,
    val password: String,
    val role: String,
)

@Serializable
internal class AuthResponseDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
    val user: AuthUserDto,
) {
    val tokens: AuthTokensDto
        get() = AuthTokensDto(accessToken, refreshToken, tokenType, expiresIn)
}

@Serializable
internal class AuthTokensDto(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
)

@Serializable
internal class ForgotPasswordRequestDto(val email: String)

@Serializable
internal class ResetPasswordRequestDto(val token: String, val newPassword: String)

@Serializable
internal class MessageDto(val message: String)

@Serializable
internal class RefreshRequestDto(val refreshToken: String)

@Serializable
internal class LogoutRequestDto(val refreshToken: String? = null)

@Serializable
internal class AuthUserDto(
    val id: String,
    val displayName: String,
    val role: String,
    val email: String,
    val createdAt: String,
)

@Serializable
internal data class ApiErrorDto(val code: String, val message: String)

@Serializable
internal class ValidationErrorDto(
    val code: String,
    val message: String,
    val errors: List<FieldErrorDto>,
)

@Serializable
internal data class FieldErrorDto(val field: String, val message: String)
