package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargingSummaryTest {
    private val monitored = session(maxTemperatureC = 38f, above90Sec = 70 * 60L, longestGapSec = 30L)
    private val sampled = session(maxTemperatureC = 36f, above90Sec = 60 * 60L, longestGapSec = 15 * 60L)

    @Test
    fun theFiguresCoverEverySession() {
        val summary = summarize(listOf(monitored, sampled))

        assertEquals(38f, summary.maxTemperatureC)
        assertEquals(130 * 60L, summary.above90Sec)
        assertEquals(ChargingIssue.NEAR_FULL_LONG, summary.issue)
    }

    @Test
    fun aShortVeryHotChargeIsNeverGood() {
        val short = session(maxTemperatureC = 45f, hotSec = 5 * 60L)

        assertEquals(ChargingIssue.VERY_HOT, summarize(listOf(short, sampled)).issue)
    }

    @Test
    fun aHotChargeIsNamedByItsTimeOnlyFromHalfAnHourOn() {
        assertEquals(ChargingIssue.HOT, summarize(listOf(session(maxTemperatureC = 41f, hotSec = 29 * 60L))).issue)
        assertEquals(ChargingIssue.HOT_LONG, summarize(listOf(session(maxTemperatureC = 41f, hotSec = 30 * 60L))).issue)
    }

    @Test
    fun oneSampledSessionMakesTheTimesApproximate() {
        assertTrue(summarize(listOf(monitored, sampled)).isApproximate)
        assertFalse(summarize(listOf(monitored)).isApproximate)
    }

    private fun session(
        maxTemperatureC: Float,
        hotSec: Long = 0L,
        above90Sec: Long = 0L,
        longestGapSec: Long = 30L,
    ) = ChargeSessionMetrics(
        startedAtMs = 0L,
        lastSeenAtMs = 120 * 60_000L,
        startLevelPercent = 40,
        currentLevelPercent = 100,
        startChargeCounterUah = null,
        currentChargeCounterUah = null,
        maxTemperatureC = maxTemperatureC,
        averageTemperatureC = 33f,
        sampleCount = 9,
        chargingSource = ChargingSource.AC,
        status = SessionStatus.COMPLETED,
        timeAbove40Sec = hotSec,
        timeAbove90Sec = above90Sec,
        longestGapSec = longestGapSec,
    )
}
