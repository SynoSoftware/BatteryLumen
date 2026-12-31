package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.AlarmResult
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ChargeSessionMappersTest {
    @Test
    fun metricsCarryEachExposureCounterOfTheStoredSession() {
        val entity = ChargeSessionEntity(
            id = 42L,
            startedAtMs = 1_000L,
            lastSeenAtMs = 61_000L,
            endedAtMs = 61_000L,
            startLevelPercent = 20,
            currentLevelPercent = 65,
            startChargeCounterUah = 1_200_000,
            currentChargeCounterUah = 2_100_000,
            startTemperatureC = 30f,
            currentTemperatureC = 32f,
            maxTemperatureC = 33f,
            averageTemperatureC = 31f,
            chargingSource = ChargingSource.AC,
            chargingState = ChargingState.DISCHARGING,
            status = SessionStatus.COMPLETED,
            sampleCount = 6,
            timeAbove85Sec = 5L,
            timeAbove90Sec = 6L,
            gainPercent = 45,
            timeAbove35Sec = 1L,
            timeAbove40Sec = 2L,
            timeAbove43Sec = 3L,
            timeAbove45Sec = 4L,
            timeAbove80Sec = 7L,
            timeAbove95Sec = 8L,
            timeHotAndAbove85Sec = 9L,
            timeVeryHotAndAbove90Sec = 10L,
            timeWarmAndAbove90Sec = 11L,
            lastNotifiedTargetPercent = 60,
            alarmAtMs = 50_000L,
            alarmRang = false,
        )

        val metrics = entity.toMetrics()

        assertEquals(42L, metrics.id)
        assertEquals(AlarmResult(targetPercent = 60, timeMs = 50_000L, rang = false), metrics.alarm)
        assertEquals(null, entity.copy(alarmAtMs = null, alarmRang = null).toMetrics().alarm)
        assertEquals(ChargingSource.AC, metrics.chargingSource)
        assertEquals(SessionStatus.COMPLETED, metrics.status)
        assertEquals(1_200_000, metrics.startChargeCounterUah)
        assertEquals(2_100_000, metrics.currentChargeCounterUah)
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 7L, 5L, 6L, 8L, 9L, 10L, 11L),
            listOf(
                metrics.timeAbove35Sec,
                metrics.timeAbove40Sec,
                metrics.timeAbove43Sec,
                metrics.timeAbove45Sec,
                metrics.timeAbove80Sec,
                metrics.timeAbove85Sec,
                metrics.timeAbove90Sec,
                metrics.timeAbove95Sec,
                metrics.timeHotAndAbove85Sec,
                metrics.timeVeryHotAndAbove90Sec,
                metrics.timeWarmAndAbove90Sec,
            ),
        )
    }
}
