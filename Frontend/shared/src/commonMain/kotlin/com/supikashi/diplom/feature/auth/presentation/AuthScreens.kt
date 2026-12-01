package com.supikashi.diplom.feature.auth.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.supikashi.diplom.core.designsystem.AppIconButton
import com.supikashi.diplom.core.designsystem.LocalPalette
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.chevron_back
import com.supikashi.diplom.resources.go_back
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OnAuthFieldEdit(state: TextFieldState, onEdit: () -> Unit) {
    val callback by rememberUpdatedState(onEdit)
    LaunchedEffect(state) {
        snapshotFlow { state.text }
            .distinctUntilChanged { previous, current -> previous.contentEquals(current) }
            .drop(1)
            .collect { callback() }
    }
}

@Composable
internal fun AuthErrorText(message: StringResource) {
    Text(
        text = stringResource(message),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = LocalPalette.current.error,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
internal fun AuthBackButton(onBack: () -> Unit) {
    AppIconButton(Res.drawable.chevron_back, stringResource(Res.string.go_back), onBack)
}
