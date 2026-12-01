package com.supikashi.diplom.core.designsystem

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

internal object AppShapes {
    val Button: Shape = ContinuousShape(CornerSize(20.dp))
    val Card: Shape = ContinuousShape(CornerSize(28.dp))
    val Header: Shape = ContinuousShape(CornerSize(32.dp), roundTop = false)
    val Capsule: Shape = ContinuousShape(CornerSize(50))
}

private class ContinuousShape(
    private val corner: CornerSize,
    private val roundTop: Boolean = true,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val width = size.width
        val height = size.height
        val verticalLimit = if (roundTop) height / 2f else height
        val radius = corner.toPx(size, density).coerceAtMost(minOf(width / 2f, verticalLimit))
        if (radius <= 0f) return Outline.Rectangle(Rect(Offset.Zero, size))

        val horizontal = CornerEdge(width / 2f, radius)
        val vertical = CornerEdge(verticalLimit, radius)
        val right = Offset(radius, 0f)
        val down = Offset(0f, radius)
        val path = Path().apply {
            moveTo(width, height - vertical.extent * radius)
            continuousCorner(Offset(width, height), -down, -right, vertical, horizontal)
            continuousCorner(Offset(0f, height), right, -down, horizontal, vertical)
            if (roundTop) {
                continuousCorner(Offset.Zero, down, right, vertical, horizontal)
                continuousCorner(Offset(width, 0f), -right, down, horizontal, vertical)
            } else {
                lineTo(0f, 0f)
                lineTo(width, 0f)
            }
            close()
        }
        return Outline.Generic(path)
    }
}

private const val FullCornerExtent = 1.528665f

private class CornerEdge(available: Float, radius: Float) {
    val extent = (available / radius).coerceIn(1f, FullCornerExtent)
    private val expansion = (extent - 1f) / (FullCornerExtent - 1f)
    val outerControl = 0.96f + expansion * (1.088490f - 0.96f)
    val innerControl = 0.82f + expansion * (0.868407f - 0.82f)
}

private fun Path.continuousCorner(
    vertex: Offset,
    entryAxis: Offset,
    exitAxis: Offset,
    entry: CornerEdge,
    exit: CornerEdge,
) {
    fun point(alongEntry: Float, alongExit: Float) = vertex + entryAxis * alongEntry + exitAxis * alongExit

    val start = point(entry.extent, 0f)
    lineTo(start.x, start.y)
    cubicTo(
        point(entry.outerControl, 0f), point(entry.innerControl, 0f), point(0.631494f, 0.0749114f),
    )
    cubicTo(
        point(0.372824f, 0.169060f), point(0.169060f, 0.372824f), point(0.0749114f, 0.631494f),
    )
    cubicTo(
        point(0f, exit.innerControl), point(0f, exit.outerControl), point(0f, exit.extent),
    )
}

private fun Path.cubicTo(control1: Offset, control2: Offset, end: Offset) =
    cubicTo(control1.x, control1.y, control2.x, control2.y, end.x, end.y)
