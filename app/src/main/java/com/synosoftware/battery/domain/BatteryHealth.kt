package com.synosoftware.battery.domain

import kotlin.math.abs
import kotlin.math.roundToInt

/** What the health figure tells: how the battery is, or why the figure cannot say. */
sealed interface HealthFinding

enum class HealthVerdict : HealthFinding {
    HOLDS_CHARGE,
    NEARLY_WORN,
    WORN,
    VERY_WORN,
}

/** Why the health figure may be wrong. */
enum class HealthDoubt : HealthFinding {
    /** The gauge returns the design capacity after many cycles, so it probably never learns wear. */
    WEAR_NOT_TRACKED,

    /** The percent does not fit the battery's age, so the design capacity is probably another one. */
    DESIGN_CAPACITY,
}

/** What the app knows about the battery's capacity, from the phone's own fuel gauge. */
data class BatteryHealth(
    /** From the useful sessions, or from the reading now while there are none. */
    val capacityMah: Int? = null,
    /** The useful sessions that [capacityMah] rests on. Null when it is the reading now. */
    val capacitySessionCount: Int? = null,
    /** Null until enough useful sessions exist. */
    val capacityRangeMah: IntRange? = null,
    /** Null without a design capacity, and when the gauge does not track wear. */
    val percent: Int? = null,
    val percentRange: IntRange? = null,
    val trend: CapacityTrend = CapacityTrend.MoreSessionsNeeded,
    /** Charges of the last [MISSED_CHARGE_DAYS] days that no reading saw. */
    val missedChargeCount: Int = 0,
    /** Null before the first reading. */
    val counterState: SignalState? = null,
    val cycleCount: Int? = null,
    val condition: BatteryCondition? = null,
    val androidHealthPercent: Int? = null,
    /** Null without a design capacity. A verdict also waits for enough useful sessions, and a doubt does not. */
    val finding: HealthFinding? = null,
) {
    /** True until the first reading or the first stored figure tells something. */
    val isWaiting: Boolean
        get() = capacityMah == null && counterState == null
}

fun batteryHealth(
    snapshot: BatterySnapshot?,
    estimate: CapacityEstimate?,
    trend: CapacityTrend,
    designCapacityMah: Int?,
    missedChargeCount: Int,
): BatteryHealth {
    fun percentOfDesign(capacityMah: Int): Int? = designCapacityMah?.let { (capacityMah * 100f / it).roundToInt() }

    val capacityMah = estimate?.capacityMah ?: snapshot?.gaugeCapacityMah()?.roundToInt()
    val percent = capacityMah?.let { percentOfDesign(it) }
    val doubt = percent?.let { healthDoubt(it, snapshot?.cycleCount) }
    val showsPercent = doubt != HealthDoubt.WEAR_NOT_TRACKED
    val percentRange = estimate?.rangeMah?.let { range ->
        percentOfDesign(range.first)?.let { low -> percentOfDesign(range.last)?.let { high -> low..high } }
    }

    return BatteryHealth(
        capacityMah = capacityMah,
        capacitySessionCount = estimate?.sessionCount,
        capacityRangeMah = estimate?.rangeMah,
        percent = percent.takeIf { showsPercent },
        percentRange = percentRange.takeIf { showsPercent },
        trend = trend,
        missedChargeCount = missedChargeCount,
        counterState = snapshot?.stateOf(Signal.CHARGE_COUNTER),
        cycleCount = snapshot?.cycleCount,
        condition = snapshot?.condition,
        androidHealthPercent = snapshot?.androidHealthPercent,
        // A figure in doubt gets no verdict.
        finding = doubt ?: percentRange?.let { healthVerdict(it) },
    )
}

/** A range that crosses one of the two lines gets the milder word, because the figure cannot tell the side. */
private fun healthVerdict(percentRange: IntRange): HealthVerdict = when {
    percentRange.last < VERY_WORN_BELOW_PERCENT -> HealthVerdict.VERY_WORN
    percentRange.last < WORN_BELOW_PERCENT -> HealthVerdict.WORN
    percentRange.first < WORN_BELOW_PERCENT -> HealthVerdict.NEARLY_WORN
    else -> HealthVerdict.HOLDS_CHARGE
}

/** The limits are provisional until the gauge test of `specs/plan/stage 0 gauge test.md`. */
private fun healthDoubt(percent: Int, cycleCount: Int?): HealthDoubt? {
    val isUsed = cycleCount != null && cycleCount >= USED_BATTERY_CYCLES
    return when {
        isUsed && abs(percent - 100) <= 2 -> HealthDoubt.WEAR_NOT_TRACKED
        percent > 110 -> HealthDoubt.DESIGN_CAPACITY
        !isUsed && percent < 60 -> HealthDoubt.DESIGN_CAPACITY
        else -> null
    }
}

const val MISSED_CHARGE_DAYS = 14

const val WORN_BELOW_PERCENT = 80
private const val VERY_WORN_BELOW_PERCENT = 70
private const val USED_BATTERY_CYCLES = 200
