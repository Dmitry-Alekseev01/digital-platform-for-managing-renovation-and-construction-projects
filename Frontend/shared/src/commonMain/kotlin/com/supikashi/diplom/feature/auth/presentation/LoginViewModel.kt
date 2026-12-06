package com.supikashi.diplom.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.LoginResult
import com.supikashi.diplom.feature.auth.domain.invalidLoginFields
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.auth_request_failed
import com.supikashi.diplom.resources.auth_session_write_failed
import com.supikashi.diplom.resources.auth_validation_failed
import com.supikashi.diplom.resources.login_account_restricted
import com.supikashi.diplom.resources.login_invalid_credentials
import com.supikashi.diplom.resources.login_invalid_email
import com.supikashi.diplom.resources.login_required_password
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class LoginViewModel(private val repository: AuthRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(LoginUiState())
    val state = mutableState.asStateFlow()

    fun onFieldEdited(field: AuthField) {
        val current = mutableState.value
        if (current.isSubmitting) return

        mutableState.value = when (field) {
            AuthField.Email -> current.copy(emailError = null, error = null)
            AuthField.Password -> current.copy(passwordError = null, error = null)
            else -> current
        }
    }

    fun submit(email: String, password: String) {
        if (mutableState.value.isSubmitting) return

        val address = email.trim()
        val invalidFields = invalidLoginFields(address, password)
        if (invalidFields.isNotEmpty()) {
            mutableState.value = fieldErrors(invalidFields)
            return
        }

        mutableState.value = LoginUiState(isSubmitting = true)
        viewModelScope.launch {
            mutableState.value = when (val result = repository.login(address, password)) {
                LoginResult.Success -> return@launch
                LoginResult.InvalidCredentials -> LoginUiState(error = Res.string.login_invalid_credentials)
                LoginResult.AccountRestricted -> LoginUiState(error = Res.string.login_account_restricted)
                is LoginResult.InvalidFields -> fieldErrors(result.fields)
                LoginResult.SessionWriteFailed -> LoginUiState(error = Res.string.auth_session_write_failed)
                LoginResult.RequestFailed -> LoginUiState(error = Res.string.auth_request_failed)
            }
        }
    }

    private fun fieldErrors(fields: Set<AuthField>): LoginUiState {
        val emailError = Res.string.login_invalid_email.takeIf { AuthField.Email in fields }
        val passwordError = Res.string.login_required_password.takeIf { AuthField.Password in fields }
        val error = Res.string.auth_validation_failed.takeIf { emailError == null && passwordError == null }
        return LoginUiState(emailError = emailError, passwordError = passwordError, error = error)
    }
}
