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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.domain.VERY_HOT_C
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.temperatureLimitText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.theme.heatScale

private const val SCALE_FROM_C = 20f
private const val SCALE_TO_C = 46f

private fun DrawScope.scaleX(celsius: Float): Float {
    return size.width * ((celsius - SCALE_FROM_C) / (SCALE_TO_C - SCALE_FROM_C)).coerceIn(0f, 1f)
}

/** The temperature now as a needle on the scale from cold to very hot. */
@Composable
fun TemperatureScale(temperatureC: Float, unit: TemperatureUnit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val scale = scheme.heatScale(SCALE_FROM_C, SCALE_TO_C)
    val hotFrom = T(R.string.temperature_hot_from, temperatureLimitText(HOT_C, unit).asString())
    val description = T(R.string.value_pair, temperatureText(temperatureC, unit).asString(), hotFrom)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(18.dp + with(LocalDensity.current) { 14.sp.toDp() })
            .semantics { contentDescription = description },
    ) {
        val unitPx = 1.dp.toPx()
        drawRoundRect(scale, Offset(0f, 5 * unitPx), Size(size.width, 6 * unitPx), CornerRadius(3 * unitPx))
        drawLine(scheme.onSurfaceVariant, Offset(scaleX(HOT_C), 12 * unitPx), Offset(scaleX(HOT_C), 17 * unitPx), 2 * unitPx)
        val needle = Offset(scaleX(temperatureC) - 3.5f * unitPx, 0f)
        drawRoundRect(scheme.background, needle - Offset(1.5f * unitPx, 0f), Size(10 * unitPx, 17 * unitPx), CornerRadius(5 * unitPx))
        drawRoundRect(scheme.onSurface, needle + Offset(0f, unitPx), Size(7 * unitPx, 15 * unitPx), CornerRadius(3.5f * unitPx))
        with(pen) { write(hotFrom, size.width, size.height, alignX = 1f, alignY = 1f) }
    }
}

/** The two temperatures at which the app warns, on the same scale. */
@Composable
fun WarningScale(unit: TemperatureUnit, isOn: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val pen = rememberGraphPen()
    val scale = scheme.heatScale(SCALE_FROM_C, SCALE_TO_C)
    val hot = T(R.string.temperature_hot_at, temperatureLimitText(HOT_C, unit).asString())
    val veryHot = T(R.string.temperature_very_hot_at, temperatureLimitText(VERY_HOT_C, unit).asString())
    val description = T(R.string.value_pair, hot, veryHot)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(18.dp + with(LocalDensity.current) { 38.sp.toDp() })
            .semantics { contentDescription = description },
    ) {
        // The limits stay readable while the warnings are off, because they help to decide.
        val alpha = if (isOn) 1f else 0.4f
        val middle = size.height / 2
        val unitPx = 1.dp.toPx()
        drawRoundRect(scale, Offset(0f, middle - 3 * unitPx), Size(size.width, 6 * unitPx), CornerRadius(3 * unitPx), alpha)
        listOf(HOT_C, VERY_HOT_C).forEach { limit ->
            drawLine(scheme.onSurface, Offset(scaleX(limit), middle - 7 * unitPx), Offset(scaleX(limit), middle + 7 * unitPx), 2 * unitPx, alpha = alpha)
        }
        with(pen) {
            // The second limit is near the right edge, so its text ends there.
            write(hot, scaleX(HOT_C), 0f, alignX = 0.5f, alignY = 0f)
            write(veryHot, size.width, size.height, alignX = 1f, alignY = 1f)
        }
    }
}
