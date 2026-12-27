package com.synosoftware.battery.i18n

import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import kotlin.math.roundToInt

private fun TemperatureUnit.fromCelsius(celsius: Float): Float = when (this) {
    TemperatureUnit.CELSIUS -> celsius
    TemperatureUnit.FAHRENHEIT -> celsius * 9f / 5f + 32f
}

fun temperatureText(valueC: Float?, unit: TemperatureUnit): UiText {
    if (valueC == null) return TR(R.string.value_na)
    return when (unit) {
        TemperatureUnit.CELSIUS -> TR(R.string.value_temp_c, unit.fromCelsius(valueC))
        TemperatureUnit.FAHRENHEIT -> TR(R.string.value_temp_f, unit.fromCelsius(valueC))
    }
}

/** A step such as 40 °C, which has no decimals. */
fun temperatureLimitText(limitC: Float, unit: TemperatureUnit): UiText = when (unit) {
    TemperatureUnit.CELSIUS -> TR(R.string.value_limit_c, unit.fromCelsius(limitC).roundToInt())
    TemperatureUnit.FAHRENHEIT -> TR(R.string.value_limit_f, unit.fromCelsius(limitC).roundToInt())
}

/** A limit or a rough figure inside a graph, where the unit is clear. */
fun degreesText(celsius: Float, unit: TemperatureUnit): String = "${unit.fromCelsius(celsius).roundToInt()}°"

/** The highest temperature of a graph, as exact as the texts beside it. */
fun peakText(celsius: Float, unit: TemperatureUnit): UiText = TR(R.string.value_degrees, unit.fromCelsius(celsius))
