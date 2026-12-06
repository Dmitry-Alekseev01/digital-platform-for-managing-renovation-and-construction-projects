package com.supikashi.diplom.feature.diagnostics.presentation

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.app.di.AuthServerSettings
import com.supikashi.diplom.app.di.SaveAuthServerResult
import com.supikashi.diplom.core.designsystem.AppTextField
import com.supikashi.diplom.core.designsystem.OptionSlider
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun AuthServerControls(settings: AuthServerSettings = koinInject()) {
    if (!settings.isEditable) return

    val saved by settings.saved.collectAsStateWithLifecycle()
    var useReal by remember { mutableStateOf(saved.useReal) }
    val baseUrl = rememberTextFieldState(saved.baseUrl)
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<SaveAuthServerResult?>(null) }
    val scope = rememberCoroutineScope()

    val mockLabel = stringResource(Res.string.auth_server_mock)
    val realLabel = stringResource(Res.string.auth_server_real)
    val activeServer = settings.active.realBaseUrl ?: mockLabel
    Text(stringResource(Res.string.auth_server_active, activeServer), style = MaterialTheme.typography.bodyMedium)
    OptionSlider(
        options = listOf(mockLabel, realLabel),
        selected = if (useReal) 1 else 0,
        onSelect = { index ->
            if (!isSaving) {
                useReal = index == 1
                error = null
            }
        },
    )
    if (useReal) {
        AppTextField(
            state = baseUrl,
            label = stringResource(Res.string.auth_server_url),
            errorMessage = error?.takeIf { it == SaveAuthServerResult.InvalidUrl }
                ?.let { stringResource(Res.string.auth_server_invalid_url) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false),
            enabled = !isSaving,
        )
    }
    SecondaryButton(
        onClick = {
            val requestedUrl = baseUrl.text.toString()
            isSaving = true
            scope.launch {
                try {
                    val result = settings.save(useReal, requestedUrl)
                    error = result.takeUnless { it == SaveAuthServerResult.Saved }
                    if (result == SaveAuthServerResult.Saved) {
                        baseUrl.setTextAndPlaceCursorAtEnd(settings.saved.value.baseUrl)
                    }
                } finally {
                    isSaving = false
                }
            }
        },
        enabled = !isSaving && (saved.useReal != useReal || (useReal && saved.baseUrl != baseUrl.text.toString())),
    ) {
        Text(stringResource(if (isSaving) Res.string.saving else Res.string.auth_server_save))
    }
    if (error == SaveAuthServerResult.WriteFailed) {
        Text(stringResource(Res.string.auth_server_save_failed), color = MaterialTheme.colorScheme.error)
    }
    if (saved != settings.active) {
        Text(stringResource(Res.string.auth_server_restart), style = MaterialTheme.typography.bodyMedium)
    }
}
