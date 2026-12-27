package com.synosoftware.battery.domain

/** What was hardest on the battery in one charge or in one day of charging. */
enum class ChargingIssue {
    VERY_HOT,
    HOT_LONG,
    HOT,
    NEAR_FULL_LONG,
    NONE,
}

data class ChargingSummary(
    val issue: ChargingIssue,
    /** Null when no session has a temperature. */
    val maxTemperatureC: Float?,
    val hotSec: Long,
    val above90Sec: Long,
    /** True when a sampled session is among them, so the times are known only roughly. */
    val isApproximate: Boolean,
)

/** Judges the highest temperature first, because a short charge at 45 °C is hard on the battery too. */
fun summarize(sessions: List<ChargeSessionMetrics>): ChargingSummary {
    val maxTemperatureC = sessions.mapNotNull { it.maxTemperatureC }.maxOrNull()
    val hotSec = sessions.sumOf { it.timeAbove40Sec }
    val above90Sec = sessions.sumOf { it.timeAbove90Sec }
    fun reached(celsius: Float) = maxTemperatureC != null && maxTemperatureC >= celsius

    return ChargingSummary(
        issue = when {
            reached(VERY_HOT_C) -> ChargingIssue.VERY_HOT
            hotSec >= 30 * MINUTE_SEC -> ChargingIssue.HOT_LONG
            reached(HOT_C) -> ChargingIssue.HOT
            above90Sec >= 120 * MINUTE_SEC -> ChargingIssue.NEAR_FULL_LONG
            else -> ChargingIssue.NONE
        },
        maxTemperatureC = maxTemperatureC,
        hotSec = hotSec,
        above90Sec = above90Sec,
        isApproximate = sessions.any { !it.isMonitored },
    )
}

private const val MINUTE_SEC = 60L
