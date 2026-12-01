package com.supikashi.diplom.core.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
private fun SelectionRow(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    role: Role,
    indicator: Color,
    modifier: Modifier = Modifier,
    item: @Composable (Int) -> Unit,
) {
    require(selected in 0 until count)
    val position by animateFloatAsState(selected.toFloat(), tween(100), label = "selection")
    Row(
        modifier = modifier.selectableGroup().drawWithCache {
            val width = size.width / count
            val outline = AppShapes.Capsule.createOutline(Size(width, size.height), layoutDirection, this)
            onDrawBehind {
                val index = if (layoutDirection == LayoutDirection.Rtl) count - 1 - position else position
                translate(left = index * width) { drawOutline(outline, indicator) }
            }
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier.weight(1f).clip(AppShapes.Capsule)
                    .selectable(
                        selected = selected == index,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = role,
                        onClick = { onSelect(index) }
                    )
                    .heightIn(min = Space.x12)
                    .padding(horizontal = Space.x2, vertical = Space.x1),
                contentAlignment = Alignment.Center,
            ) { item(index) }
        }
    }
}

@Composable
internal fun OptionSlider(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val select by rememberUpdatedState(onSelect)
    val direction = LocalLayoutDirection.current
    val drag = Modifier.pointerInput(options.size, direction) {
        detectHorizontalDragGestures { change, _ ->
            change.consume()
            val index = (change.position.x / size.width * options.size).toInt().coerceIn(options.indices)
            select(if (direction == LayoutDirection.Rtl) options.lastIndex - index else index)
        }
    }
    SelectionRow(
        count = options.size,
        selected = selected,
        onSelect = onSelect,
        role = Role.RadioButton,
        indicator = palette.optionIndicator,
        modifier = modifier.fillMaxWidth().clip(AppShapes.Capsule).background(palette.actionSurface)
            .padding(Space.x1).then(drag),
    ) {
        Text(options[it], style = MaterialTheme.typography.labelLarge, color = if (it == selected) palette.accent else palette.muted)
    }
}

internal data class NavItem(val label: String, val icon: DrawableResource)

@Composable
internal fun FloatingNavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    val palette = LocalPalette.current
    Surface(shape = AppShapes.Capsule, color = palette.card, border = palette.surfaceBorder) {
        SelectionRow(
            count = items.size,
            selected = selected,
            onSelect = onSelect,
            role = Role.Tab,
            indicator = palette.selected,
            modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().padding(Space.x1),
        ) { index ->
            val contentColor = if (index == selected) palette.accent else palette.muted
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(painterResource(items[index].icon), null, Modifier.size(Space.x5), tint = contentColor)
                Text(items[index].label, style = MaterialTheme.typography.labelSmall, color = contentColor)
            }
        }
    }
}
