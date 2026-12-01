package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.supikashi.diplom.resources.*
import org.jetbrains.compose.resources.Font

private fun DiplomPalette.applyTo(scheme: ColorScheme) = scheme.copy(
    primary = accent,
    onPrimary = onAccent,
    primaryContainer = selected,
    onPrimaryContainer = ink,
    secondary = muted,
    onSecondary = page,
    secondaryContainer = actionSurface,
    onSecondaryContainer = ink,
    surface = page,
    onSurface = ink,
    onSurfaceVariant = muted,
    surfaceVariant = actionSurface,
    background = page,
    onBackground = ink,
    outline = outline,
    outlineVariant = outline,
    surfaceTint = accent,
    surfaceDim = page,
    surfaceBright = actionSurface,
    surfaceContainerLowest = page,
    surfaceContainerLow = card,
    surfaceContainer = card,
    surfaceContainerHigh = actionSurface,
    surfaceContainerHighest = actionSurface,
    error = error,
    onError = onError,
    errorContainer = errorTint,
    onErrorContainer = error,
)

private val lightColors = LightPalette.applyTo(lightColorScheme())
private val darkColors = DarkPalette.applyTo(darkColorScheme())

@Composable
internal fun DiplomTheme(content: @Composable () -> Unit) {
    val darkTheme = isSystemInDarkTheme()
    val palette = if (darkTheme) DarkPalette else LightPalette
    val colors = if (darkTheme) darkColors else lightColors
    val body = FontFamily(Font(Res.font.exo2))
    val accent = FontFamily(Font(Res.font.unbounded, FontWeight.SemiBold))
    fun style(font: FontFamily, size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = font, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

    val display = style(accent, 30, 38, FontWeight.SemiBold)
    val title = style(accent, 24, 32, FontWeight.SemiBold)
    val section = style(accent, 18, 25, FontWeight.SemiBold)
    val paragraph = style(body, 16, 24)
    val amount = style(body, 20, 26, FontWeight.SemiBold)
    val strong = paragraph.copy(fontWeight = FontWeight.SemiBold)
    val label = style(body, 14, 20, FontWeight.Medium)
    val caption = style(body, 12, 17)

    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = Typography(
                displayLarge = display,
                displayMedium = display,
                displaySmall = display,
                headlineLarge = title,
                headlineMedium = title,
                headlineSmall = section,
                titleLarge = amount,
                titleMedium = section,
                titleSmall = strong,
                bodyLarge = paragraph,
                bodyMedium = paragraph,
                bodySmall = caption,
                labelLarge = label,
                labelMedium = label,
                labelSmall = caption,
            ),
            content = content,
        )
    }
}
