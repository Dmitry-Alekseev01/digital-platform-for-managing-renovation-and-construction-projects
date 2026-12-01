package com.supikashi.diplom.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.RegisterResult
import com.supikashi.diplom.feature.auth.domain.invalidRegistrationFields
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.auth_request_failed
import com.supikashi.diplom.resources.auth_validation_failed
import com.supikashi.diplom.resources.login_invalid_email
import com.supikashi.diplom.resources.register_account_created
import com.supikashi.diplom.resources.register_conflict
import com.supikashi.diplom.resources.register_email_in_use
import com.supikashi.diplom.resources.register_invalid_name
import com.supikashi.diplom.resources.register_invalid_password
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

internal data class RegisterUiState(
    val role: AccountRole = AccountRole.Customer,
    val isSubmitting: Boolean = false,
    val nameError: StringResource? = null,
    val emailError: StringResource? = null,
    val passwordError: StringResource? = null,
    val error: StringResource? = null,
    val focusAttempt: Int = 0,
)

internal class RegisterViewModel(private val repository: AuthRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(RegisterUiState())
    val state = mutableState.asStateFlow()

    fun onFieldEdited(field: AuthField) {
        val current = mutableState.value
        if (current.isSubmitting) return

        mutableState.value = when (field) {
            AuthField.DisplayName -> current.copy(nameError = null, error = null)
            AuthField.Email -> current.copy(emailError = null, error = null)
            AuthField.Password -> current.copy(passwordError = null, error = null)
            AuthField.Role -> current
        }
    }

    fun selectRole(role: AccountRole) {
        if (!mutableState.value.isSubmitting) mutableState.value = mutableState.value.copy(role = role)
    }

    fun submit(name: String, email: String, password: String) {
        val current = mutableState.value
        if (current.isSubmitting) return

        val displayName = name.trim()
        val address = email.trim()
        val blank = RegisterUiState(role = current.role, focusAttempt = current.focusAttempt)
        val fields = invalidRegistrationFields(displayName, address, password)
        if (fields.isNotEmpty()) {
            mutableState.value = blank.withFieldErrors(fields)
            return
        }

        mutableState.value = blank.copy(isSubmitting = true)
        viewModelScope.launch {
            mutableState.value = when (val result = repository.register(displayName, address, password, current.role)) {
                RegisterResult.Success -> return@launch
                RegisterResult.EmailInUse -> blank.copy(
                    emailError = Res.string.register_email_in_use,
                    focusAttempt = blank.focusAttempt + 1,
                )
                is RegisterResult.InvalidFields -> blank.withFieldErrors(result.fields)
                RegisterResult.Conflict -> blank.copy(error = Res.string.register_conflict)
                RegisterResult.SessionWriteFailed -> blank.copy(error = Res.string.register_account_created)
                RegisterResult.RequestFailed -> blank.copy(error = Res.string.auth_request_failed)
            }
        }
    }

    private fun RegisterUiState.withFieldErrors(fields: Set<AuthField>): RegisterUiState {
        val name = Res.string.register_invalid_name.takeIf { AuthField.DisplayName in fields }
        val email = Res.string.login_invalid_email.takeIf { AuthField.Email in fields }
        val password = Res.string.register_invalid_password.takeIf { AuthField.Password in fields }
        return copy(
            nameError = name,
            emailError = email,
            passwordError = password,
            error = Res.string.auth_validation_failed.takeIf {
                AuthField.Role in fields || (name == null && email == null && password == null)
            },
            focusAttempt = focusAttempt + 1,
        )
    }
}
