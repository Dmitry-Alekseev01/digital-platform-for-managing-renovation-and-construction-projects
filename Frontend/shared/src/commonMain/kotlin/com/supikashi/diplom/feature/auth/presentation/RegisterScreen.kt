package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.AppTextField
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.LocalPalette
import com.supikashi.diplom.core.designsystem.OptionSlider
import com.supikashi.diplom.core.designsystem.PrimaryButton
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.core.designsystem.Space
import com.supikashi.diplom.feature.auth.domain.AccountRole
import com.supikashi.diplom.feature.auth.domain.AuthField
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.customer
import com.supikashi.diplom.resources.email
import com.supikashi.diplom.resources.password
import com.supikashi.diplom.resources.profile_type
import com.supikashi.diplom.resources.register_back_to_login
import com.supikashi.diplom.resources.register_email_in_use
import com.supikashi.diplom.resources.register_name
import com.supikashi.diplom.resources.register_submit
import com.supikashi.diplom.resources.register_submitting
import com.supikashi.diplom.resources.register_title
import com.supikashi.diplom.resources.worker
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun RegisterRoute(onBack: () -> Unit, viewModel: RegisterViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val name = rememberTextFieldState()
    val email = rememberTextFieldState()
    val password = remember { TextFieldState() }
    OnAuthFieldEdit(name) { viewModel.onFieldEdited(AuthField.DisplayName) }
    OnAuthFieldEdit(email) { viewModel.onFieldEdited(AuthField.Email) }
    OnAuthFieldEdit(password) { viewModel.onFieldEdited(AuthField.Password) }
    RegisterScreen(
        name = name,
        email = email,
        password = password,
        state = state,
        onSelectRole = viewModel::selectRole,
        onSubmit = viewModel::submit,
        onBack = onBack,
    )
}

@Composable
private fun RegisterScreen(
    name: TextFieldState,
    email: TextFieldState,
    password: TextFieldState,
    state: RegisterUiState,
    onSelectRole: (AccountRole) -> Unit,
    onSubmit: (name: String, email: String, password: String) -> Unit,
    onBack: () -> Unit,
) {
    val nameField = remember { RegisterFieldFocus() }
    val emailField = remember { RegisterFieldFocus() }
    val passwordField = remember { RegisterFieldFocus() }
    LaunchedEffect(state.focusAttempt) {
        if (state.focusAttempt == 0) return@LaunchedEffect
        val firstError = when {
            state.nameError != null -> nameField
            state.emailError != null -> emailField
            state.passwordError != null -> passwordField
            else -> return@LaunchedEffect
        }
        firstError.focus.requestFocus()
        firstError.visibility.bringIntoView()
    }

    FoundationLayout(
        title = stringResource(Res.string.register_title),
        headerAction = { AuthBackButton(onBack) },
    ) {
        AppTextField(
            state = name,
            label = stringResource(Res.string.register_name),
            modifier = nameField.modifier,
            errorMessage = state.nameError?.let { stringResource(it) },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        AppTextField(
            state = email,
            label = stringResource(Res.string.email),
            modifier = emailField.modifier,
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
            modifier = passwordField.modifier,
            errorMessage = state.passwordError?.let { stringResource(it) },
            isPassword = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        Column(verticalArrangement = Arrangement.spacedBy(Space.x2)) {
            Text(
                text = stringResource(Res.string.profile_type),
                color = LocalPalette.current.muted,
                style = MaterialTheme.typography.labelLarge,
            )
            val roles = AccountRole.entries
            OptionSlider(
                options = roles.map { role ->
                    stringResource(when (role) {
                        AccountRole.Customer -> Res.string.customer
                        AccountRole.Contractor -> Res.string.worker
                    })
                },
                selected = roles.indexOf(state.role),
                onSelect = { onSelectRole(roles[it]) },
            )
        }
        Column(
            modifier = Modifier.padding(top = Space.x2),
            verticalArrangement = Arrangement.spacedBy(Space.x2),
        ) {
            state.error?.let { AuthErrorText(it) }
            PrimaryButton(
                onClick = { onSubmit(name.text.toString(), email.text.toString(), password.text.toString()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSubmitting,
            ) {
                val label = if (state.isSubmitting) Res.string.register_submitting else Res.string.register_submit
                Text(stringResource(label))
            }
            SecondaryButton(onClick = onBack, modifier = Modifier.fillMaxWidth(), enabled = !state.isSubmitting) {
                Text(stringResource(Res.string.register_back_to_login))
            }
        }
    }
}

private class RegisterFieldFocus {
    val focus = FocusRequester()
    val visibility = BringIntoViewRequester()
    val modifier = Modifier.focusRequester(focus).bringIntoViewRequester(visibility)
}

@ScreenPreview
@Composable
private fun RegisterScreenPreview() {
    DiplomTheme {
        RegisterScreen(
            name = remember { TextFieldState() },
            email = remember { TextFieldState() },
            password = remember { TextFieldState() },
            state = RegisterUiState(),
            onSelectRole = {},
            onSubmit = { _, _, _ -> },
            onBack = {},
        )
    }
}

@ScreenPreview
@Composable
private fun RegisterErrorPreview() {
    DiplomTheme {
        RegisterScreen(
            name = remember { TextFieldState("Анна") },
            email = remember { TextFieldState("customer@example.com") },
            password = remember { TextFieldState("test-password") },
            state = RegisterUiState(emailError = Res.string.register_email_in_use),
            onSelectRole = {},
            onSubmit = { _, _, _ -> },
            onBack = {},
        )
    }
}
