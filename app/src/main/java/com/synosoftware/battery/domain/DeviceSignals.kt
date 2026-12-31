package com.synosoftware.battery.domain

import kotlin.math.abs

/** What a phone can report about its battery, in the order the Info screen lists it. */
enum class Signal {
    TEMPERATURE,
    VOLTAGE,
    CURRENT,
    CHARGE_COUNTER,
    CYCLE_COUNT,
    CONDITION,
    ANDROID_HEALTH,
}

enum class SignalState {
    REPORTED,
    MISSING,

    /** The phone gives a number that cannot be right, such as a current in the wrong unit. */
    IMPLAUSIBLE,
}

fun BatterySnapshot.stateOf(signal: Signal): SignalState = when (signal) {
    Signal.TEMPERATURE -> stateOf(temperatureC) { it in PLAUSIBLE_TEMPERATURE_C }
    Signal.VOLTAGE -> stateOf(voltageMv) { it in 2_500..10_000 }
    Signal.CURRENT -> stateOf(currentUa) { isPlausibleCurrent(it) }
    Signal.CHARGE_COUNTER -> stateOf(chargeCounterUah) { counter ->
        if (levelPercent < MIN_COUNTER_LEVEL_PERCENT) counter > 0 else counterCapacityMah(counter) in PLAUSIBLE_CAPACITY_MAH
    }
    Signal.CYCLE_COUNT -> stateOf(cycleCount) { true }
    Signal.CONDITION -> stateOf(condition) { true }
    Signal.ANDROID_HEALTH -> stateOf(androidHealthPercent) { it in 1..100 }
}

/** The temperature as a fact about the battery: null when the phone gives none, or one that cannot be right. */
val BatterySnapshot.plausibleTemperatureC: Float?
    get() = temperatureC?.takeIf { it in PLAUSIBLE_TEMPERATURE_C }

/**
 * The full capacity the fuel gauge implies at this moment, or null when the phone gives no
 * plausible counter or the level is too low to divide by.
 */
fun BatterySnapshot.gaugeCapacityMah(): Double? {
    if (levelPercent < MIN_COUNTER_LEVEL_PERCENT || stateOf(Signal.CHARGE_COUNTER) != SignalState.REPORTED) return null
    return chargeCounterUah?.let { counterCapacityMah(it) }
}

private fun BatterySnapshot.counterCapacityMah(counterUah: Int): Double {
    return counterUah / 1000.0 / (levelPercent / 100.0)
}

/**
 * A phone with its screen on draws tens of thousands of microamperes. A much smaller number
 * comes from a phone that reports milliamperes. No current at all is right only while no charge
 * flows.
 */
private fun BatterySnapshot.isPlausibleCurrent(currentUa: Int): Boolean {
    return abs(currentUa) in 5_000..20_000_000 || (currentUa == 0 && !isCharging)
}

private fun <Value : Any> stateOf(value: Value?, isPlausible: (Value) -> Boolean): SignalState = when {
    value == null -> SignalState.MISSING
    isPlausible(value) -> SignalState.REPORTED
    else -> SignalState.IMPLAUSIBLE
}

val PLAUSIBLE_TEMPERATURE_C = -30f..90f

/** Below this level the whole-percent rounding of the level makes the division too coarse. */
const val MIN_COUNTER_LEVEL_PERCENT = 50
