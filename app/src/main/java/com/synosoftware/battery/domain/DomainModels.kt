package com.synosoftware.battery.domain

enum class EvidenceGrade {
    MEASURED,
    ESTIMATED,
    INFERRED,
    EXPERIMENTAL,
}

/** Ordered from least to most stress, so two levels compare with `<` and `maxOf`. */
enum class StressLevel {
    GOOD,
    NORMAL,
    HIGH_STRESS,
    SEVERE_STRESS,
}

enum class ChargingSource {
    /** On battery: no charger is connected. */
    NONE,

    /** A connected charger of a kind the app does not know. */
    UNKNOWN,
    USB,
    AC,
    WIRELESS,
    DOCK,
}

enum class ChargingState {
    UNKNOWN,
    CHARGING,

    /** On the charger, while the phone holds the charge back: for heat, or for its own limit. */
    PAUSED,
    DISCHARGING,
    FULL,
}

/** The battery's state as Android judges it. */
enum class BatteryCondition {
    GOOD,
    COLD,
    OVERHEATED,
    OVER_VOLTAGE,
    FAILING,
    DEAD,
}

enum class SessionStatus {
    ACTIVE,
    COMPLETED,
    INCOMPLETE,
}

data class BatterySnapshot(
    val timestampMs: Long,
    val levelPercent: Int,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val currentUa: Int?,
    val chargeCounterUah: Int?,
    val chargingSource: ChargingSource,
    val chargingState: ChargingState,
    val cycleCount: Int? = null,
    val condition: BatteryCondition? = null,
    /** Android's own health percent, which it gives to system apps only. */
    val androidHealthPercent: Int? = null,
) {
    /** True while a charger is connected, also when the battery is full or the charge is paused. */
    val isPluggedIn: Boolean
        get() = chargingSource != ChargingSource.NONE

    /** True while charge flows into the battery. */
    val isCharging: Boolean
        get() = chargingState == ChargingState.CHARGING
}

data class ChargeSessionMetrics(
    val startedAtMs: Long,
    val lastSeenAtMs: Long,
    val startLevelPercent: Int,
    val currentLevelPercent: Int,
    val startChargeCounterUah: Int?,
    val currentChargeCounterUah: Int?,
    val maxTemperatureC: Float?,
    val averageTemperatureC: Float?,
    val sampleCount: Int,
    val chargingSource: ChargingSource,
    val status: SessionStatus,
    val timeAbove35Sec: Long = 0L,
    val timeAbove40Sec: Long = 0L,
    val timeAbove43Sec: Long = 0L,
    val timeAbove45Sec: Long = 0L,
    val timeAbove80Sec: Long = 0L,
    val timeAbove85Sec: Long = 0L,
    val timeAbove90Sec: Long = 0L,
    val timeAbove95Sec: Long = 0L,
    val timeWarmAndAbove90Sec: Long = 0L,
    val timeHotAndAbove85Sec: Long = 0L,
    val timeVeryHotAndAbove90Sec: Long = 0L,
    /** The longest time between two readings of the session. */
    val longestGapSec: Long = 0L,
    /** True when the battery was charged between the session before and this one, unseen. */
    val followsMissedCharge: Boolean = false,
    /** Null while no alarm was due, and for sessions recorded before the app kept the result. */
    val alarm: AlarmResult? = null,
    val id: Long = 0L,
)

/** What became of the alarm when a session passed its target. */
data class AlarmResult(
    val targetPercent: Int,
    val timeMs: Long,
    /** False when Android let no notification through. */
    val rang: Boolean,
)

val ChargeSessionMetrics.isActive: Boolean
    get() = status == SessionStatus.ACTIVE

/**
 * True when the readings came close enough together to time what happened between them. A
 * session that is not monitored was sampled: its times are approximate.
 */
val ChargeSessionMetrics.isMonitored: Boolean
    get() = longestGapSec <= MONITORED_GAP_SEC

val ChargeSessionMetrics.durationMs: Long
    get() = (lastSeenAtMs - startedAtMs).coerceAtLeast(0L)

val ChargeSessionMetrics.durationMinutes: Double
    get() = durationMs / 60_000.0

val ChargeSessionMetrics.gainPercent: Int
    get() = (currentLevelPercent - startLevelPercent).coerceAtLeast(0)

enum class DecisionReason {
    HOT_CHARGING,
    WARM_CHARGING,
    HOT_EARLIER,
    WARM_NEAR_FULL,
    NEAR_FULL,
    NEAR_FULL_LONG,
    HOT_ABOVE_85_LONG,
    VERY_HOT_NEAR_FULL_LONG,
    COLD_FAST_CHARGE,
    FAST_CHARGE_HEAT,
    FAST_CHARGE_NEAR_FULL,
    PAUSED,
    HOT_ON_BATTERY,
    ON_BATTERY,
    TEMPERATURE_UNAVAILABLE,
    REASONABLE,
}

enum class DecisionAction {
    /** The phone is on battery, and nothing needs doing. */
    NONE,
    UNPLUG_NOW,
    UNPLUG,
    UNPLUG_IF_NOT_NEEDED,
    SLOW_CHARGE_COLD,
    COOL,
    COOL_OR_UNPLUG,
    AVOID_FULL,
    CONTINUE,
}

data class BatteryDecision(
    val stress: StressLevel,
    val reason: DecisionReason,
    val action: DecisionAction,
    /** Null when no rate predicts it, and 0 at or above the target. */
    val timeToTargetMinutes: Int?,
    val timeToFullMinutes: Int?,
)
