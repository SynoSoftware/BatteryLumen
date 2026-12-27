package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeRateModelTest {
    @Test
    fun buildsBucketFromThreeOverlappingSessionsOfSamePlugAndTempBand() {
        val sessions = listOf(
            completedSession(78, 88, durationMinutes = 20, avgTempC = 32f, minutesAbove80 = 16, minutesAbove85 = 6),
            completedSession(79, 87, durationMinutes = 20, avgTempC = 31f, minutesAbove80 = 14, minutesAbove85 = 4),
            completedSession(80, 90, durationMinutes = 20, avgTempC = 33f, minutesAbove80 = 20, minutesAbove85 = 10),
        )

        val buckets = buildChargeRateBuckets(sessions)
        val bucket = buckets.single { it.band == SocBand(80, 85) }

        assertEquals(ChargingSource.AC, bucket.plugType)
        assertEquals(TempBand.NORMAL, bucket.tempBand)
        assertEquals(3, bucket.sampleCount)
        assertEquals(0.5, bucket.medianPctPerMinute, 1e-9)
    }

    @Test
    fun dropsBucketsBelowMinimumSampleCount() {
        val sessions = listOf(
            completedSession(78, 86, durationMinutes = 16, avgTempC = 32f, minutesAbove80 = 12, minutesAbove85 = 2),
            completedSession(79, 87, durationMinutes = 20, avgTempC = 31f, minutesAbove80 = 14, minutesAbove85 = 4),
        )

        val buckets = buildChargeRateBuckets(sessions)

        assertTrue(buckets.none { it.band == SocBand(80, 85) })
    }

    @Test
    fun ignoresSessionsThatDoNotOverlapTheRequestedBand() {
        val sessions = listOf(
            completedSession(10, 40, durationMinutes = 30, avgTempC = 32f),
            completedSession(12, 45, durationMinutes = 33, avgTempC = 31f),
            completedSession(15, 50, durationMinutes = 35, avgTempC = 33f),
        )

        val buckets = buildChargeRateBuckets(sessions)

        assertTrue(buckets.none { it.band == SocBand(80, 85) })
    }

    @Test
    fun sampledSessionsGiveNoBandRate() {
        val sampled = List(3) {
            completedSession(78, 88, durationMinutes = 20, avgTempC = 32f, minutesAbove80 = 16, minutesAbove85 = 6)
                .copy(longestGapSec = 15 * 60L)
        }

        assertTrue(buildChargeRateBuckets(sampled).isEmpty())
        assertEquals(null, chargeRateAt(sampled.first(), levelPercent = 82))
    }

    @Test
    fun tempBandForCoversAllBoundaries() {
        assertEquals(TempBand.UNKNOWN, tempBandFor(null))
        assertEquals(TempBand.COOL, tempBandFor(20f))
        assertEquals(TempBand.NORMAL, tempBandFor(32f))
        assertEquals(TempBand.WARM, tempBandFor(37f))
        assertEquals(TempBand.HOT, tempBandFor(42f))
    }

    private fun completedSession(
        startLevelPercent: Int,
        currentLevelPercent: Int,
        durationMinutes: Int,
        avgTempC: Float,
        minutesAbove80: Int = 0,
        minutesAbove85: Int = 0,
    ): ChargeSessionMetrics {
        return ChargeSessionMetrics(
            startedAtMs = 0L,
            lastSeenAtMs = durationMinutes * 60_000L,
            startLevelPercent = startLevelPercent,
            currentLevelPercent = currentLevelPercent,
            startChargeCounterUah = null,
            currentChargeCounterUah = null,
            maxTemperatureC = avgTempC,
            averageTemperatureC = avgTempC,
            sampleCount = 4,
            chargingSource = ChargingSource.AC,
            status = SessionStatus.COMPLETED,
            timeAbove80Sec = minutesAbove80 * 60L,
            timeAbove85Sec = minutesAbove85 * 60L,
        )
    }
}
