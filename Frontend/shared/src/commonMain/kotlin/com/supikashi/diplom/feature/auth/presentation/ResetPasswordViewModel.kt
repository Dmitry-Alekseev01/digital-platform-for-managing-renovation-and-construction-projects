package com.supikashi.diplom.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.ResetPasswordResult
import com.supikashi.diplom.feature.auth.domain.isValidNewPassword
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.auth_request_failed
import com.supikashi.diplom.resources.auth_validation_failed
import com.supikashi.diplom.resources.register_invalid_password
import com.supikashi.diplom.resources.reset_password_mismatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

internal data class ResetPasswordUiState(
    val isSubmitting: Boolean = false,
    val completed: Boolean = false,
    val invalidLink: Boolean = false,
    val passwordError: StringResource? = null,
    val repeatError: StringResource? = null,
    val error: StringResource? = null,
)

internal class ResetPasswordViewModel(private val repository: AuthRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(ResetPasswordUiState())
    val state = mutableState.asStateFlow()

    fun onPasswordEdited() {
        mutableState.value = mutableState.value.copy(passwordError = null, repeatError = null, error = null)
    }

    fun onRepeatEdited() {
        mutableState.value = mutableState.value.copy(repeatError = null, error = null)
    }

    fun submit(token: String, password: String, repeat: String) {
        val current = mutableState.value
        if (current.isSubmitting || current.completed || current.invalidLink) return
        val passwordError = Res.string.register_invalid_password.takeUnless { isValidNewPassword(password) }
        val repeatError = Res.string.reset_password_mismatch.takeUnless { repeat == password }
        if (passwordError != null || repeatError != null) {
            mutableState.value = ResetPasswordUiState(passwordError = passwordError, repeatError = repeatError)
            return
        }

        mutableState.value = ResetPasswordUiState(isSubmitting = true)
        viewModelScope.launch {
            mutableState.value = when (repository.resetPassword(token, password)) {
                ResetPasswordResult.Success -> ResetPasswordUiState(completed = true)
                ResetPasswordResult.InvalidLink -> ResetPasswordUiState(invalidLink = true)
                ResetPasswordResult.InvalidPassword -> ResetPasswordUiState(passwordError = Res.string.register_invalid_password)
                ResetPasswordResult.RequestFailed -> ResetPasswordUiState(error = Res.string.auth_request_failed)
                ResetPasswordResult.InvalidFields -> ResetPasswordUiState(error = Res.string.auth_validation_failed)
            }
        }
    }
}
