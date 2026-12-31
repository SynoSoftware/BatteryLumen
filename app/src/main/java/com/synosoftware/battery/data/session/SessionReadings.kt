package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.domain.HeatWarning
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.TOO_HOT_C
import com.synosoftware.battery.domain.VERY_HOT_C
import com.synosoftware.battery.domain.WARM_C
import com.synosoftware.battery.domain.WARM_NEAR_FULL_WARNING_SEC
import com.synosoftware.battery.domain.plausibleTemperatureC

/** What one battery reading does to the stored sessions. */
internal class ReadingEffect(
    /** The session the reading ended, with its final values. */
    val ended: ChargeSessionEntity?,
    /** The session that runs after the reading. A session the reading started has no id yet. */
    val active: ChargeSessionEntity?,
    /** True when the level passed the target with this reading. */
    val alarmDue: Boolean,
    /** The strongest warning whose condition the session met for the first time with this reading. */
    val heatWarning: HeatWarning? = null,
)

/**
 * The session rules. A session lasts while a charger is connected. [active] is the running
 * session. [lastEndLevelPercent] is the level at which the latest finished session ended; it
 * is read only when [active] is null.
 */
internal fun applyReading(
    active: ChargeSessionEntity?,
    lastEndLevelPercent: Int?,
    snapshot: BatterySnapshot,
    targetPercent: Int,
): ReadingEffect {
    // After a long silence nothing is known about the time between, so the session ends at
    // its last reading and this reading starts from nothing.
    if (active != null && snapshot.timestampMs - active.lastSeenAtMs > SESSION_GAP_MS) {
        val ended = active.endedAtLastReading()
        val next = applyReading(null, ended.currentLevelPercent, snapshot, targetPercent)
        return ReadingEffect(ended, next.active, next.alarmDue, next.heatWarning)
    }
    if (!snapshot.isPluggedIn) return ReadingEffect(ended = active?.finishedBy(snapshot), active = null, alarmDue = false)

    // The alarm rings when the level passes the target, so a target set at or below the present
    // level stays silent. A level that rose since the last session means that it passed unseen.
    val previousLevelPercent = active?.currentLevelPercent ?: lastEndLevelPercent
    val alarmDue = previousLevelPercent != null && previousLevelPercent < targetPercent &&
        snapshot.levelPercent >= targetPercent && active?.lastNotifiedTargetPercent != targetPercent

    val next = active?.sampledBy(snapshot) ?: newSession(
        snapshot = snapshot,
        // A battery gains charge only on a charger, so a level above the one the last session
        // ended at means a charge in between that no reading saw.
        followsMissedCharge = lastEndLevelPercent != null &&
            snapshot.levelPercent >= lastEndLevelPercent + MISSED_CHARGE_GAIN_PERCENT,
    )
    return ReadingEffect(
        ended = null,
        // The result of the alarm is saved once it is known.
        active = if (alarmDue) {
            next.copy(lastNotifiedTargetPercent = targetPercent, alarmAtMs = null, alarmRang = null)
        } else {
            next
        },
        alarmDue = alarmDue,
        heatWarning = heatWarning(before = active, after = next),
    )
}

/** Each condition is met for the first time once in a session, so each warning comes once. */
private fun heatWarning(before: ChargeSessionEntity?, after: ChargeSessionEntity): HeatWarning? {
    fun firstAt(celsius: Float): Boolean {
        return (after.maxTemperatureC ?: return false) >= celsius && (before?.maxTemperatureC ?: 0f) < celsius
    }
    return when {
        firstAt(VERY_HOT_C) -> HeatWarning.VERY_HOT
        firstAt(HOT_C) -> HeatWarning.HOT
        after.timeWarmAndAbove90Sec >= WARM_NEAR_FULL_WARNING_SEC &&
            (before?.timeWarmAndAbove90Sec ?: 0L) < WARM_NEAR_FULL_WARNING_SEC -> HeatWarning.WARM_NEAR_FULL
        else -> null
    }
}

