package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.AppTextField
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.PrimaryButton
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.email
import com.supikashi.diplom.resources.recovery_done
import com.supikashi.diplom.resources.recovery_sending
import com.supikashi.diplom.resources.recovery_sent
import com.supikashi.diplom.resources.recovery_submit
import com.supikashi.diplom.resources.recovery_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun RecoveryRoute(onBack: () -> Unit, onDone: () -> Unit, viewModel: RecoveryViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val email = rememberTextFieldState()
    OnAuthFieldEdit(email, viewModel::clearErrors)
    RecoveryScreen(email, state, viewModel::submit, onBack, onDone)
}

@Composable
private fun RecoveryScreen(
    email: TextFieldState,
    state: RecoveryUiState,
    onSubmit: (String) -> Unit,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    FoundationLayout(
        title = stringResource(Res.string.recovery_title),
        headerAction = { AuthBackButton(onBack) },
    ) {
        if (state.linkRequested) {
            Text(
                stringResource(Res.string.recovery_sent),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            PrimaryButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.recovery_done))
            }
        } else {
            AppTextField(
                state = email,
                label = stringResource(Res.string.email),
                enabled = !state.isSubmitting,
                errorMessage = state.emailError?.let { stringResource(it) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
            )
            state.error?.let { AuthErrorText(it) }
            PrimaryButton(
                onClick = { onSubmit(email.text.toString()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSubmitting,
            ) {
                Text(stringResource(if (state.isSubmitting) Res.string.recovery_sending else Res.string.recovery_submit))
            }
        }
    }
}

@ScreenPreview
@Composable
private fun RecoveryScreenPreview() {
    DiplomTheme {
        RecoveryScreen(rememberTextFieldState(), RecoveryUiState(), {}, {}, {})
    }
}

@ScreenPreview
@Composable
private fun RecoveryConfirmationPreview() {
    DiplomTheme {
        RecoveryScreen(rememberTextFieldState(), RecoveryUiState(linkRequested = true), {}, {}, {})
    }
}
