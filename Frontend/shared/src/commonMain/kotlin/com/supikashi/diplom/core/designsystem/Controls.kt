package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = LocalPalette.current
    AppButton(onClick, modifier, enabled, palette.accent, palette.onAccent, border = null, content = content)
}

@Composable
internal fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val palette = LocalPalette.current
    AppButton(onClick, modifier, enabled, palette.actionSurface, palette.ink, border = palette.surfaceBorder, content = content)
}

@Composable
private fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = Space.x12),
        enabled = enabled,
        shape = AppShapes.Button,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor),
        border = border,
        elevation = null,
        contentPadding = PaddingValues(horizontal = Space.x6, vertical = Space.x3),
        content = content,
    )
}

@Composable
internal fun AppIconButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalPalette.current
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(Space.x12).semantics { role = Role.Button },
        shape = CircleShape,
        color = palette.actionSurface,
        border = palette.surfaceBorder,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = label, modifier = Modifier.size(Space.x6), tint = palette.ink)
        }
    }
}

@Composable
internal fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AppShapes.Card,
        color = palette.card,
        border = palette.surfaceBorder,
    ) {
        Column(
            modifier = Modifier.padding(Space.x5),
            verticalArrangement = Arrangement.spacedBy(Space.x3),
            content = content,
        )
    }
}
