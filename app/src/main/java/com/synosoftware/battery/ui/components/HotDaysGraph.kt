package com.synosoftware.battery.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.degreesText
import com.synosoftware.battery.i18n.peakText
import com.synosoftware.battery.ui.theme.heat

const val GRAPH_BOTTOM_C = 20f
const val GRAPH_TOP_C = 48f

/** Where a temperature stands between the bottom of a graph, 0, and its top, 1. */
fun partOfHeat(celsius: Float): Float = ((celsius - GRAPH_BOTTOM_C) / (GRAPH_TOP_C - GRAPH_BOTTOM_C)).coerceIn(0f, 1f)

/** One bar of [HotDaysGraph]. */
class DayBar(
    /** The first letter of the weekday. */
    val letter: String,
    /** The name and the temperature of the day, shown while a finger is on it. */
    val name: String,
    val maxTemperatureC: Float?,
    /** True when the filter hides every charge of the day. */
    val isFaint: Boolean,
)

/** The hottest moment of each day. A finger names a day through [onTouched], and lifting it picks the day. */
@Composable
fun HotDaysGraph(
    days: List<DayBar>,
    unit: TemperatureUnit,
    description: String,
    touchedIndex: Int?,
    onTouched: (index: Int) -> Unit,
    onPicked: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val hot = T(R.string.graph_hot)
    val hotLimit = degreesText(HOT_C, unit)
    val bottomLabel = degreesText(GRAPH_BOTTOM_C, unit)
    val leftOf = maxOf(pen.widthOf(hot), pen.widthOf(hotLimit), pen.widthOf(bottomLabel))
    val touched by rememberUpdatedState(onTouched)
    val picked by rememberUpdatedState(onPicked)
    val hottest = days.withIndex().maxByOrNull { it.value.maxTemperatureC ?: 0f }?.index
    val named = touchedIndex ?: hottest
    val namedPeakC = named?.let { days[it].maxTemperatureC }
    val namedPeak = namedPeakC?.let { peakText(it, unit).asString() }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .semantics { contentDescription = description }
            .pointerInput(days.size, leftOf) {
                fun touch(x: Float) {
                    val left = leftOf + 6.dp.toPx()
                    touched((((x - left) / (size.width - left)) * days.size).toInt().coerceIn(days.indices))
                }
                detectTapGestures(onPress = { touch(it.x) }, onTap = { picked() })
            }
            .pointerInput(days.size, leftOf) {
                val left = leftOf + 6.dp.toPx()
                detectHorizontalDragGestures(onDragEnd = { picked() }) { change, _ ->
                    change.consume()
                    touched((((change.position.x - left) / (size.width - left)) * days.size).toInt().coerceIn(days.indices))
                }
            },
    ) {
        val unitPx = 1.dp.toPx()
        val left = leftOf + 6 * unitPx
        val bottom = 130 * unitPx
        val top = 18 * unitPx
        val slot = (size.width - left) / days.size
        fun y(celsius: Float) = bottom - (bottom - top) * partOfHeat(celsius)
        fun x(index: Int) = left + (index + 0.5f) * slot

        with(pen) {
            badZone(hot, hotLimit, edge = y(HOT_C), from = 4 * unitPx, to = y(HOT_C), left = left)
            write(bottomLabel, 0f, bottom, alignX = 0f, alignY = 0.7f)
            drawLine(scheme.outlineVariant, Offset(left, bottom), Offset(size.width, bottom), unitPx)
            days.forEachIndexed { index, day ->
                val peak = day.maxTemperatureC
                if (peak != null) {
                    drawRoundRect(
                        color = scheme.heat(peak),
                        topLeft = Offset(x(index) - 5.5f * unitPx, y(peak)),
                        size = Size(11 * unitPx, (bottom - y(peak)).coerceAtLeast(2 * unitPx)),
                        cornerRadius = CornerRadius(4 * unitPx),
                        alpha = if (day.isFaint) 0.2f else 1f,
                    )
                }
                val isToday = index == days.lastIndex
                val style = if (isToday) quiet.copy(color = scheme.onSurface, fontWeight = FontWeight.SemiBold) else quiet
                if (touchedIndex == null) write(day.letter, x(index), size.height, alignX = 0.5f, alignY = 1f, style = style)
            }
            if (named != null && namedPeakC != null && namedPeak != null) {
                val half = widthOf(namedPeak, strong) / 2f
                write(namedPeak, x(named).coerceAtMost(size.width - half), y(namedPeakC) - 3 * unitPx, 0.5f, 1f, strong)
            }
            // The name of the day a finger is on takes the place of the letters.
            touchedIndex?.let { index ->
                val name = days[index].name
                val half = widthOf(name, strong) / 2f
                write(name, x(index).coerceIn(left + half, size.width - half), size.height, 0.5f, 1f, strong)
            }
        }
    }
}
