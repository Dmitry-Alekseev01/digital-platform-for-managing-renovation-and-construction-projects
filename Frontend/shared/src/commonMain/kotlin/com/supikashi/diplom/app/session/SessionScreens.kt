package com.supikashi.diplom.app.session

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.retry_session
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SessionCheckingScreen() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
internal fun SessionUnavailableScreen(onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        SecondaryButton(onClick = onRetry) {
            Text(stringResource(Res.string.retry_session))
        }
    }
}

@ScreenPreview
@Composable
private fun SessionCheckingScreenPreview() {
    DiplomTheme {
        Surface {
            SessionCheckingScreen()
        }
    }
}

@ScreenPreview
@Composable
private fun SessionUnavailableScreenPreview() {
    DiplomTheme {
        Surface {
            SessionUnavailableScreen(onRetry = {})
        }
    }
}