/** True when [snapshot] is worth keeping as a reading of its session, after [previous]. */
internal fun storesSample(previous: ChargeSampleEntity?, snapshot: BatterySnapshot): Boolean {
    return previous == null ||
        snapshot.levelPercent != previous.levelPercent ||
        snapshot.timestampMs - previous.timeMs >= SAMPLE_SPACING_MS
}

internal fun BatterySnapshot.toSample(sessionId: Long) = ChargeSampleEntity(
    sessionId = sessionId,
    timeMs = timestampMs,
    levelPercent = levelPercent,
    chargeCounterUah = chargeCounterUah,
    temperatureC = temperatureC,
    currentUa = currentUa,
    voltageMv = voltageMv,
)

private fun newSession(
    snapshot: BatterySnapshot,
    followsMissedCharge: Boolean,
): ChargeSessionEntity {
    val temperature = snapshot.plausibleTemperatureC
    return ChargeSessionEntity(
        startedAtMs = snapshot.timestampMs,
        lastSeenAtMs = snapshot.timestampMs,
        startLevelPercent = snapshot.levelPercent,
        currentLevelPercent = snapshot.levelPercent,
        startChargeCounterUah = snapshot.chargeCounterUah,
        currentChargeCounterUah = snapshot.chargeCounterUah,
        startTemperatureC = temperature,
        currentTemperatureC = temperature,
        maxTemperatureC = temperature,
        averageTemperatureC = temperature,
        chargingSource = snapshot.chargingSource,
        chargingState = snapshot.chargingState,
        status = SessionStatus.ACTIVE,
        sampleCount = 1,
        timeAbove85Sec = 0L,
        timeAbove90Sec = 0L,
        gainPercent = 0,
        followsMissedCharge = followsMissedCharge,
    )
}

private fun ChargeSessionEntity.sampledBy(snapshot: BatterySnapshot): ChargeSessionEntity {
    val temperature = snapshot.plausibleTemperatureC

    return exposedFor(exposureSecTo(snapshot), snapshot).copy(
        lastSeenAtMs = snapshot.timestampMs,
        currentLevelPercent = snapshot.levelPercent,
        currentChargeCounterUah = snapshot.chargeCounterUah ?: currentChargeCounterUah,
        currentTemperatureC = temperature,
        maxTemperatureC = listOfNotNull(maxTemperatureC, temperature).maxOrNull(),
        averageTemperatureC = averageWith(temperature, snapshot.timestampMs),
        chargingSource = snapshot.chargingSource,
        chargingState = snapshot.chargingState,
        sampleCount = sampleCount + 1,
        gainPercent = (snapshot.levelPercent - startLevelPercent).coerceAtLeast(0),
        longestGapSec = maxOf(longestGapSec, secondsTo(snapshot)),
    )
}

/**
 * The average over time. The open app reads every few seconds and the background job every few
 * minutes, so an average over the readings would count mostly the minutes the app was open. A
 * gap that lacks the temperature at one of its ends leaves the average as it is.
 */
private fun ChargeSessionEntity.averageWith(temperatureC: Float?, timeMs: Long): Float? {
    if (averageTemperatureC == null) return temperatureC
    if (temperatureC == null || currentTemperatureC == null) return averageTemperatureC
    val gapMs = (timeMs - lastSeenAtMs).coerceAtLeast(0L)
    val totalMs = (lastSeenAtMs - startedAtMs).coerceAtLeast(0L) + gapMs
    if (totalMs == 0L) return averageTemperatureC
    val gapAverageC = (currentTemperatureC + temperatureC) / 2
    return averageTemperatureC + (gapAverageC - averageTemperatureC) * gapMs / totalMs
}

/**
 * The first reading on battery ends the session. It gives the session its last level and
 * charge counter. It adds no exposure time and no temperature, because the charger left at an
 * unknown moment before it. The session keeps the charger it charged from.
 */
