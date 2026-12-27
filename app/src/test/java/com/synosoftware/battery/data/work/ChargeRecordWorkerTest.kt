package com.synosoftware.battery.data.work

import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import org.junit.Assert.assertEquals
import org.junit.Test

class ChargeRecordWorkerTest {
    @Test
    fun nextReadingComesWhenTheTargetIsExpected() {
        assertEquals(6L, minutesToNextReading(reading(level = 70), targetPercent = 85, minutesToTarget = 6))
    }

    @Test
    fun nextReadingStaysBetweenOneAndFifteenMinutes() {
        assertEquals(1L, minutesToNextReading(reading(level = 84), targetPercent = 85, minutesToTarget = 0))
        assertEquals(15L, minutesToNextReading(reading(level = 20), targetPercent = 85, minutesToTarget = 90))
        assertEquals(15L, minutesToNextReading(reading(level = 20), targetPercent = 85, minutesToTarget = null))
    }

    @Test
    fun atTheTargetTheRecorderReadsEveryFifteenMinutes() {
        assertEquals(15L, minutesToNextReading(reading(level = 90), targetPercent = 85, minutesToTarget = 0))
    }

    @Test
    fun onBatteryTheRecorderWaitsForTheNextPlugIn() {
        val onBattery = reading(level = 60, source = ChargingSource.NONE, state = ChargingState.DISCHARGING)

        assertEquals(null, minutesToNextReading(onBattery, targetPercent = 85, minutesToTarget = null))
    }

    private fun reading(
        level: Int,
        source: ChargingSource = ChargingSource.AC,
        state: ChargingState = ChargingState.CHARGING,
    ): BatterySnapshot {
        return BatterySnapshot(
            timestampMs = 0L,
            levelPercent = level,
            temperatureC = 30f,
            voltageMv = null,
            currentUa = null,
            chargeCounterUah = null,
            chargingSource = source,
            chargingState = state,
        )
    }
}
