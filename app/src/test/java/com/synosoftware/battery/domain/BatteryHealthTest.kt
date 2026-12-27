package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryHealthTest {
    @Test
    fun theReadingNowAnswersUntilThreeUsefulChargesExist() {
        val health = health(estimate = CapacityEstimate(usefulSessionCount = 1), designCapacityMah = null)

        assertEquals(3_500, health.capacityMah)
        assertNull(health.capacityRangeMah)
        assertNull(health.verdict)
    }

    @Test
    fun designCapacityTurnsCapacityIntoPercent() {
        val health = health(estimate = estimate(4_000, 3_900..4_100), designCapacityMah = 5_000)

        assertEquals(80, health.percent)
        assertEquals(78..82, health.percentRange)
    }

    @Test
    fun aRangeThatCrossesALineGetsTheMilderWord() {
        assertEquals(HealthVerdict.HOLDS_CHARGE, verdictFor(3_300..3_500))
        assertEquals(HealthVerdict.NEARLY_WORN, verdictFor(3_100..3_300))
        assertEquals(HealthVerdict.WORN, verdictFor(2_850..3_100))
        assertEquals(HealthVerdict.WORN, verdictFor(2_700..2_900))
        assertEquals(HealthVerdict.VERY_WORN, verdictFor(2_500..2_700))
    }

    @Test
    fun aUsedBatteryAtItsDesignCapacityGetsNoPercentAndNoVerdict() {
        val health = health(estimate = estimate(4_000, 3_990..4_010), cycleCount = 412)

        assertEquals(HealthDoubt.WEAR_NOT_TRACKED, health.doubt)
        assertEquals(4_000, health.capacityMah)
        assertNull(health.percent)
        assertNull(health.percentRange)
        assertNull(health.verdict)
    }

    @Test
    fun aNewBatteryAtItsDesignCapacityIsNotInDoubt() {
        val health = health(estimate = estimate(4_000, 3_990..4_010), cycleCount = 12)

        assertNull(health.doubt)
        assertEquals(HealthVerdict.HOLDS_CHARGE, health.verdict)
    }

    @Test
    fun aYoungBatteryFarBelowItsDesignCapacityPutsThatCapacityInDoubt() {
        val young = health(estimate = estimate(2_080, 2_000..2_160), cycleCount = 40)
        val old = health(estimate = estimate(2_080, 2_000..2_160), cycleCount = 900)

        assertEquals(HealthDoubt.DESIGN_CAPACITY, young.doubt)
        assertNull(young.verdict)
        assertNull(old.doubt)
        assertEquals(HealthVerdict.VERY_WORN, old.verdict)
    }

    private fun verdictFor(rangeMah: IntRange): HealthVerdict? {
        return health(estimate = estimate(rangeMah.average().toInt(), rangeMah), cycleCount = 412).verdict
    }

    private fun estimate(capacityMah: Int, rangeMah: IntRange) = CapacityEstimate(
        estimatedCapacityMah = capacityMah,
        likelyRangeMah = rangeMah,
        usefulSessionCount = 5,
        trend = CapacityTrend.Stable(days = 90, sessionCount = 12),
    )

    private fun health(
        estimate: CapacityEstimate,
        designCapacityMah: Int? = 4_000,
        cycleCount: Int? = null,
    ) = batteryHealth(
        snapshot = BatterySnapshot(
            timestampMs = 1_000L,
            levelPercent = 80,
            temperatureC = null,
            voltageMv = null,
            currentUa = null,
            chargeCounterUah = 2_800_000,
            chargingSource = ChargingSource.USB,
            chargingState = ChargingState.CHARGING,
            cycleCount = cycleCount,
        ),
        estimate = estimate,
        designCapacityMah = designCapacityMah,
        missedChargeCount = 0,
    )
}
