package com.supikashi.diplom.app.session

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.PrimaryButton
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.login_title
import com.supikashi.diplom.resources.saved_login_unavailable
import com.supikashi.diplom.resources.sign_in_again
import com.supikashi.diplom.resources.try_again
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SessionCheckingScreen() {
    Box(Modifier.fillMaxSize())
}

@Composable
internal fun LoginAccessNotice(message: StringResource, onRetry: () -> Unit, onSignInAgain: (() -> Unit)? = null) {
    FoundationLayout(title = stringResource(Res.string.login_title)) {
        Text(stringResource(message))
        PrimaryButton(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.try_again))
        }
        if (onSignInAgain != null) {
            SecondaryButton(onClick = onSignInAgain, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.sign_in_again))
            }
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
private fun LoginAccessNoticePreview() {
    DiplomTheme {
        Surface {
            LoginAccessNotice(Res.string.saved_login_unavailable, onRetry = {}, onSignInAgain = {})
        }
    }
}
