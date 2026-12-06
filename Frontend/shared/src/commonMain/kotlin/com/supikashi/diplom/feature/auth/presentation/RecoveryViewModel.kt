package com.supikashi.diplom.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.supikashi.diplom.feature.auth.domain.AuthRepository
import com.supikashi.diplom.feature.auth.domain.ResetRequestResult
import com.supikashi.diplom.feature.auth.domain.isValidAuthEmail
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.auth_request_failed
import com.supikashi.diplom.resources.auth_validation_failed
import com.supikashi.diplom.resources.login_invalid_email
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

internal data class RecoveryUiState(
    val isSubmitting: Boolean = false,
    val linkRequested: Boolean = false,
    val emailError: StringResource? = null,
    val error: StringResource? = null,
)

internal class RecoveryViewModel(private val repository: AuthRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(RecoveryUiState())
    val state = mutableState.asStateFlow()

    fun clearErrors() {
        val current = mutableState.value
        mutableState.value = current.copy(emailError = null, error = null)
    }

    fun submit(email: String) {
        val current = mutableState.value
        if (current.isSubmitting || current.linkRequested) return

        val address = email.trim()
        if (!isValidAuthEmail(address)) {
            mutableState.value = RecoveryUiState(emailError = Res.string.login_invalid_email)
            return
        }

        mutableState.value = RecoveryUiState(isSubmitting = true)
        viewModelScope.launch {
            mutableState.value = when (repository.requestPasswordReset(address)) {
                ResetRequestResult.Success -> RecoveryUiState(linkRequested = true)
                ResetRequestResult.InvalidEmail -> RecoveryUiState(emailError = Res.string.login_invalid_email)
                ResetRequestResult.RequestFailed -> RecoveryUiState(error = Res.string.auth_request_failed)
                ResetRequestResult.InvalidFields -> RecoveryUiState(error = Res.string.auth_validation_failed)
            }
        }
    }
}
