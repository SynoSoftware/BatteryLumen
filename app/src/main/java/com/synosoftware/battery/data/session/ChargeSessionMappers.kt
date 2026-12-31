package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.AlarmResult
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.PLAUSIBLE_TEMPERATURE_C

fun ChargeSessionEntity.toMetrics(): ChargeSessionMetrics {
    return ChargeSessionMetrics(
        id = id,
        startedAtMs = startedAtMs,
        lastSeenAtMs = lastSeenAtMs,
        startLevelPercent = startLevelPercent,
        currentLevelPercent = currentLevelPercent,
        startChargeCounterUah = startChargeCounterUah,
        currentChargeCounterUah = currentChargeCounterUah,
        maxTemperatureC = maxTemperatureC,
        averageTemperatureC = averageTemperatureC,
        sampleCount = sampleCount,
        chargingSource = chargingSource,
        status = status,
        timeAbove35Sec = timeAbove35Sec,
        timeAbove40Sec = timeAbove40Sec,
        timeAbove43Sec = timeAbove43Sec,
        timeAbove45Sec = timeAbove45Sec,
        timeAbove80Sec = timeAbove80Sec,
        timeAbove85Sec = timeAbove85Sec,
        timeAbove90Sec = timeAbove90Sec,
        timeAbove95Sec = timeAbove95Sec,
        timeWarmAndAbove90Sec = timeWarmAndAbove90Sec,
        timeHotAndAbove85Sec = timeHotAndAbove85Sec,
        timeVeryHotAndAbove90Sec = timeVeryHotAndAbove90Sec,
        longestGapSec = longestGapSec,
        followsMissedCharge = followsMissedCharge,
        alarm = alarmResult(),
    )
}

private fun ChargeSessionEntity.alarmResult(): AlarmResult? {
    return AlarmResult(
        targetPercent = lastNotifiedTargetPercent ?: return null,
        timeMs = alarmAtMs ?: return null,
        rang = alarmRang ?: return null,
    )
}

/** The table keeps the temperature as the phone gave it, so one that cannot be right is left out here. */
fun ChargeSampleEntity.toReading() = ChargeReading(
    timeMs = timeMs,
    levelPercent = levelPercent,
    temperatureC = temperatureC?.takeIf { it in PLAUSIBLE_TEMPERATURE_C },
)
