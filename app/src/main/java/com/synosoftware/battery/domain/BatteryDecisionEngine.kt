package com.synosoftware.battery.domain

import kotlin.math.abs
import kotlin.math.ceil

class BatteryDecisionEngine {
    fun analyze(
        snapshot: BatterySnapshot,
        session: ChargeSessionMetrics?,
        targetPercent: Int,
        estimatedCapacityMah: Double? = null,
        historicalBuckets: List<ChargeRateBucket> = emptyList(),
    ): BatteryDecision {
        val reading = Reading(
            pluggedIn = snapshot.isPluggedIn,
            state = snapshot.chargingState,
            temperatureC = snapshot.temperatureC ?: session?.maxTemperatureC ?: session?.averageTemperatureC,
            levelPercent = snapshot.levelPercent,
            session = session,
            cRate = cRate(snapshot, estimatedCapacityMah),
        )
        val thermalStress = maxOf(heatStress(reading.temperatureC), sessionHeatStress(session))
        val chargeLevelStress = levelStress(reading.levelPercent, reading.pluggedIn)
        val matched = RULES.filter { it.applies(reading) }
        val strongest = matched.maxByOrNull { it.stress }
        val stress = maxOf(thermalStress, chargeLevelStress, strongest?.stress ?: StressLevel.GOOD)

        return BatteryDecision(
            stress = stress,
            // A rule names the reason only when it set the level; otherwise the ladders did.
            reason = strongest?.takeIf { it.stress == stress }?.reason
                ?: ladderReason(reading, thermalStress, chargeLevelStress),
            action = action(
                reading = reading,
                stress = stress,
                targetPercent = targetPercent,
                coldFastCharge = matched.any { it.reason == DecisionReason.COLD_FAST_CHARGE },
            ),
            timeToTargetMinutes = estimateMinutes(reading, snapshot.chargingSource, targetPercent, historicalBuckets),
            timeToFullMinutes = estimateMinutes(reading, snapshot.chargingSource, FULL_PERCENT, historicalBuckets),
        )
    }

    private fun heatStress(celsius: Float?): StressLevel {
        return when {
            celsius == null || celsius < WARM_C -> StressLevel.GOOD
            celsius < HOT_C -> StressLevel.NORMAL
            celsius < TOO_HOT_C -> StressLevel.HIGH_STRESS
            else -> StressLevel.SEVERE_STRESS
        }
    }

    /** Heat the session has already taken, judged by time spent hot and not by one peak reading. */
    private fun sessionHeatStress(session: ChargeSessionMetrics?): StressLevel {
        return when {
            session == null -> StressLevel.GOOD
            session.timeAbove45Sec >= 3 * MINUTE_SEC -> StressLevel.SEVERE_STRESS
            session.timeAbove43Sec >= 10 * MINUTE_SEC -> StressLevel.HIGH_STRESS
            session.timeAbove40Sec >= 30 * MINUTE_SEC -> StressLevel.NORMAL
            else -> StressLevel.GOOD
        }
    }

    /**
     * A high level alone is normal stress at most: every full charge passes it. Wear near full
     * comes with the hours spent there, which the NEAR_FULL_LONG rule of [RULES] judges.
     */
    private fun levelStress(levelPercent: Int, pluggedIn: Boolean): StressLevel {
        val normalFrom = if (pluggedIn) 80 else 95
        return if (levelPercent >= normalFrom) StressLevel.NORMAL else StressLevel.GOOD
    }

    private fun ladderReason(reading: Reading, thermalStress: StressLevel, chargeLevelStress: StressLevel): DecisionReason {
        return when {
            !reading.pluggedIn -> if (reading.atLeast(HOT_C)) DecisionReason.HOT_ON_BATTERY else DecisionReason.ON_BATTERY
            reading.temperatureC == null -> DecisionReason.TEMPERATURE_UNAVAILABLE
            thermalStress > StressLevel.GOOD && thermalStress >= chargeLevelStress -> when {
                reading.atLeast(HOT_C) -> DecisionReason.HOT_CHARGING
                reading.atLeast(WARM_C) -> DecisionReason.WARM_CHARGING
                else -> DecisionReason.HOT_EARLIER
            }
            reading.state == ChargingState.PAUSED -> DecisionReason.PAUSED
            chargeLevelStress > StressLevel.GOOD -> DecisionReason.NEAR_FULL
            else -> DecisionReason.REASONABLE
        }
    }

    private fun action(
        reading: Reading,
        stress: StressLevel,
        targetPercent: Int,
        coldFastCharge: Boolean,
    ): DecisionAction {
        if (!reading.pluggedIn) return if (reading.atLeast(HOT_C)) DecisionAction.COOL else DecisionAction.NONE

        val atTarget = reading.levelPercent >= targetPercent
        return when (stress) {
            StressLevel.SEVERE_STRESS -> DecisionAction.UNPLUG_NOW

            StressLevel.HIGH_STRESS -> when {
                coldFastCharge -> DecisionAction.SLOW_CHARGE_COLD
                reading.atLeast(HOT_C) -> DecisionAction.COOL_OR_UNPLUG
                atTarget -> DecisionAction.UNPLUG
                else -> DecisionAction.AVOID_FULL
            }

            StressLevel.NORMAL -> if (atTarget) DecisionAction.UNPLUG_IF_NOT_NEEDED else DecisionAction.CONTINUE

            StressLevel.GOOD, StressLevel.EXCELLENT -> DecisionAction.CONTINUE
        }
    }

