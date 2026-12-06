package com.supikashi.diplom.feature.home.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.supikashi.diplom.core.designsystem.*
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HomeScreen(displayName: String, onLogout: () -> Unit, onOpenDiagnostics: () -> Unit) {
    FoundationLayout(title = stringResource(Res.string.home_title), overline = displayName) {
        SecondaryButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.logout))
        }
        SecondaryButton(
            onClick = onOpenDiagnostics,
            modifier = Modifier.testTag("open_diagnostics"),
        ) {
            Text(stringResource(Res.string.diagnostics_title))
        }
    }
}

@ScreenPreview
@Composable
private fun HomeScreenPreview() {
    DiplomTheme {
        HomeScreen(displayName = "Анна", onLogout = {}, onOpenDiagnostics = {})
    }
}
