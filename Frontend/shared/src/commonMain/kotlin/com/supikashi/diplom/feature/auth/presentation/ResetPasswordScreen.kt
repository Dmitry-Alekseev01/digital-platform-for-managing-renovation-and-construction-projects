package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.AppTextField
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.PrimaryButton
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.reset_password_invalid_link
import com.supikashi.diplom.resources.reset_password_new
import com.supikashi.diplom.resources.reset_password_repeat
import com.supikashi.diplom.resources.reset_password_request_new
import com.supikashi.diplom.resources.reset_password_submit
import com.supikashi.diplom.resources.reset_password_submitting
import com.supikashi.diplom.resources.reset_password_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun ResetPasswordRoute(
    token: String,
    onBack: () -> Unit,
    onRequestNew: () -> Unit,
    onComplete: () -> Unit,
    viewModel: ResetPasswordViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val password = remember { TextFieldState() }
    val repeat = remember { TextFieldState() }
    OnAuthFieldEdit(password, viewModel::onPasswordEdited)
    OnAuthFieldEdit(repeat, viewModel::onRepeatEdited)
    LaunchedEffect(state.completed) {
        if (state.completed) onComplete()
    }
    ResetPasswordScreen(
        password = password,
        repeat = repeat,
        state = state,
        onSubmit = { newPassword, repeated -> viewModel.submit(token, newPassword, repeated) },
        onBack = onBack,
        onRequestNew = onRequestNew,
    )
}

@Composable
private fun ResetPasswordScreen(
    password: TextFieldState,
    repeat: TextFieldState,
    state: ResetPasswordUiState,
    onSubmit: (String, String) -> Unit,
    onBack: () -> Unit,
    onRequestNew: () -> Unit,
) {
    FoundationLayout(
        title = stringResource(Res.string.reset_password_title),
        headerAction = { AuthBackButton(onBack) },
    ) {
        if (state.invalidLink) {
            AuthErrorText(Res.string.reset_password_invalid_link)
            PrimaryButton(onClick = onRequestNew, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.reset_password_request_new))
            }
        } else {
            AppTextField(
                state = password,
                label = stringResource(Res.string.reset_password_new),
                errorMessage = state.passwordError?.let { stringResource(it) },
                isPassword = true,
                enabled = !state.isSubmitting,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            AppTextField(
                state = repeat,
                label = stringResource(Res.string.reset_password_repeat),
                errorMessage = state.repeatError?.let { stringResource(it) },
                isPassword = true,
                enabled = !state.isSubmitting,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            state.error?.let { AuthErrorText(it) }
            PrimaryButton(
                onClick = { onSubmit(password.text.toString(), repeat.text.toString()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSubmitting && !state.completed,
            ) {
                Text(stringResource(if (state.isSubmitting) Res.string.reset_password_submitting else Res.string.reset_password_submit))
            }
        }
    }
}

@ScreenPreview
@Composable
private fun ResetPasswordScreenPreview() {
    DiplomTheme {
        ResetPasswordScreen(TextFieldState(), TextFieldState(), ResetPasswordUiState(), { _, _ -> }, {}, {})
    }
}

@ScreenPreview
@Composable
private fun InvalidResetLinkPreview() {
    DiplomTheme {
        ResetPasswordScreen(
            TextFieldState(), TextFieldState(), ResetPasswordUiState(invalidLink = true), { _, _ -> }, {}, {},
        )
    }
}
