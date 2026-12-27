package com.synosoftware.battery.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.WORN_BELOW_PERCENT
import com.synosoftware.battery.domain.smoothedCapacityMah
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heat
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The capacity after each charge that counts for health, oldest first. With [designCapacityMah] it
 * stands in percent between "New" and "Worn", and without it in mAh. [showsLine] adds the trend.
 */
@Composable
fun TrendGraph(
    points: List<CapacityPoint>,
    designCapacityMah: Int?,
    showsLine: Boolean,
    times: TimeTexts,
    description: String,
) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val color = scheme.heat(NORMAL_C)
    val new = T(R.string.graph_new)
    val worn = T(R.string.graph_worn)
    val values = remember(points, designCapacityMah) { points.map { it.estimatedFullCapacityMah.inUnit(designCapacityMah) } }
    val line = remember(points, designCapacityMah) { smoothedCapacityMah(points).map { it.inUnit(designCapacityMah) } }
    val axis = remember(values, designCapacityMah) {
        if (designCapacityMah != null) percentAxis(values) else capacityAxis(values)
    }
    val axisLabels = listOf(axis.start, (axis.start + axis.endInclusive) / 2, axis.endInclusive)
        .map { it to T(R.string.value_count, it.toInt()) }
    val leftOf = if (designCapacityMah != null) {
        listOf(new, worn, "100%").maxOf { pen.widthOf(it) }
    } else {
        axisLabels.maxOf { (_, label) -> pen.widthOf(label) }
    }

    Canvas(Modifier.fillMaxWidth().height(176.dp).semantics { contentDescription = description }) {
        val unitPx = 1.dp.toPx()
        val left = leftOf + 6 * unitPx
        val bottom = 150 * unitPx
        val firstMs = points.first().timestampMs
        val lastMs = points.last().timestampMs
        fun y(value: Float) = bottom - 138 * unitPx * (value - axis.start) / (axis.endInclusive - axis.start)
        fun at(index: Int, value: Float) = Offset(
            x = left + 6 * unitPx + (size.width - left - 12 * unitPx) * partOfTime(points[index].timestampMs, firstMs, lastMs),
            y = y(value),
        )
        with(pen) {
            if (designCapacityMah != null) {
                val limit = WORN_BELOW_PERCENT.toFloat()
                badZone(worn, "$WORN_BELOW_PERCENT%", edge = y(limit), from = y(limit), to = bottom, left = left)
                write(new, 0f, y(100f), alignX = 0f, alignY = 1f)
                write("100%", 0f, y(100f), alignX = 0f, alignY = 0f)
                drawLine(scheme.outlineVariant, Offset(left, y(100f)), Offset(size.width, y(100f)), unitPx)
            } else {
                axisLabels.forEach { (value, label) ->
                    write(label, 0f, y(value), alignX = 0f, alignY = 0.5f)
                    drawLine(scheme.outlineVariant, Offset(left, y(value)), Offset(size.width, y(value)), unitPx)
                }
            }
            // Many charges lie close together, so their dots are smaller and fainter.
            val isDense = points.size > 30
            values.forEachIndexed { index, value ->
                drawCircle(
                    color = scheme.onSurface,
                    radius = (if (isDense) 2.5f else 4f) * unitPx,
                    center = at(index, value),
                    alpha = if (isDense) 0.3f else 0.4f,
                )
            }
            if (showsLine) drawPath(linePath(line.mapIndexed(::at)), color, style = roundStroke(4f))

            if (points.size > 1) {
                listOf(0f to left, 0.5f to (left + size.width) / 2, 1f to size.width).forEach { (part, x) ->
                    val timeMs = firstMs + ((lastMs - firstMs) * part).toLong()
                    write(times.shortDay(timeMs), x, size.height, alignX = part, alignY = 1f)
                }
            }
        }
    }
}

private fun Double.inUnit(designCapacityMah: Int?): Float {
    return (if (designCapacityMah != null) this * 100 / designCapacityMah else this).toFloat()
}

/** From below "Worn" to just above "New", or further where a point needs it. */
private fun percentAxis(percents: List<Float>): ClosedFloatingPointRange<Float> {
    return min(70f, floor((percents.min() - 4) / 10) * 10)..max(104f, percents.max() + 4)
}

/** At least 600 mAh high, so the noise of the gauge does not look like a fall. */
private fun capacityAxis(capacitiesMah: List<Float>): ClosedFloatingPointRange<Float> {
    val low = max(0f, floor(capacitiesMah.min() / 100) * 100 - 300)
    val steps = floor((capacitiesMah.max() - low) / 200) + 1
    return low..low + max(600f, steps * 200)
}
