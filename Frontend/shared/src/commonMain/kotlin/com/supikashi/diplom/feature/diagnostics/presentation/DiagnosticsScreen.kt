package com.supikashi.diplom.feature.diagnostics.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.*
import com.supikashi.diplom.platformName
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun DiagnosticsRoute(
    onBack: () -> Unit,
    onShowcase: () -> Unit,
    onOpenMockInbox: (() -> Unit)?,
    viewModel: DiagnosticsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DiagnosticsScreen(
        state = state,
        onBack = onBack,
        onShowcase = onShowcase,
        onOpenMockInbox = onOpenMockInbox,
        onIncrement = viewModel::increment,
        onReset = viewModel::reset,
        onRetry = viewModel::retry,
        serverControls = { AuthServerControls() },
    )
}

@Composable
internal fun DiagnosticsScreen(
    state: DiagnosticsUiState,
    onBack: () -> Unit,
    onShowcase: () -> Unit,
    onOpenMockInbox: (() -> Unit)?,
    onIncrement: () -> Unit,
    onReset: () -> Unit,
    onRetry: () -> Unit,
    serverControls: @Composable () -> Unit = {},
) {
    FoundationLayout(
        title = stringResource(Res.string.diagnostics_title),
        overline = platformName,
        headerAction = { AppIconButton(Res.drawable.chevron_back, stringResource(Res.string.go_back), onBack, Modifier.testTag("diagnostics_back")) },
    ) {
        SecondaryButton(onClick = onShowcase) { Text(stringResource(Res.string.showcase)) }
        onOpenMockInbox?.let { openInbox ->
            SecondaryButton(onClick = openInbox) { Text(stringResource(Res.string.mock_inbox_title)) }
        }
        serverControls()
        when {
            state.isLoading -> CircularProgressIndicator()
            state.savedCount != null -> {
                Text(
                    stringResource(Res.string.saved_count, state.savedCount),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.testTag("saved_count").semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        state.error?.let { error ->
            val message = stringResource(when (error) {
                DiagnosticsError.Read -> Res.string.read_error
                DiagnosticsError.Write -> Res.string.write_error
            })
            Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            })
            if (state.savedCount == null) {
                PrimaryButton(onClick = onRetry, enabled = !state.isLoading) {
                    Text(stringResource(Res.string.retry))
                }
            }
        }
        PrimaryButton(
            onClick = onIncrement,
            enabled = state.canWrite,
            modifier = Modifier.fillMaxWidth().testTag("increment_counter"),
        ) {
            Text(stringResource(if (state.isWriting) Res.string.saving else Res.string.increment))
        }
        SecondaryButton(
            onClick = onReset,
            enabled = state.canWrite && state.savedCount != 0L,
            modifier = Modifier.fillMaxWidth().testTag("reset_counter"),
        ) {
            Text(stringResource(Res.string.reset))
        }
        HorizontalDivider()
        Text(
            stringResource(Res.string.elapsed_seconds, state.elapsedSeconds),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.testTag("coroutine_ticks"),
        )
    }
}

@ScreenPreview
@Composable
private fun DiagnosticsScreenPreview() {
    DiplomTheme {
        DiagnosticsScreen(
            state = DiagnosticsUiState(isLoading = false, savedCount = 12, elapsedSeconds = 36),
            onBack = {},
            onShowcase = {},
            onOpenMockInbox = {},
            onIncrement = {},
            onReset = {},
            onRetry = {},
        )
    }
}
