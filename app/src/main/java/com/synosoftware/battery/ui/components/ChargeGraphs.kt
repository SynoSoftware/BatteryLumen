package com.synosoftware.battery.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.i18n.degreesText
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heat
import java.time.LocalDate
import java.time.ZoneId

/** How far one charge came: its level at the start and at the end, with [startTime] and [endTime] below. */
@Composable
fun ChargeProgress(course: List<ChargeReading>, startTime: String, endTime: String) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    // The level keeps one colour: only a temperature changes the colour of a drawing.
    val color = scheme.heat(NORMAL_C)
    val first = course.first()
    val last = course.last()
    val description = T(R.string.charge_from_to, first.levelPercent, last.levelPercent)
    Canvas(Modifier.fillMaxWidth().height(106.dp).semantics { contentDescription = description }) {
        val bottom = 84.dp.toPx()
        val inset = 6.dp.toPx()
        fun at(reading: ChargeReading) = Offset(
            x = inset + (size.width - 2 * inset) * partOfTime(reading.timeMs, first.timeMs, last.timeMs),
            y = bottom - 64.dp.toPx() * reading.levelPercent / 100f,
        )
        with(pen) {
            levelArea(course, color, bottom, ::at)
            drawLine(scheme.outlineVariant, Offset(0f, bottom), Offset(size.width, bottom), 1.dp.toPx())
            point(at(first), color)
            point(at(last), color)
            // Near the bottom line the first figure stands above its point.
            val isLow = first.levelPercent < 28
            val firstY = at(first).y + (if (isLow) -8 else 8).dp.toPx()
            write("${first.levelPercent}%", 0f, firstY, alignX = 0f, alignY = if (isLow) 1f else 0f, style = strong)
            write("${last.levelPercent}%", size.width, at(last).y - 6.dp.toPx(), alignX = 1f, alignY = 1f, style = strong)
            write(startTime, 0f, size.height, alignX = 0f, alignY = 1f)
            write(endTime, size.width, size.height, alignX = 1f, alignY = 1f)
        }
    }
}

/** When the phone charged on [day], and how hot each charge became. */
@Composable
fun DayStrip(charges: List<ChargeSessionMetrics>, day: LocalDate, times: TimeTexts, unit: TemperatureUnit) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val zone = ZoneId.systemDefault()
    val startMs = day.atStartOfDay(zone).toInstant().toEpochMilli()
    val endMs = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val inOrder = charges.sortedBy { it.startedAtMs }
    val description = inOrder.joinToString { charge ->
        val heat = charge.maxTemperatureC?.let { " ${degreesText(it, unit)}" }.orEmpty()
        times.range(charge.startedAtMs, charge.lastSeenAtMs) + heat
    }
    Canvas(Modifier.fillMaxWidth().height(60.dp).semantics { contentDescription = description }) {
        val unitPx = 1.dp.toPx()
        drawRoundRect(scheme.surfaceContainerHigh, Offset(0f, 22 * unitPx), Size(size.width, 16 * unitPx), CornerRadius(8 * unitPx))
        with(pen) {
            var labelsEnd = 0f
            inOrder.forEach { charge ->
                val left = size.width * partOfTime(charge.startedAtMs, startMs, endMs)
                val width = (size.width * partOfTime(charge.lastSeenAtMs, startMs, endMs) - left).coerceAtLeast(8 * unitPx)
                val color = scheme.heat(charge.maxTemperatureC)
                drawRoundRect(color, Offset(left, 20 * unitPx), Size(width, 20 * unitPx), CornerRadius(6 * unitPx))
                val label = charge.maxTemperatureC?.let { degreesText(it, unit) } ?: return@forEach
                val labelWidth = widthOf(label, strong)
                val labelLeft = (left + (width - labelWidth) / 2).coerceIn(0f, size.width - labelWidth)
                // Two short charges close together have room for one figure only.
                if (labelLeft >= labelsEnd) {
                    write(label, labelLeft, 17 * unitPx, alignX = 0f, alignY = 1f, style = strong)
                    labelsEnd = labelLeft + labelWidth + 4 * unitPx
                }
            }
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { part ->
                val hour = (24 * part).toInt().toString().padStart(2, '0')
                write("$hour:00", size.width * part, size.height, alignX = part, alignY = 1f)
            }
        }
    }
}
