package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.eye
import com.supikashi.diplom.resources.eye_off
import com.supikashi.diplom.resources.hide_password
import com.supikashi.diplom.resources.show_password
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun AppTextField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    isPassword: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
) {
    val palette = LocalPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var passwordVisible by remember { mutableStateOf(false) }
    val containerColor = when {
        errorMessage != null -> palette.errorTint
        focused -> palette.selected
        else -> palette.actionSurface
    }
    val labelColor = when {
        errorMessage != null -> palette.error
        focused -> palette.accent
        else -> palette.muted
    }
    val fieldHeight = Space.x12 + Space.x2
    val decorator = TextFieldDecorator { innerTextField ->
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = fieldHeight)
                .padding(horizontal = Space.x4, vertical = Space.x3),
            contentAlignment = Alignment.CenterStart,
        ) {
            innerTextField()
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.x2)) {
        Text(label, Modifier.clearAndSetSemantics {}, color = labelColor, style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.fillMaxWidth().background(containerColor, AppShapes.Button),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val editorModifier = Modifier.weight(1f).semantics {
                contentDescription = label
                if (errorMessage != null) error(errorMessage)
                if (isPassword && !passwordVisible) {
                    editableText = AnnotatedString("•".repeat(state.text.length))
                }
            }
            val textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.ink)
            val cursor = SolidColor(if (errorMessage != null) palette.error else palette.accent)

            if (isPassword) {
                BasicSecureTextField(
                    state = state,
                    enabled = enabled,
                    modifier = editorModifier,
                    textStyle = textStyle,
                    keyboardOptions = keyboardOptions.copy(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                    cursorBrush = cursor,
                    interactionSource = interactionSource,
                    decorator = decorator,
                    textObfuscationMode = if (passwordVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                )
                AppIconButton(
                    icon = if (passwordVisible) Res.drawable.eye_off else Res.drawable.eye,
                    label = stringResource(if (passwordVisible) Res.string.hide_password else Res.string.show_password),
                    onClick = { passwordVisible = !passwordVisible },
                    modifier = Modifier.padding(end = Space.x1),
                    enabled = enabled,
                )
            } else {
                BasicTextField(
                    state = state,
                    enabled = enabled,
                    modifier = editorModifier,
                    textStyle = textStyle,
                    keyboardOptions = keyboardOptions,
                    cursorBrush = cursor,
                    interactionSource = interactionSource,
                    decorator = decorator,
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            }
        }
        if (errorMessage != null) {
            Text(errorMessage, color = palette.error, style = MaterialTheme.typography.labelLarge)
        }
    }
}
