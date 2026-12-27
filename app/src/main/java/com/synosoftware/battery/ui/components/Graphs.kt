package com.synosoftware.battery.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.ui.theme.caution

/** What the graphs share: their two text styles, and the parts drawn the same way in each. */
class GraphPen(
    private val measurer: TextMeasurer,
    /** For the names and limits at the edge. */
    val quiet: TextStyle,
    /** For the one figure that the graph is about. */
    val strong: TextStyle,
    private val background: Color,
    private val bad: Color,
) {
    fun widthOf(text: String, style: TextStyle = quiet): Int = measurer.measure(text, style).size.width

    /**
     * Writes [text] at a point. [alignX] and [alignY] say which part of the text stands there:
     * 0 is its left or top edge, 1 its right or bottom edge.
     */
    fun DrawScope.write(text: String, x: Float, y: Float, alignX: Float, alignY: Float, style: TextStyle = quiet) {
        val layout = measurer.measure(text, style, maxLines = 1, softWrap = false)
        drawText(layout, topLeft = Offset(x - layout.size.width * alignX, y - layout.size.height * alignY))
    }

    /** The space left of the plot, which holds [labels]. */
    fun DrawScope.gutter(vararg labels: String): Float = labels.maxOf { widthOf(it) } + 6.dp.toPx()

    /** A tinted zone is where it gets bad. Its name stands above its limit, at the dashed edge. */
    fun DrawScope.badZone(name: String, limit: String, edge: Float, from: Float, to: Float, left: Float) {
        drawRect(bad.copy(alpha = 0.12f), Offset(left, from), Size(size.width - left, to - from))
        drawLine(
            bad,
            Offset(left, edge),
            Offset(size.width, edge),
            1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
        )
        write(name, x = 0f, y = edge, alignX = 0f, alignY = 1f)
        write(limit, x = 0f, y = edge, alignX = 0f, alignY = 0f)
    }

    fun DrawScope.point(center: Offset, color: Color) {
        drawCircle(background, 7.dp.toPx(), center)
        drawCircle(color, 5.dp.toPx(), center)
    }

    /** The level over time: a line, with its area down to [bottom]. */
    fun DrawScope.levelArea(course: List<ChargeReading>, color: Color, bottom: Float, at: (ChargeReading) -> Offset) {
        // A monitored charge has many readings at one level, which would draw as stairs.
        val steps = course.filterIndexed { index, reading ->
            index == 0 || index == course.lastIndex || reading.levelPercent != course[index - 1].levelPercent
        }.map(at)
        val line = linePath(steps)
        val area = linePath(steps).apply {
            lineTo(steps.last().x, bottom)
            lineTo(steps.first().x, bottom)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.45f), color.copy(alpha = 0.08f)), steps.minOf { it.y }, bottom))
        drawPath(line, color, style = roundStroke(3f))
    }
}

fun linePath(points: List<Offset>): Path = Path().apply {
    points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
}

fun DrawScope.roundStroke(width: Float) = Stroke(width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Where [timeMs] lies between the first and the last moment, from 0 to 1. */
fun partOfTime(timeMs: Long, fromMs: Long, toMs: Long): Float {
    return ((timeMs - fromMs).toFloat() / (toMs - fromMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
}

@Composable
fun rememberGraphPen(): GraphPen {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val quiet = MaterialTheme.typography.labelSmall.copy(
        color = scheme.onSurfaceVariant,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.sp,
    )
    val strong = MaterialTheme.typography.labelMedium.copy(color = scheme.onSurface, fontSize = 13.sp, letterSpacing = 0.sp)
    return remember(scheme, measurer) { GraphPen(measurer, quiet, strong, scheme.surfaceContainer, scheme.caution) }
}
