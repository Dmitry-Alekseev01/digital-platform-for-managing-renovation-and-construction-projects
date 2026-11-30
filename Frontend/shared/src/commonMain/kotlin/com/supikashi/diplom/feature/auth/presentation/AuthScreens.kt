package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.supikashi.diplom.core.designsystem.FoundationHeader
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.getPlatform
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun LoginScreen(onRegister: () -> Unit, onRecover: () -> Unit, onDemoLogin: () -> Unit, onOpenDiagnostics: () -> Unit) {
    AuthDestinationScreen(Res.string.login_title) {
        FilledTonalButton(onClick = onDemoLogin, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.demo_login))
        }
        FilledTonalButton(onClick = onRegister, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.open_register))
        }
        TextButton(onClick = onRecover, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.open_recovery))
        }
        TextButton(onClick = onOpenDiagnostics) { Text(stringResource(Res.string.diagnostics_title)) }
    }
}

@Composable
internal fun AuthDestinationScreen(
    title: StringResource,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    FoundationLayout {
        FoundationHeader(title = stringResource(title), overline = getPlatform().name)
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            content()
            if (onBack != null) TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.go_back))
            }
        }
    }
}
