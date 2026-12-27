package com.synosoftware.battery.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.domain.VERY_HOT_C
import com.synosoftware.battery.domain.WARM_C

/** The colour of an ordinary battery, for a place that tells no temperature. */
const val NORMAL_C = 29f

/** The colours of a temperature, coldest first. The jumps stand at the steps the advice uses. */
private class HeatRamp(cold: Color, normal: Color, mild: Color, warm: Color, warmEnd: Color, hot: Color, veryHot: Color) {
    val stops = listOf(
        20f to cold,
        28f to normal,
        WARM_C - 0.1f to mild,
        WARM_C to warm,
        HOT_C - 0.1f to warmEnd,
        HOT_C to hot,
        VERY_HOT_C to veryHot,
    )

    fun colorAt(celsius: Float): Color {
        val next = stops.indexOfFirst { (stop, _) -> celsius <= stop }
        if (next == 0) return stops.first().second
        if (next < 0) return stops.last().second
        val (from, fromColor) = stops[next - 1]
        val (to, toColor) = stops[next]
        return lerp(fromColor, toColor, (celsius - from) / (to - from))
    }
}

private val DarkRamp = HeatRamp(HeatDark1, HeatDark2, HeatDark3, HeatDark4, HeatDark5, HeatDark6, HeatDark7)
private val LightRamp = HeatRamp(HeatLight1, HeatLight2, HeatLight3, HeatLight4, HeatLight5, HeatLight6, HeatLight7)

/** Small shapes on a light card need deeper colours, so that each has a contrast of 3 or more. */
private val DeepRamp = HeatRamp(HeatDeep1, HeatDeep2, HeatDeep3, HeatDeep4, HeatDeep5, HeatDeep6, HeatDeep7)

/** For a small shape: a line, a bar or a point. */
fun ColorScheme.heat(celsius: Float?): Color = (if (isDark) DarkRamp else DeepRamp).colorAt(celsius ?: NORMAL_C)

/** For a large surface: the big battery and the light behind it. */
fun ColorScheme.heatGlow(celsius: Float?): Color = (if (isDark) DarkRamp else LightRamp).colorAt(celsius ?: NORMAL_C)

/** Colours a line by its height, where [atC] gives the height of a temperature. */
fun ColorScheme.heatByHeight(topC: Float, bottomC: Float, atC: (Float) -> Float): Brush {
    val stops = (if (isDark) DarkRamp else DeepRamp).stops
        .filter { (celsius, _) -> celsius in bottomC..topC }
        .map { (celsius, color) -> (topC - celsius) / (topC - bottomC) to color }
        .reversed()
    return Brush.verticalGradient(*stops.toTypedArray(), startY = atC(topC), endY = atC(bottomC))
}

/** The whole scale from [fromC] to [toC] as one bar, coldest at the start. */
fun ColorScheme.heatScale(fromC: Float, toC: Float): Brush {
    val stops = (if (isDark) DarkRamp else LightRamp).stops
        .map { (celsius, color) -> (celsius - fromC) / (toC - fromC) to color }
    return Brush.horizontalGradient(*stops.toTypedArray())
}
