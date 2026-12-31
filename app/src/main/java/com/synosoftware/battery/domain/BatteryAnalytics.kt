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

/** The gauge capacity of the newest useful sessions. */
data class CapacityEstimate(
    val capacityMah: Int,
    /** The range of their middle half. Null below [MIN_CAPACITY_RANGE_SESSIONS] sessions. */
    val rangeMah: IntRange?,
    val sessionCount: Int,
)

/** One point per useful session, oldest first. */
fun buildCapacityPoints(sessions: List<ChargeSessionMetrics>, designCapacityMah: Int?): List<CapacityPoint> {
    return sessions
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
 * down would keep its old figure for months. [points] must be oldest first. Null without any.
 */
fun estimateCapacity(points: List<CapacityPoint>): CapacityEstimate? {
    if (points.isEmpty()) return null

    val newest = points.takeLast(MAX_CAPACITY_SESSIONS).map { it.estimatedFullCapacityMah }
    return CapacityEstimate(
        capacityMah = newest.quantile(0.5).roundToInt(),
        rangeMah = if (newest.size >= MIN_CAPACITY_RANGE_SESSIONS) {
            newest.quantile(0.25).roundToInt()..newest.quantile(0.75).roundToInt()
        } else {
            null
        },
        sessionCount = newest.size,
    )
}

const val MIN_CAPACITY_RANGE_SESSIONS = 3
private const val MAX_CAPACITY_SESSIONS = 5
