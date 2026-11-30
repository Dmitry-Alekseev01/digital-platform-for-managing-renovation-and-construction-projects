package com.supikashi.diplom.feature.diagnostics.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.supikashi.diplom.core.designsystem.FoundationHeader
import com.supikashi.diplom.core.designsystem.FoundationLayout
import com.supikashi.diplom.getPlatform
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun DiagnosticsRoute(onBack: () -> Unit, viewModel: DiagnosticsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    DiagnosticsScreen(state, onBack, viewModel::increment, viewModel::reset, viewModel::retry)
}

@Composable
internal fun DiagnosticsScreen(
    state: DiagnosticsUiState,
    onBack: () -> Unit,
    onIncrement: () -> Unit,
    onReset: () -> Unit,
    onRetry: () -> Unit,
) {
    FoundationLayout {
        FoundationHeader(
            title = stringResource(Res.string.diagnostics_title),
            overline = getPlatform().name,
        )
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("diagnostics_back")) {
                Text(stringResource(Res.string.go_back))
            }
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
                    Button(onClick = onRetry, enabled = !state.isLoading) {
                        Text(stringResource(Res.string.retry))
                    }
                }
            }
            Button(
                onClick = onIncrement,
                enabled = state.canWrite,
                modifier = Modifier.fillMaxWidth().testTag("increment_counter"),
            ) {
                Text(stringResource(if (state.isWriting) Res.string.saving else Res.string.increment))
            }
            TextButton(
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
}
