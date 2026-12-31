package com.synosoftware.battery.data.session

import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.HeatWarning
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.isMonitored
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionReadingsTest {
    @Test
    fun pausedChargeStaysInItsSession() {
        val session = record(
            reading(minute = 0, level = 50),
            reading(minute = 1, level = 51, state = ChargingState.PAUSED, temperatureC = 44f),
            reading(minute = 2, level = 52),
        ).active

        assertEquals(3, session?.sampleCount)
        assertEquals(50, session?.startLevelPercent)
    }

    @Test
    fun oneHotReadingBetweenTwoCoolOnesAddsNoHotTime() {
        val session = record(
            reading(minute = 0, level = 92, temperatureC = 30f),
            reading(minute = 15, level = 93, temperatureC = 44f),
            reading(minute = 30, level = 94, temperatureC = 30f),
        ).active

        assertEquals(0L, session?.timeAbove43Sec)
        assertEquals(0L, session?.timeVeryHotAndAbove90Sec)
        assertEquals(30 * 60L, session?.timeAbove90Sec)
    }

    @Test
    fun timeCountsBetweenTwoReadingsThatBothMeetTheCondition() {
        val session = record(
            reading(minute = 0, level = 84, temperatureC = 39f),
            reading(minute = 1, level = 86, temperatureC = 41f),
            reading(minute = 2, level = 91, temperatureC = 44f),
        ).active

        assertEquals(120L, session?.timeAbove35Sec)
        assertEquals(60L, session?.timeAbove40Sec)
        assertEquals(0L, session?.timeAbove43Sec)
        assertEquals(0L, session?.timeAbove45Sec)
        assertEquals(120L, session?.timeAbove80Sec)
        assertEquals(60L, session?.timeAbove85Sec)
        assertEquals(0L, session?.timeAbove90Sec)
        assertEquals(0L, session?.timeAbove95Sec)
        assertEquals(60L, session?.timeHotAndAbove85Sec)
    }

    @Test
    fun veryHotNearFullCountsBetweenTwoReadings() {
        val session = record(
            reading(minute = 0, level = 91, temperatureC = 44f),
            reading(minute = 1, level = 92, temperatureC = 44f),
        ).active

        assertEquals(60L, session?.timeHotAndAbove85Sec)
        assertEquals(60L, session?.timeVeryHotAndAbove90Sec)
    }

    @Test
    fun readingsBetweenWholeSecondsLoseNoTime() {
        val readings = List(41) { index ->
            reading(minute = 0, level = 86, temperatureC = 41f).copy(timestampMs = index * 1_500L)
        }

        assertEquals(60L, record(*readings.toTypedArray()).active?.timeAbove40Sec)
    }

    @Test
    fun readingsFarApartMarkTheSessionAsSampled() {
        val session = record(
            reading(minute = 0, level = 78),
            reading(minute = 15, level = 93),
            reading(minute = 30, level = 100),
        ).active

        assertEquals(15 * 60L, session?.longestGapSec)
        assertFalse(checkNotNull(session).toMetrics().isMonitored)
    }

    @Test
    fun readingOnBatteryEndsTheSessionWithItsLevelAndNoExposure() {
        val effect = record(
            reading(minute = 0, level = 60),
            reading(minute = 10, level = 92),
            reading(minute = 20, level = 91, source = ChargingSource.NONE, state = ChargingState.DISCHARGING),
        )

        val ended = checkNotNull(effect.ended)
        assertNull(effect.active)
        assertEquals(SessionStatus.COMPLETED, ended.status)
        assertEquals(91, ended.currentLevelPercent)
        assertEquals(ChargingSource.AC, ended.chargingSource)
        assertEquals(0L, ended.timeAbove90Sec)
    }

    @Test
    fun longSilenceEndsTheSessionAtItsLastReading() {
        val effect = record(
            reading(minute = 0, level = 40),
            reading(minute = 10, level = 55),
            reading(minute = 60, level = 50),
        )

        val ended = checkNotNull(effect.ended)
        assertEquals(SessionStatus.COMPLETED, ended.status)
        assertEquals(ended.lastSeenAtMs, ended.endedAtMs)
        assertEquals(55, ended.currentLevelPercent)
        assertEquals(50, effect.active?.startLevelPercent)
        assertEquals(false, effect.active?.followsMissedCharge)
    }

    @Test
    fun sessionOfOneReadingIsIncomplete() {
        val effect = record(
            reading(minute = 0, level = 40),
            reading(minute = 60, level = 38, source = ChargingSource.NONE, state = ChargingState.DISCHARGING),
        )

        assertEquals(SessionStatus.INCOMPLETE, effect.ended?.status)
        assertNull(effect.active)
    }

    @Test
    fun higherLevelThanTheLastSessionEndedAtMeansAMissedCharge() {
        val missed = applyReading(null, lastEndLevelPercent = 60, reading(minute = 0, level = 85), targetPercent = 100)
        val seen = applyReading(null, lastEndLevelPercent = 60, reading(minute = 0, level = 45), targetPercent = 100)

        assertEquals(true, missed.active?.followsMissedCharge)
        assertEquals(false, seen.active?.followsMissedCharge)
    }

    @Test
    fun theAlarmIsDueOnceWhenTheLevelPassesTheTarget() {
        val first = record(reading(minute = 0, level = 84), reading(minute = 1, level = 85), targetPercent = 85)
        val second = applyReading(first.active, null, reading(minute = 2, level = 86), targetPercent = 85)

        assertTrue(first.alarmDue)
        assertFalse(second.alarmDue)
    }

    @Test
    fun aTargetSetBelowTheLevelStaysSilent() {
        val charging = record(reading(minute = 0, level = 80), reading(minute = 1, level = 88), targetPercent = 100)

        assertFalse(applyReading(charging.active, null, reading(minute = 2, level = 88), targetPercent = 70).alarmDue)
        // The same holds for a phone plugged in above the target.
        assertFalse(applyReading(null, lastEndLevelPercent = 90, reading(minute = 0, level = 88), targetPercent = 70).alarmDue)
    }

    @Test
    fun aTargetPassedBetweenTwoSessionsIsStillDue() {
        assertTrue(applyReading(null, lastEndLevelPercent = 60, reading(minute = 0, level = 88), targetPercent = 85).alarmDue)
    }

    @Test
    fun eachHeatWarningComesOncePerSession() {
        val temperatures = listOf(39f, 41f, 39f, 42f, 44f, 41f, 46f)
        val warnings = mutableListOf<HeatWarning?>()
        var active: ChargeSessionEntity? = null
        temperatures.forEachIndexed { minute, temperatureC ->
            val effect = applyReading(active, null, reading(minute, level = 50 + minute, temperatureC), targetPercent = 100)
            active = effect.active
            warnings += effect.heatWarning
        }

        assertEquals(listOf(null, HeatWarning.HOT, null, null, HeatWarning.VERY_HOT, null, null), warnings)
    }

    @Test
    fun warmNearFullWarnsOnceAfterHalfAnHour() {
        val warnings = mutableListOf<HeatWarning?>()
        var active: ChargeSessionEntity? = null
        for (minute in 0..60 step 15) {
            val effect = applyReading(active, null, reading(minute, level = 95, temperatureC = 37f), targetPercent = 100)
            active = effect.active
            warnings += effect.heatWarning
        }

        assertEquals(listOf(null, null, HeatWarning.WARM_NEAR_FULL, null, null), warnings)
    }

    @Test
    fun theAverageTemperatureCountsTimeAndNotReadings() {
        val session = record(
            reading(minute = 0, level = 50, temperatureC = 30f),
            reading(minute = 30, level = 60, temperatureC = 30f),
            reading(minute = 31, level = 61, temperatureC = 40f),
            reading(minute = 32, level = 62, temperatureC = 40f),
        ).active

        // 30 minutes at 30 C, one at 35 C on the way up, and one at 40 C.
        assertEquals(975f / 32, checkNotNull(session?.averageTemperatureC), 0.01f)
    }

    @Test
    fun twoReadingsAtOneMomentKeepTheAverage() {
        val session = record(
            reading(minute = 0, level = 50, temperatureC = 30f),
            reading(minute = 0, level = 50, temperatureC = 32f),
        ).active

        assertEquals(30f, checkNotNull(session?.averageTemperatureC), 0f)
    }

    @Test
    fun anImplausibleTemperatureLeavesNoTrace() {
        val effect = record(
            reading(minute = 0, level = 50, temperatureC = 30f),
            reading(minute = 1, level = 51, temperatureC = 150f),
        )

        assertEquals(30f, effect.active?.maxTemperatureC)
        assertEquals(30f, effect.active?.averageTemperatureC)
        assertNull(effect.heatWarning)
    }

    /** Applies [readings] in order, as the repository does, and returns the last effect. */
    private fun record(vararg readings: BatterySnapshot, targetPercent: Int = 100): ReadingEffect {
        var effect = ReadingEffect(ended = null, active = null, alarmDue = false)
        for (reading in readings) {
            effect = applyReading(effect.active, effect.ended?.currentLevelPercent, reading, targetPercent)
        }
        return effect
    }

    private fun reading(
        minute: Int,
        level: Int,
        temperatureC: Float = 30f,
        source: ChargingSource = ChargingSource.AC,
        state: ChargingState = ChargingState.CHARGING,
    ): BatterySnapshot {
        return BatterySnapshot(
            timestampMs = minute * 60_000L,
            levelPercent = level,
            temperatureC = temperatureC,
            voltageMv = 4100,
            currentUa = 900_000,
            chargeCounterUah = level * 40_000,
            chargingSource = source,
            chargingState = state,
        )
    }
}
