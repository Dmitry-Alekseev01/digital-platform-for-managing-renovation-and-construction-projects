package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.AppTextField
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.PrimaryButton
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.core.designsystem.Space
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.diagnostics_title
import com.supikashi.diplom.resources.email
import com.supikashi.diplom.resources.login_invalid_credentials
import com.supikashi.diplom.resources.login_invalid_email
import com.supikashi.diplom.resources.login_required_password
import com.supikashi.diplom.resources.login_submit
import com.supikashi.diplom.resources.login_submitting
import com.supikashi.diplom.resources.login_title
import com.supikashi.diplom.resources.open_recovery
import com.supikashi.diplom.resources.open_register
import com.supikashi.diplom.resources.password
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

internal data class LoginUiState(
    val isSubmitting: Boolean = false,
    val emailError: StringResource? = null,
    val passwordError: StringResource? = null,
    val error: StringResource? = null,
)

@Composable
internal fun LoginRoute(
    onRegister: () -> Unit,
    onRecover: (() -> Unit)?,
    onOpenDiagnostics: () -> Unit,
    viewModel: LoginViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val email = rememberTextFieldState()
    val password = remember { TextFieldState() }
    OnAuthFieldEdit(email) { viewModel.onFieldEdited(AuthField.Email) }
    OnAuthFieldEdit(password) { viewModel.onFieldEdited(AuthField.Password) }
    LoginScreen(
        email = email,
        password = password,
        state = state,
        onSubmit = viewModel::submit,
        onRegister = onRegister,
        onRecover = onRecover,
        onOpenDiagnostics = onOpenDiagnostics,
    )
}

@Composable
internal fun LoginScreen(
    email: TextFieldState,
    password: TextFieldState,
    state: LoginUiState,
    onSubmit: (email: String, password: String) -> Unit,
    onRegister: () -> Unit,
    onRecover: (() -> Unit)?,
    onOpenDiagnostics: () -> Unit,
) {
    FoundationLayout(title = stringResource(Res.string.login_title)) {
        AppTextField(
            state = email,
            label = stringResource(Res.string.email),
            errorMessage = state.emailError?.let { stringResource(it) },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
        )
        AppTextField(
            state = password,
            label = stringResource(Res.string.password),
            errorMessage = state.passwordError?.let { stringResource(it) },
            isPassword = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Column(
            modifier = Modifier.padding(top = Space.x2),
            verticalArrangement = Arrangement.spacedBy(Space.x2),
        ) {
            state.error?.let { AuthErrorText(it) }
            PrimaryButton(
                onClick = { onSubmit(email.text.toString(), password.text.toString()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSubmitting,
            ) {
                val label = if (state.isSubmitting) Res.string.login_submitting else Res.string.login_submit
                Text(stringResource(label))
            }
            SecondaryButton(onClick = onRegister, modifier = Modifier.fillMaxWidth(), enabled = !state.isSubmitting) {
                Text(stringResource(Res.string.open_register))
            }
            onRecover?.let { recover ->
                SecondaryButton(onClick = recover, modifier = Modifier.fillMaxWidth(), enabled = !state.isSubmitting) {
                    Text(stringResource(Res.string.open_recovery))
                }
            }
        }
        SecondaryButton(onClick = onOpenDiagnostics, enabled = !state.isSubmitting) {
            Text(stringResource(Res.string.diagnostics_title))
        }
    }
}

@ScreenPreview
@Preview(name = "Compact", widthDp = 320, heightDp = 568)
@Composable
private fun LoginScreenPreview() {
    LoginPreview()
}

@ScreenPreview
@Composable
private fun LoginSubmittingPreview() {
    LoginPreview(email = "demo@example.com", password = "test-password", state = LoginUiState(isSubmitting = true))
}

@ScreenPreview
@Composable
private fun LoginFieldErrorsPreview() {
    LoginPreview(
        email = "example.com",
        state = LoginUiState(
            emailError = Res.string.login_invalid_email,
            passwordError = Res.string.login_required_password,
        ),
    )
}

@ScreenPreview
@Composable
private fun LoginErrorPreview() {
    LoginPreview(
        email = "demo@example.com",
        password = "test-password",
        state = LoginUiState(error = Res.string.login_invalid_credentials),
    )
}

@Composable
private fun LoginPreview(email: String = "", password: String = "", state: LoginUiState = LoginUiState()) {
    DiplomTheme {
        LoginScreen(
            email = remember(email) { TextFieldState(email) },
            password = remember(password) { TextFieldState(password) },
            state = state,
            onSubmit = { _, _ -> },
            onRegister = {},
            onRecover = {},
            onOpenDiagnostics = {},
        )
    }
}
