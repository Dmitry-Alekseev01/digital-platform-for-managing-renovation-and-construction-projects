package com.supikashi.diplom.feature.auth.domain

import kotlinx.coroutines.flow.StateFlow

internal enum class AccountRole(val wireName: String) {
    Customer("customer"),
    Contractor("contractor");

    companion object {
        fun fromWireName(value: String): AccountRole? = entries.firstOrNull { it.wireName == value }
    }
}

internal data class SessionUser(val id: String, val displayName: String, val role: AccountRole)

internal sealed interface SessionState {
    data object Checking : SessionState
    data object Guest : SessionState
    data class Active(val user: SessionUser) : SessionState
    data object Unavailable : SessionState
    data object LogoutFailed : SessionState
}

internal enum class AuthField { DisplayName, Email, Password, Role }

internal sealed interface LoginResult {
    data object Success : LoginResult
    data object InvalidCredentials : LoginResult
    data object AccountRestricted : LoginResult
    data class InvalidFields(val fields: Set<AuthField>) : LoginResult
    data object RequestFailed : LoginResult
    data object SessionWriteFailed : LoginResult
}

internal sealed interface RegisterResult {
    data object Success : RegisterResult
    data object EmailInUse : RegisterResult
    data object Conflict : RegisterResult
    data class InvalidFields(val fields: Set<AuthField>) : RegisterResult
    data object RequestFailed : RegisterResult
    data object SessionWriteFailed : RegisterResult
}

internal enum class ResetRequestResult { Success, InvalidEmail, InvalidFields, RequestFailed }

internal enum class ResetPasswordResult { Success, InvalidPassword, InvalidLink, InvalidFields, RequestFailed }

internal interface AuthRepository {
    val session: StateFlow<SessionState>
    suspend fun restoreSession()
    suspend fun logout()
    suspend fun requestPasswordReset(email: String): ResetRequestResult
    suspend fun resetPassword(token: String, newPassword: String): ResetPasswordResult
    suspend fun login(email: String, password: String): LoginResult
    suspend fun register(displayName: String, email: String, password: String, role: AccountRole): RegisterResult
}
