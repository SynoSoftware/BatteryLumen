package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** About one year of made-up sessions for debug builds, with their ids: one finished session a day and one active. */
internal fun buildDebugSessions(nowMs: Long): List<ChargeSessionEntity> {
    val random = Random(20260619L)
    val sessions = (364 downTo 1).map { day -> finishedSession(day, nowMs, random) } + activeSession(nowMs, random)
    return sessions.mapIndexed { index, session -> session.copy(id = index + 1L) }
}

/** Ten readings of a made-up session: the level rises evenly, and the heat comes and goes in a curve. */
internal fun debugSamples(session: ChargeSessionEntity): List<ChargeSampleEntity> = (0..9).map { step ->
    val part = step / 9f
    val peakC = session.maxTemperatureC ?: 30f
    ChargeSampleEntity(
        sessionId = session.id,
        timeMs = session.startedAtMs + ((session.lastSeenAtMs - session.startedAtMs) * part).toLong(),
        levelPercent = session.startLevelPercent +
            ((session.currentLevelPercent - session.startLevelPercent) * part).roundToInt(),
        chargeCounterUah = null,
        temperatureC = peakC - 6f * (1 - sin(part * PI.toFloat() * 0.8f)),
        currentUa = null,
        voltageMv = null,
    )
}

private fun finishedSession(dayIndex: Int, nowMs: Long, random: Random): ChargeSessionEntity {
    val dayStart = nowMs - dayIndex * DAY_MS
    val startOffsetMinutes = random.nextInt(7 * 60, 19 * 60)
    val startLevel = random.nextInt(18, 56)
    val useful = dayIndex % 4 != 0
    val source = when {
        useful && dayIndex % 11 == 0 -> ChargingSource.DOCK
        useful && dayIndex % 7 == 0 -> ChargingSource.AC
        !useful && dayIndex % 3 == 0 -> ChargingSource.WIRELESS
        else -> ChargingSource.USB
    }
    val durationMinutes = when {
        useful -> random.nextInt(55, 175)
        source == ChargingSource.WIRELESS -> random.nextInt(20, 70)
        else -> random.nextInt(25, 105)
    }
    val gain = when {
        useful -> random.nextInt(28, 52)
        source == ChargingSource.WIRELESS -> random.nextInt(6, 20)
        else -> random.nextInt(10, 28)
    }
    val endLevel = (startLevel + gain).coerceAtMost(100)
    val highTemp = when {
        useful -> random.nextFloat(31.5f, 42.0f)
        source == ChargingSource.WIRELESS -> random.nextFloat(41.5f, 45.5f)
        else -> random.nextFloat(38.5f, 44.5f)
    }
    val startChargeCounter = random.nextInt(1_100_000, 2_600_000)
    val endChargeCounter = startChargeCounter + agedCapacityUah(dayIndex, random) / 100 * (endLevel - startLevel)
    val averageTemp = (highTemp - random.nextFloat(0.2f, 1.6f)).coerceAtLeast(28f)
    val currentTemp = (averageTemp - random.nextFloat(0.1f, 0.9f)).coerceAtLeast(27.5f)
    val startedAtMs = dayStart + startOffsetMinutes * MINUTE_MS
    val endedAtMs = startedAtMs + durationMinutes * MINUTE_MS

    // The level rises evenly over the session, so the time above a level is its share of the gain.
    fun secondsAbove(level: Int): Long {
        if (endLevel <= level) return 0L
        return durationMinutes * 60L * (endLevel - maxOf(level, startLevel)) / (endLevel - startLevel)
    }

    fun secondsAfter(minutes: Int): Long = (durationMinutes - minutes).coerceAtLeast(0) * 60L

    return ChargeSessionEntity(
        startedAtMs = startedAtMs,
        lastSeenAtMs = endedAtMs,
        endedAtMs = endedAtMs,
        startLevelPercent = startLevel,
        currentLevelPercent = endLevel,
        startChargeCounterUah = startChargeCounter,
        currentChargeCounterUah = endChargeCounter,
        startTemperatureC = currentTemp,
        currentTemperatureC = currentTemp,
        maxTemperatureC = highTemp,
        averageTemperatureC = averageTemp,
        chargingSource = source,
        chargingState = ChargingState.DISCHARGING,
        status = SessionStatus.COMPLETED,
        sampleCount = random.nextInt(3, 9),
        timeAbove35Sec = if (highTemp >= 35f) durationMinutes * 60L else 0L,
        timeAbove40Sec = if (highTemp >= 40f) secondsAfter(10) else 0L,
        timeAbove43Sec = if (highTemp >= 43f) secondsAfter(20) else 0L,
        timeAbove45Sec = if (highTemp >= 45f) secondsAfter(30) else 0L,
        timeAbove80Sec = secondsAbove(80),
        timeAbove85Sec = secondsAbove(85),
        timeAbove90Sec = secondsAbove(90),
        timeAbove95Sec = secondsAbove(95),
        timeHotAndAbove85Sec = if (highTemp >= 40f && endLevel >= 85) secondsAfter(25) else 0L,
        timeVeryHotAndAbove90Sec = if (highTemp >= 43f && endLevel >= 90) secondsAfter(40) else 0L,
        lastNotifiedTargetPercent = null,
        gainPercent = endLevel - startLevel,
    )
}

private fun activeSession(nowMs: Long, random: Random): ChargeSessionEntity {
    val startedAtMs = nowMs - random.nextInt(85, 240) * MINUTE_MS
    val startLevel = random.nextInt(44, 68)
    val currentLevel = (startLevel + random.nextInt(8, 24)).coerceAtMost(84)
    val startChargeCounter = random.nextInt(1_250_000, 2_700_000)
    val currentChargeCounter = startChargeCounter + agedCapacityUah(daysAgo = 0, random) / 100 * (currentLevel - startLevel)
    val temperature = random.nextFloat(33.5f, 39.5f)
    val averageTemperature = (temperature - random.nextFloat(0.1f, 0.7f)).coerceAtLeast(30f)

    return ChargeSessionEntity(
        startedAtMs = startedAtMs,
        lastSeenAtMs = nowMs,
        endedAtMs = null,
        startLevelPercent = startLevel,
        currentLevelPercent = currentLevel,
        startChargeCounterUah = startChargeCounter,
        currentChargeCounterUah = currentChargeCounter,
        startTemperatureC = temperature,
        currentTemperatureC = temperature,
        maxTemperatureC = temperature,
        averageTemperatureC = averageTemperature,
        chargingSource = ChargingSource.USB,
        chargingState = ChargingState.CHARGING,
        status = SessionStatus.ACTIVE,
        sampleCount = random.nextInt(2, 6),
        timeAbove85Sec = 0L,
        timeAbove90Sec = 0L,
        lastNotifiedTargetPercent = null,
        gainPercent = currentLevel - startLevel,
    )
}

/** A battery that loses about 8 percent in the year, read with an error of up to 2 percent. */
private fun agedCapacityUah(daysAgo: Int, random: Random): Int {
    return 3_950_000 + 1_000 * daysAgo + random.nextInt(-80_000, 80_000)
}

private fun Random.nextFloat(min: Float, max: Float): Float = min + nextFloat() * (max - min)

private const val DAY_MS = 86_400_000L
private const val MINUTE_MS = 60_000L
