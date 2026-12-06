package com.supikashi.diplom.development

import com.supikashi.diplom.feature.auth.presentation.AuthBackButton
import com.supikashi.diplom.feature.auth.presentation.AuthErrorText

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.supikashi.diplom.app.navigation.passwordResetUrl
import com.supikashi.diplom.core.designsystem.AppCard
import com.supikashi.diplom.core.designsystem.DiplomTheme
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.core.designsystem.ScreenPreview
import com.supikashi.diplom.core.designsystem.SecondaryButton
import com.supikashi.diplom.development.auth.MockRecoveryEmail
import com.supikashi.diplom.development.auth.MockRecoveryInbox
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.mock_inbox_empty
import com.supikashi.diplom.resources.mock_inbox_load_failed
import com.supikashi.diplom.resources.mock_inbox_open_link
import com.supikashi.diplom.resources.mock_inbox_title
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
internal fun MockRecoveryInboxRoute(
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    inbox: MockRecoveryInbox = koinInject(),
) {
    val mail by produceState<Result<List<MockRecoveryEmail>>?>(null, inbox) {
        value = try {
            Result.success(inbox.read())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    MockRecoveryInboxScreen(mail, onBack) { onOpenLink(passwordResetUrl(it.token)) }
}

@Composable
private fun MockRecoveryInboxScreen(
    mail: Result<List<MockRecoveryEmail>>?,
    onBack: () -> Unit,
    onOpen: (MockRecoveryEmail) -> Unit,
) {
    FoundationLayout(
        title = stringResource(Res.string.mock_inbox_title),
        headerAction = { AuthBackButton(onBack) },
    ) {
        when {
            mail == null -> CircularProgressIndicator()
            mail.isFailure -> AuthErrorText(Res.string.mock_inbox_load_failed)
            else -> {
                val messages = mail.getOrThrow()
                if (messages.isEmpty()) Text(stringResource(Res.string.mock_inbox_empty))
                for (message in messages) {
                    AppCard {
                        Text(message.address)
                        SecondaryButton(onClick = { onOpen(message) }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(Res.string.mock_inbox_open_link))
                        }
                    }
                }
            }
        }
    }
}

@ScreenPreview
@Composable
private fun MockRecoveryInboxPreview() {
    DiplomTheme {
        MockRecoveryInboxScreen(Result.success(listOf(MockRecoveryEmail("demo@example.com", ""))), {}, {})
    }
}
