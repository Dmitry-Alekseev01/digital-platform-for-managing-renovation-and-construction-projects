package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
internal fun FoundationLayout(
    title: String? = null,
    overline: String? = null,
    headerAction: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing
    var barHeight by remember { mutableIntStateOf(0) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().imePadding()) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title != null) {
                    GradientHeader(title, overline, headerAction)
                } else {
                    Spacer(Modifier.windowInsetsTopHeight(safe))
                }
                Column(
                    modifier = Modifier.windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal))
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .padding(Space.x6),
                    verticalArrangement = Arrangement.spacedBy(Space.x4),
                    content = content,
                )
                if (bottomBar == null) {
                    Spacer(Modifier.windowInsetsBottomHeight(safe))
                } else {
                    Spacer(Modifier.height(with(LocalDensity.current) { barHeight.toDp() }))
                }
            }
            if (bottomBar != null) {
                Box(
                    Modifier.align(Alignment.BottomCenter)
                        .onSizeChanged { barHeight = it.height }
                        .windowInsetsPadding(safe.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                        .padding(horizontal = Space.x4, vertical = Space.x2),
                ) {
                    bottomBar()
                }
            }
        }
    }
}

@Composable
private fun GradientHeader(title: String, overline: String?, action: (@Composable () -> Unit)?) {
    val palette = LocalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(AppShapes.Header)
            .warmHeaderBackground(palette)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(Space.x6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.x6),
    ) {
        action?.invoke()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.x1)) {
            if (overline != null) {
                Text(overline, style = MaterialTheme.typography.labelLarge, color = palette.muted)
            }
            Text(title, style = MaterialTheme.typography.headlineLarge)
        }
    }
}

private fun Modifier.warmHeaderBackground(palette: DiplomPalette) = drawWithCache {
    val side = size.width.coerceAtLeast(1f)
    val gradient = Brush.radialGradient(
        0f to palette.headerGlow,
        0.4f to palette.headerMidtone,
        1f to palette.headerEdge,
        center = Offset(side / 2f, 0f),
        radius = side / 2f,
    )
    onDrawBehind {
        scale(scaleX = 1f, scaleY = size.height / side, pivot = Offset.Zero) {
            drawRect(gradient, size = Size(side, side))
        }
    }
}
