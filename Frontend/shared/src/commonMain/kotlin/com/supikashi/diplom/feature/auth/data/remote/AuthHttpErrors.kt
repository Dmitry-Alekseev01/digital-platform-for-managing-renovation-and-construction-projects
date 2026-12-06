package com.supikashi.diplom.feature.auth.data.remote

import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode

internal suspend fun HttpResponse.loginError(): LoginResult = when (status) {
    HttpStatusCode.Unauthorized -> LoginResult.InvalidCredentials
    HttpStatusCode.Forbidden -> if (body<ApiErrorDto>().code == "forbidden") {
        LoginResult.AccountRestricted
    } else unexpectedStatus()
    HttpStatusCode.UnprocessableEntity -> LoginResult.InvalidFields(authFields())
    else -> unexpectedStatus()
}

internal suspend fun HttpResponse.registerError(): RegisterResult = when (status) {
    HttpStatusCode.Conflict -> when (body<ApiErrorDto>().code) {
        "email_already_registered", "resource_conflict" -> RegisterResult.EmailInUse
        else -> RegisterResult.Conflict
    }
    HttpStatusCode.UnprocessableEntity -> RegisterResult.InvalidFields(authFields())
    else -> unexpectedStatus()
}

internal suspend fun HttpResponse.resetRequestError(): ResetRequestResult {
    if (status != HttpStatusCode.UnprocessableEntity) unexpectedStatus()
    return if ("email" in invalidFields()) ResetRequestResult.InvalidEmail else ResetRequestResult.InvalidFields
}

internal suspend fun HttpResponse.resetPasswordError(): ResetPasswordResult = when (status) {
    HttpStatusCode.BadRequest -> ResetPasswordResult.InvalidLink
    HttpStatusCode.UnprocessableEntity -> {
        val fields = invalidFields()
        when {
            "token" in fields -> ResetPasswordResult.InvalidLink
            "newPassword" in fields -> ResetPasswordResult.InvalidPassword
            else -> ResetPasswordResult.InvalidFields
        }
    }
    else -> unexpectedStatus()
}

internal fun HttpResponse.unexpectedStatus(): Nothing = throw ResponseException(this, "Unexpected auth response")

private suspend fun HttpResponse.invalidFields() = body<ValidationErrorDto>().errors.map { it.field }

private suspend fun HttpResponse.authFields() = invalidFields().mapNotNull { field ->
    when (field) {
        "displayName" -> AuthField.DisplayName
        "email" -> AuthField.Email
        "password" -> AuthField.Password
        "role" -> AuthField.Role
        else -> null
    }
}.toSet()
