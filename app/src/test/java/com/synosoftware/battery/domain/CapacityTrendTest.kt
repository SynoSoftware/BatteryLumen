package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CapacityTrendTest {
    @Test
    fun aSeriesThatHoldsIsStable() {
        val points = points(4_000, 4_020, 3_990, 4_010, 4_000, 3_980, 4_010, 3_990)

        assertEquals(CapacityTrend.Stable(days = 105, sessionCount = 8), capacityTrend(points))
    }

    @Test
    fun aRealFallGivesItsSizeAndRange() {
        val points = points(4_000, 4_000, 4_020, 3_980, 3_800, 3_780, 3_800, 3_820)

        assertEquals(CapacityTrend.Lower(percent = 5, percentRange = 5..5, days = 60, sessionCount = 8), capacityTrend(points))
    }

    @Test
    fun aSteadyFallIsMeasuredFromEndToEnd() {
        val points = points(*IntArray(24) { 4_000 - 16 * it })

        assertEquals(CapacityTrend.Lower(percent = 8, percentRange = 8..8, days = 285, sessionCount = 24), capacityTrend(points))
    }

    @Test
    fun coldSessionsAgainstWarmOnesAreNoFall() {
        val warm = points(4_000, 4_000, 4_020, 3_980, temperatureC = 31f)
        val cold = points(3_700, 3_680, 3_700, 3_720, temperatureC = 18f, firstDay = 60)

        assertEquals(CapacityTrend.TooFewAlike, capacityTrend(warm + cold))
    }

    @Test
    fun aFewSessionsInOneWeekNeedMore() {
        assertEquals(CapacityTrend.MoreSessionsNeeded, capacityTrend(points(4_000, 3_900, 3_800, daysApart = 3)))
    }

    @Test
    fun readingsThatScatterAreNoisy() {
        val points = points(4_000, 4_700, 3_600, 4_400, 3_500, 4_600, 3_700, 4_300)

        assertEquals(CapacityTrend.Noisy(sessionCount = 8), capacityTrend(points))
    }

    @Test
    fun theCapacityFollowsTheNewestSessions() {
        val estimate = estimateCapacity(points(4_000, 4_000, 4_020, 3_980, 3_990, 3_800, 3_780, 3_800, 3_820, 3_790))

        assertEquals(3_800, estimate?.capacityMah)
    }

    @Test
    fun twoSessionsGiveACapacityWithoutARange() {
        assertEquals(
            CapacityEstimate(capacityMah = 4_000, rangeMah = null, sessionCount = 2),
            estimateCapacity(points(4_000, 3_800)),
        )
    }

    private fun points(
        vararg capacitiesMah: Int,
        temperatureC: Float? = 30f,
        firstDay: Int = 0,
        daysApart: Int = 15,
    ): List<CapacityPoint> = capacitiesMah.mapIndexed { index, capacityMah ->
        CapacityPoint(
            timestampMs = (firstDay + index * daysApart) * 86_400_000L,
            estimatedFullCapacityMah = capacityMah.toDouble(),
            averageTemperatureC = temperatureC,
            middleLevelPercent = 55,
        )
    }
}
