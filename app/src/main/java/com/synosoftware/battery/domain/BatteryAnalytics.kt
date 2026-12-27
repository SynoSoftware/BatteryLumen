package com.synosoftware.battery.domain

import kotlin.math.roundToInt

/** The gauge capacity one useful session gave, and the conditions it ran under. */
data class CapacityPoint(
    val timestampMs: Long,
    val estimatedFullCapacityMah: Double,
    val averageTemperatureC: Float?,
    /** The level halfway between the start and the end of the session. */
    val middleLevelPercent: Int,
)

data class CapacityEstimate(
    val estimatedCapacityMah: Int? = null,
    val likelyRangeMah: IntRange? = null,
    val usefulSessionCount: Int = 0,
    val trend: CapacityTrend = CapacityTrend.MoreSessionsNeeded,
)

fun isCurrentReliable(snapshot: BatterySnapshot): Boolean {
    return snapshot.currentUa != 0 &&
        snapshot.stateOf(Signal.CURRENT) == SignalState.REPORTED &&
        snapshot.chargeCounterUah != null &&
        snapshot.levelPercent > 0
}

/** One point per finished useful session, oldest first. */
fun buildCapacityPoints(sessions: List<ChargeSessionMetrics>, designCapacityMah: Int?): List<CapacityPoint> {
    return sessions
        .filter { it.status == SessionStatus.COMPLETED }
        .mapNotNull { session ->
            (assess(session, designCapacityMah) as? SessionAssessment.Useful)?.let { useful ->
                CapacityPoint(
                    timestampMs = session.lastSeenAtMs,
                    estimatedFullCapacityMah = useful.capacityMah,
                    averageTemperatureC = session.averageTemperatureC,
                    middleLevelPercent = (session.startLevelPercent + session.currentLevelPercent) / 2,
                )
            }
        }
        .sortedBy { it.timestampMs }
}

/**
 * The capacity comes from the newest sessions only. Over the whole history a battery that wears
 * down would keep its old figure for months. [points] must be oldest first.
 */
fun estimateCapacity(points: List<CapacityPoint>): CapacityEstimate {
    if (points.size < MIN_USEFUL_CAPACITY_SESSION_COUNT) {
        return CapacityEstimate(usefulSessionCount = points.size)
    }

    val newest = points.takeLast(NEWEST_CAPACITY_SESSION_COUNT).map { it.estimatedFullCapacityMah }
    return CapacityEstimate(
        estimatedCapacityMah = newest.quantile(0.5).roundToInt(),
        likelyRangeMah = newest.quantile(0.25).roundToInt()..newest.quantile(0.75).roundToInt(),
        usefulSessionCount = points.size,
        trend = capacityTrend(points),
    )
}

const val MIN_USEFUL_CAPACITY_SESSION_COUNT = 3

/** The most useful sessions that one capacity figure rests on. */
const val NEWEST_CAPACITY_SESSION_COUNT = 5
