package com.supikashi.diplom.feature.home.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.supikashi.diplom.core.designsystem.FoundationHeader
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.getPlatform
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun HomeScreen(onOpenDiagnostics: () -> Unit) {
    FoundationLayout {
        FoundationHeader(
            title = stringResource(Res.string.home_title),
            overline = getPlatform().name,
        )
        Button(
            onClick = onOpenDiagnostics,
            modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth().testTag("open_diagnostics"),
        ) {
            Text(stringResource(Res.string.open_diagnostics))
        }
    }
}
