package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.supikashi.diplom.core.designsystem.*
import com.supikashi.diplom.getPlatform
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LoginScreen(onRegister: () -> Unit, onRecover: () -> Unit, onDemoLogin: () -> Unit, onOpenDiagnostics: () -> Unit) {
    AuthDestinationScreen(Res.string.login_title) {
        PrimaryButton(onClick = onDemoLogin, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.demo_login))
        }
        SecondaryButton(onClick = onRegister, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.open_register))
        }
        SecondaryButton(onClick = onRecover, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.open_recovery))
        }
        SecondaryButton(onClick = onOpenDiagnostics) { Text(stringResource(Res.string.diagnostics_title)) }
    }
}

@Composable
private fun AuthDestinationScreen(
    title: StringResource,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    FoundationLayout(
        title = stringResource(title),
        overline = getPlatform().name,
        headerAction = onBack?.let { back ->
            { AppIconButton(Res.drawable.chevron_back, stringResource(Res.string.go_back), back) }
        },
        content = content,
    )
}

@Composable
internal fun RegisterScreen(onBack: () -> Unit, onDemoRegister: () -> Unit) {
    AuthDestinationScreen(Res.string.register_title, onBack) {
        SecondaryButton(onClick = onDemoRegister) {
            Text(stringResource(Res.string.demo_register))
        }
    }
}

@Composable
internal fun RecoveryScreen(onBack: () -> Unit) {
    AuthDestinationScreen(Res.string.recovery_title, onBack)
}

@ScreenPreview
@Composable
private fun LoginScreenPreview() {
    DiplomTheme {
        LoginScreen(onRegister = {}, onRecover = {}, onDemoLogin = {}, onOpenDiagnostics = {})
    }
}

@ScreenPreview
@Composable
private fun RegisterScreenPreview() {
    DiplomTheme {
        RegisterScreen(onBack = {}, onDemoRegister = {})
    }
}

@ScreenPreview
@Composable
private fun RecoveryScreenPreview() {
    DiplomTheme {
        RecoveryScreen(onBack = {})
    }
}