    /** Charge current as a fraction of capacity per hour; null when it cannot be trusted. */
    private fun cRate(snapshot: BatterySnapshot, capacityMah: Double?): Double? {
        val currentUa = snapshot.currentUa ?: return null
        if (capacityMah == null || capacityMah <= 0.0) return null
        if (!snapshot.isCharging || !isCurrentReliable(snapshot)) return null

        val amps = abs(currentUa) / 1_000_000.0
        return amps / (capacityMah / 1000.0)
    }

    /**
     * Adds up the time for each percent still to gain. The rate for a percent comes from the
     * session's own rate in that band, then from this device's history, then from the session's
     * overall rate. Null when none of them gives a rate.
     */
    private fun estimateMinutes(
        reading: Reading,
        plugType: ChargingSource,
        targetPercent: Int,
        buckets: List<ChargeRateBucket>,
    ): Int? {
        if (!reading.pluggedIn) return null
        if (reading.levelPercent >= targetPercent) return 0
        // A paused charge gains nothing, so no rate tells when it reaches the target.
        if (reading.state != ChargingState.CHARGING) return null

        val session = reading.session
        val overallRate = session
            ?.takeIf { it.gainPercent >= 5 && it.durationMinutes >= 5.0 }
            ?.let { it.gainPercent / it.durationMinutes }
        val tempBand = tempBandFor(reading.temperatureC)

        var minutes = 0.0
        for (levelPercent in reading.levelPercent until targetPercent) {
            val rate = session?.let { chargeRateAt(it, levelPercent) }
                ?: buckets.rateAt(levelPercent, plugType, tempBand)
                ?: overallRate
                ?: return null
            minutes += 1.0 / rate
        }

        return ceil(minutes).toInt().coerceAtLeast(1)
    }

    private companion object {
        const val MINUTE_SEC = 60L
    }
}

private class Reading(
    val pluggedIn: Boolean,
    val state: ChargingState,
    val temperatureC: Float?,
    val levelPercent: Int,
    val session: ChargeSessionMetrics?,
    val cRate: Double?,
) {
    fun atLeast(celsius: Float): Boolean = temperatureC != null && temperatureC >= celsius

    fun below(celsius: Float): Boolean = temperatureC != null && temperatureC < celsius

    fun chargesAt(rate: Double): Boolean = cRate != null && cRate >= rate

    fun spent(minutes: Int, counter: (ChargeSessionMetrics) -> Long): Boolean {
        return session != null && counter(session) >= minutes * 60L
    }
}

private class Rule(
    val stress: StressLevel,
    val reason: DecisionReason,
    val applies: Reading.() -> Boolean,
)

/**
 * The conditions that raise stress beyond the temperature and charge-level ladders. The first
 * rule of the highest matching level names the reason, so the order here is the priority.
 * High charge current matters only with cold, heat or a nearly full battery, not alone.
 */
private val RULES = listOf(
    Rule(StressLevel.SEVERE_STRESS, DecisionReason.HOT_CHARGING) { pluggedIn && atLeast(TOO_HOT_C) },
    Rule(StressLevel.SEVERE_STRESS, DecisionReason.HOT_CHARGING) { pluggedIn && atLeast(VERY_HOT_C) && levelPercent >= 90 },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.HOT_CHARGING) { pluggedIn && atLeast(HOT_C) && levelPercent >= 85 },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.WARM_NEAR_FULL) { pluggedIn && atLeast(WARM_C) && levelPercent >= 90 },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.NEAR_FULL_LONG) { spent(minutes = 60) { it.timeAbove90Sec } },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.HOT_ABOVE_85_LONG) { spent(minutes = 10) { it.timeHotAndAbove85Sec } },
    Rule(StressLevel.SEVERE_STRESS, DecisionReason.VERY_HOT_NEAR_FULL_LONG) { spent(minutes = 3) { it.timeVeryHotAndAbove90Sec } },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.COLD_FAST_CHARGE) { chargesAt(0.5) && below(10f) },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.COLD_FAST_CHARGE) { chargesAt(0.5) && below(15f) && levelPercent >= 80 },
    Rule(StressLevel.HIGH_STRESS, DecisionReason.FAST_CHARGE_HEAT) { chargesAt(1.5) && atLeast(WARM_C) },
    Rule(StressLevel.NORMAL, DecisionReason.FAST_CHARGE_NEAR_FULL) { chargesAt(1.0) && levelPercent >= 85 },
)
