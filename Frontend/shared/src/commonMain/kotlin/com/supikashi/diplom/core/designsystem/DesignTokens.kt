package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
internal data class DiplomPalette(
    val page: Color,
    val card: Color,
    val actionSurface: Color,
    val outline: Color,
    val accent: Color,
    val onAccent: Color,
    val selected: Color,
    val optionIndicator: Color,
    val ink: Color,
    val muted: Color,
    val error: Color,
    val onError: Color,
    val errorTint: Color,
    val headerEdge: Color,
    val headerMidtone: Color,
    val headerGlow: Color,
) {
    val surfaceBorder = BorderStroke(1.dp, outline)
}

internal val LightPalette = DiplomPalette(
    page = Color(0xFFFAF8F5),
    card = Color.White,
    actionSurface = Color(0xFFF4EFE9),
    outline = Color(0xFFD8CEC4),
    accent = Color(0xFFA04929),
    onAccent = Color.White,
    selected = Color(0xFFF4DECF),
    optionIndicator = Color.White,
    ink = Color(0xFF302A27),
    muted = Color(0xFF6C5F57),
    error = Color(0xFF9A2846),
    onError = Color.White,
    errorTint = Color(0xFFFBE7EC),
    headerEdge = Color(0xFFF6EADB),
    headerMidtone = Color(0xFFEFC4A6),
    headerGlow = Color(0xFFE09A72),
)

internal val DarkPalette = DiplomPalette(
    page = Color(0xFF1A1513),
    card = Color(0xFF28211E),
    actionSurface = Color(0xFF342A25),
    outline = Color(0xFF635146),
    accent = Color(0xFFF2A57E),
    onAccent = Color(0xFF2C160D),
    selected = Color(0xFF55372A),
    optionIndicator = Color(0xFF55372A),
    ink = Color(0xFFF7EDE5),
    muted = Color(0xFFCAB6A9),
    error = Color(0xFFFFA8BA),
    onError = Color(0xFF3B0E1E),
    errorTint = Color(0xFF4E2230),
    headerEdge = Color(0xFF251B17),
    headerMidtone = Color(0xFF442B21),
    headerGlow = Color(0xFF643A2A),
)

internal val LocalPalette = staticCompositionLocalOf { LightPalette }

internal object Space {
    val x1 = 4.dp
    val x2 = 8.dp
    val x3 = 12.dp
    val x4 = 16.dp
    val x5 = 20.dp
    val x6 = 24.dp
    val x8 = 32.dp
    val x10 = 40.dp
    val x12 = 48.dp
}
