package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.AlarmResult
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics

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

fun ChargeSampleEntity.toReading() = ChargeReading(timeMs, levelPercent, temperatureC)
