package com.synosoftware.battery.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as AppText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.degreesText
import com.synosoftware.battery.i18n.peakText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heat
import com.synosoftware.battery.ui.theme.heatByHeight
import kotlin.math.abs

/** The level and the temperature of one charge over the same time. A finger reads both at one moment. */
@Composable
fun ChargeCurves(course: List<ChargeReading>, times: TimeTexts, unit: TemperatureUnit) {
    val pen = rememberGraphPen()
    val hot = T(R.string.graph_hot)
    val labels = listOf("100%", hot, degreesText(HOT_C, unit), degreesText(GRAPH_BOTTOM_C, unit))
    val labelWidth = labels.maxOf { pen.widthOf(it) }
    val fromMs = course.first().timeMs
    val toMs = course.last().timeMs
    var touched by remember(fromMs) { mutableStateOf<ChargeReading?>(null) }

    Column(
        Modifier.pointerInput(course, labelWidth) {
            val left = labelWidth + 6.dp.toPx()
            fun touch(x: Float) {
                val part = ((x - left) / (size.width - left - 6.dp.toPx())).coerceIn(0f, 1f)
                val timeMs = fromMs + ((toMs - fromMs) * part).toLong()
                touched = course.minBy { abs(it.timeMs - timeMs) }
            }
            detectTapGestures(onPress = { touch(it.x) })
        }.pointerInput(course, labelWidth) {
            val left = labelWidth + 6.dp.toPx()
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                val part = ((change.position.x - left) / (size.width - left - 6.dp.toPx())).coerceIn(0f, 1f)
                val timeMs = fromMs + ((toMs - fromMs) * part).toLong()
                touched = course.minBy { abs(it.timeMs - timeMs) }
            }
        },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardTitle(T(R.string.level_label), Modifier.weight(1f))
            touched?.let { reading ->
                val level = T(R.string.value_pair, times.time(reading.timeMs), T(R.string.value_percent, reading.levelPercent))
                AppText(
                    text = reading.temperatureC
                        ?.let { T(R.string.value_pair, level, temperatureText(it, unit).asString()) }
                        ?: level,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
        LevelCurve(course, pen, labelWidth, touched)
        CardTitle(T(R.string.temperature_label), Modifier.padding(top = 12.dp, bottom = 4.dp))
        val warmth = remember(course) { course.filter { it.temperatureC != null } }
        if (warmth.isEmpty()) {
            QuietLine(T(R.string.temperature_missing))
        } else {
            HeatCurve(warmth, fromMs, toMs, pen, labelWidth, hot, times, unit, touched)
        }
    }
}

private fun DrawScope.timeX(timeMs: Long, fromMs: Long, toMs: Long, left: Float): Float {
    return left + (size.width - left - 6.dp.toPx()) * partOfTime(timeMs, fromMs, toMs)
}

@Composable
private fun LevelCurve(course: List<ChargeReading>, pen: GraphPen, labelWidth: Int, touched: ChargeReading?) {
    val scheme = MaterialTheme.colorScheme
    val color = scheme.heat(NORMAL_C)
    val description = T(R.string.charge_from_to, course.first().levelPercent, course.last().levelPercent)
    Canvas(Modifier.fillMaxWidth().height(142.dp).semantics { contentDescription = description }) {
        val left = labelWidth + 6.dp.toPx()
        fun y(percent: Int) = 6.dp.toPx() + 130.dp.toPx() * (1 - percent / 100f)
        with(pen) {
            listOf(0, 50, 100).forEach { percent ->
                write("$percent%", 0f, y(percent), alignX = 0f, alignY = 0.5f)
                drawLine(scheme.outlineVariant, Offset(left, y(percent)), Offset(size.width, y(percent)), 1.dp.toPx())
            }
            levelArea(course, color, y(0)) { Offset(timeX(it.timeMs, course.first().timeMs, course.last().timeMs, left), y(it.levelPercent)) }
            touched?.let { reading ->
                val x = timeX(reading.timeMs, course.first().timeMs, course.last().timeMs, left)
                drawLine(scheme.onSurface, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                point(Offset(x, y(reading.levelPercent)), color)
            }
        }
    }
}

@Composable
private fun HeatCurve(
    warmth: List<ChargeReading>,
    fromMs: Long,
    toMs: Long,
    pen: GraphPen,
    labelWidth: Int,
    hot: String,
    times: TimeTexts,
    unit: TemperatureUnit,
    touched: ChargeReading?,
) {
    val scheme = MaterialTheme.colorScheme
    val peak = warmth.maxBy { it.temperatureC ?: 0f }
    val peakC = checkNotNull(peak.temperatureC)
    val description = T(R.string.value_pair, times.time(peak.timeMs), temperatureText(peakC, unit).asString())
    val label = peakText(peakC, unit).asString()
    Canvas(Modifier.fillMaxWidth().height(134.dp).semantics { contentDescription = description }) {
        val unitPx = 1.dp.toPx()
        val left = labelWidth + 6 * unitPx
        fun y(celsius: Float) = 18 * unitPx + 92 * unitPx * (1 - partOfHeat(celsius))
        fun at(reading: ChargeReading) = Offset(
            timeX(reading.timeMs, fromMs, toMs, left),
            y(reading.temperatureC ?: GRAPH_BOTTOM_C),
        )
        with(pen) {
            badZone(hot, degreesText(HOT_C, unit), edge = y(HOT_C), from = 4 * unitPx, to = y(HOT_C), left = left)
            write(degreesText(GRAPH_BOTTOM_C, unit), 0f, y(GRAPH_BOTTOM_C), alignX = 0f, alignY = 0.7f)
            drawLine(scheme.outlineVariant, Offset(left, y(GRAPH_BOTTOM_C)), Offset(size.width, y(GRAPH_BOTTOM_C)), unitPx)
            drawPath(linePath(warmth.map(::at)), scheme.heatByHeight(GRAPH_TOP_C, GRAPH_BOTTOM_C, ::y), style = roundStroke(4f))
            point(at(peak), scheme.heat(peakC))

            // Just below the hot limit the figure stands under the line, away from the limit's own text.
            val isBelow = peakC > 33f && peakC < HOT_C
            val half = widthOf(label, strong) / 2f
            write(
                text = label,
                x = at(peak).x.coerceIn(left + half, size.width - half),
                y = at(peak).y + (if (isBelow) 8 else -8) * unitPx,
                alignX = 0.5f,
                alignY = if (isBelow) 0f else 1f,
                style = strong,
            )
            listOf(0f, 0.5f, 1f).forEach { part ->
                val timeMs = fromMs + ((toMs - fromMs) * part).toLong()
                write(times.time(timeMs), timeX(timeMs, fromMs, toMs, left), size.height, alignX = part, alignY = 1f)
            }
            touched?.let { reading ->
                val x = timeX(reading.timeMs, fromMs, toMs, left)
                drawLine(scheme.onSurface, Offset(x, 0f), Offset(x, y(GRAPH_BOTTOM_C)), unitPx)
                reading.temperatureC?.let { point(Offset(x, y(it)), scheme.heat(it)) }
            }
        }
    }
}

/** What is left to draw of a charge whose readings are gone: from which level to which. */
@Composable
fun ChargeSpan(session: ChargeSessionMetrics) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val description = T(R.string.charge_from_to, session.startLevelPercent, session.currentLevelPercent)
    Canvas(Modifier.fillMaxWidth().padding(top = 20.dp).height(56.dp).semantics { contentDescription = description }) {
        val unitPx = 1.dp.toPx()
        val from = size.width * session.startLevelPercent / 100
        val to = size.width * session.currentLevelPercent / 100
        drawRoundRect(scheme.surfaceContainerHigh, size = Size(size.width, 32 * unitPx), cornerRadius = CornerRadius(12 * unitPx))
        drawRoundRect(
            color = scheme.heat(session.maxTemperatureC),
            topLeft = Offset(from, 0f),
            size = Size((to - from).coerceAtLeast(4 * unitPx), 32 * unitPx),
            cornerRadius = CornerRadius(10 * unitPx),
        )
        with(pen) {
            val start = "${session.startLevelPercent}%"
            val end = "${session.currentLevelPercent}%"
            // The two figures never meet, also after a very small charge.
            val endX = to.coerceIn(widthOf(start, strong) + widthOf(end, strong) + 8 * unitPx, size.width)
            val startX = from.coerceIn(0f, endX - widthOf(end, strong) - widthOf(start, strong) - 8 * unitPx)
            write(start, startX, size.height, alignX = 0f, alignY = 1f, style = strong)
            write(end, endX, size.height, alignX = 1f, alignY = 1f, style = strong)
        }
    }
}
