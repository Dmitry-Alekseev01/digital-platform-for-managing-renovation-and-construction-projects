package com.supikashi.diplom.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.supikashi.diplom.resources.Res
import com.supikashi.diplom.resources.exo2
import com.supikashi.diplom.resources.unbounded
import org.jetbrains.compose.resources.Font

internal val HeroGradient = listOf(Color(0xFFD6E8D5), Color(0xFFE9EFDF), Color(0xFFF0E1CA))

private val colors = lightColorScheme(
    primary = Color(0xFF3F6548),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF3E9),
    onPrimaryContainer = Color(0xFF253229),
    background = Color(0xFFF9FAF5),
    onBackground = Color(0xFF253229),
    surface = Color(0xFFF9FAF5),
    onSurface = Color(0xFF253229),
    onSurfaceVariant = Color(0xFF526657),
    outlineVariant = Color(0xFFDCE5D9),
    error = Color(0xFF8E302B),
)

@Composable
internal fun DiplomTheme(content: @Composable () -> Unit) {
    val body = FontFamily(Font(Res.font.exo2))
    val accent = FontFamily(Font(Res.font.unbounded, FontWeight.SemiBold))
    val base = Typography()
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(
            displayLarge = base.displayLarge.copy(fontFamily = accent),
            displayMedium = base.displayMedium.copy(fontFamily = accent),
            displaySmall = base.displaySmall.copy(fontFamily = accent),
            headlineLarge = base.headlineLarge.copy(fontFamily = accent),
            headlineMedium = base.headlineMedium.copy(fontFamily = accent),
            headlineSmall = base.headlineSmall.copy(fontFamily = accent),
            titleLarge = base.titleLarge.copy(fontFamily = accent),
            titleMedium = base.titleMedium.copy(fontFamily = body),
            titleSmall = base.titleSmall.copy(fontFamily = body),
            bodyLarge = base.bodyLarge.copy(fontFamily = body),
            bodyMedium = base.bodyMedium.copy(fontFamily = body),
            bodySmall = base.bodySmall.copy(fontFamily = body),
            labelLarge = base.labelLarge.copy(fontFamily = body),
            labelMedium = base.labelMedium.copy(fontFamily = body),
            labelSmall = base.labelSmall.copy(fontFamily = body),
        ),
        content = content,
    )
}