private fun ChargeSessionEntity.finishedBy(snapshot: BatterySnapshot): ChargeSessionEntity {
    return copy(
        lastSeenAtMs = snapshot.timestampMs,
        endedAtMs = snapshot.timestampMs,
        currentLevelPercent = snapshot.levelPercent,
        currentChargeCounterUah = snapshot.chargeCounterUah ?: currentChargeCounterUah,
        chargingState = snapshot.chargingState,
        status = SessionStatus.COMPLETED,
        sampleCount = sampleCount + 1,
        gainPercent = (snapshot.levelPercent - startLevelPercent).coerceAtLeast(0),
        longestGapSec = maxOf(longestGapSec, secondsTo(snapshot)),
    )
}

/** A session of one reading tells nothing about a charge, so it is incomplete. */
private fun ChargeSessionEntity.endedAtLastReading(): ChargeSessionEntity {
    return copy(
        endedAtMs = lastSeenAtMs,
        status = if (sampleCount >= 2) SessionStatus.COMPLETED else SessionStatus.INCOMPLETE,
    )
}

private fun ChargeSessionEntity.secondsTo(snapshot: BatterySnapshot): Long {
    return (snapshot.timestampMs - lastSeenAtMs).coerceAtLeast(0L) / 1000L
}

/**
 * The seconds that the time up to [snapshot] adds to the exposure counters. They are counted from
 * the start of the session, because each gap cut to whole seconds would lose half a second at
 * every reading of the open app.
 */
private fun ChargeSessionEntity.exposureSecTo(snapshot: BatterySnapshot): Long {
    fun secondsIn(timeMs: Long) = (timeMs - startedAtMs) / 1000L
    return (secondsIn(snapshot.timestampMs) - secondsIn(lastSeenAtMs)).coerceAtLeast(0L)
}

private class Exposure(
    val temperatureC: Float?,
    val levelPercent: Int,
) {
    fun atLeast(celsius: Float): Boolean = temperatureC != null && temperatureC >= celsius
}

/**
 * Adds [seconds] to each exposure counter whose condition holds at both ends of the gap: at
 * the session's last reading and at [next]. One reading alone adds no time, so a single hot
 * reading among sparse ones cannot count as minutes of heat.
 */
private fun ChargeSessionEntity.exposedFor(seconds: Long, next: BatterySnapshot): ChargeSessionEntity {
    val before = Exposure(currentTemperatureC, currentLevelPercent)
    val after = Exposure(next.plausibleTemperatureC, next.levelPercent)
    fun Long.plusIf(held: (Exposure) -> Boolean) = if (held(before) && held(after)) this + seconds else this

    return copy(
        timeAbove35Sec = timeAbove35Sec.plusIf { it.atLeast(WARM_C) },
        timeAbove40Sec = timeAbove40Sec.plusIf { it.atLeast(HOT_C) },
        timeAbove43Sec = timeAbove43Sec.plusIf { it.atLeast(VERY_HOT_C) },
        timeAbove45Sec = timeAbove45Sec.plusIf { it.atLeast(TOO_HOT_C) },
        timeAbove80Sec = timeAbove80Sec.plusIf { it.levelPercent >= 80 },
        timeAbove85Sec = timeAbove85Sec.plusIf { it.levelPercent >= 85 },
        timeAbove90Sec = timeAbove90Sec.plusIf { it.levelPercent >= 90 },
        timeAbove95Sec = timeAbove95Sec.plusIf { it.levelPercent >= 95 },
        timeWarmAndAbove90Sec = timeWarmAndAbove90Sec.plusIf { it.atLeast(WARM_C) && it.levelPercent >= 90 },
        timeHotAndAbove85Sec = timeHotAndAbove85Sec.plusIf { it.atLeast(HOT_C) && it.levelPercent >= 85 },
        timeVeryHotAndAbove90Sec = timeVeryHotAndAbove90Sec.plusIf { it.atLeast(VERY_HOT_C) && it.levelPercent >= 90 },
    )
}

/** The background job reads at most 15 minutes apart, so a longer silence means lost readings. */
private const val SESSION_GAP_MS = 45 * 60_000L

/** The level a gauge may gain back by itself after the unplug stays below this. */
private const val MISSED_CHARGE_GAIN_PERCENT = 2

private const val SAMPLE_SPACING_MS = 30_000L
