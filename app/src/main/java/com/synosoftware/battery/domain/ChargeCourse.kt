package com.synosoftware.battery.domain

/** One kept reading of a charge. */
data class ChargeReading(
    val timeMs: Long,
    val levelPercent: Int,
    val temperatureC: Float?,
)

/**
 * The charge from its first moment to its last. The session itself knows both ends, so a charge
 * whose readings are gone, or do not reach its end, still has a course. Readings of another
 * charge are left out.
 */
fun chargeCourse(session: ChargeSessionMetrics, readings: List<ChargeReading>): List<ChargeReading> {
    val kept = readings.filter { it.timeMs in session.startedAtMs..session.lastSeenAtMs }
    val start = ChargeReading(session.startedAtMs, session.startLevelPercent, temperatureC = null)
    val end = ChargeReading(session.lastSeenAtMs, session.currentLevelPercent, temperatureC = null)
    return buildList {
        if (kept.firstOrNull()?.timeMs != start.timeMs) add(start)
        addAll(kept)
        if (last().timeMs != end.timeMs) add(end)
    }
}
