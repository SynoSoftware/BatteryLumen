package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionAssessmentTest {
    private val useful = ChargeSessionMetrics(
        startedAtMs = 0L,
        lastSeenAtMs = 46 * 60_000L,
        startLevelPercent = 30,
        currentLevelPercent = 70,
        startChargeCounterUah = 1_200_000,
        currentChargeCounterUah = 2_800_000,
        maxTemperatureC = 34f,
        averageTemperatureC = 31f,
        sampleCount = 6,
        chargingSource = ChargingSource.AC,
        status = SessionStatus.COMPLETED,
    )

    @Test
    fun aUsefulSessionGivesTheGaugeCapacity() {
        assertEquals(SessionAssessment.Useful(capacityMah = 4_000.0), assess(useful, designCapacityMah = null))
    }

    @Test
    fun anUnknownTemperatureIsNoFlaw() {
        val session = useful.copy(maxTemperatureC = null, averageTemperatureC = null)

        assertEquals(SessionAssessment.Useful(capacityMah = 4_000.0), assess(session, designCapacityMah = null))
    }

    @Test
    fun oneReadingIsIncomplete() {
        val session = useful.copy(status = SessionStatus.INCOMPLETE, sampleCount = 1)

        assertEquals(SessionAssessment.Incomplete, assess(session, designCapacityMah = null))
    }

    @Test
    fun aRunningChargeIsNotJudgedYet() {
        val session = useful.copy(status = SessionStatus.ACTIVE)

        assertEquals(SessionAssessment.Running, assess(session, designCapacityMah = null))
    }

    @Test
    fun eachWeakSessionNamesItsFlaw() {
        assertEquals(SessionFlaw.NO_COUNTER, flawOf(useful.copy(startChargeCounterUah = null)))
        assertEquals(SessionFlaw.SMALL_GAIN, flawOf(useful.copy(currentLevelPercent = 52)))
        assertEquals(SessionFlaw.SHORT, flawOf(useful.copy(lastSeenAtMs = 9 * 60_000L)))
        assertEquals(SessionFlaw.WIRELESS, flawOf(useful.copy(chargingSource = ChargingSource.WIRELESS)))
        assertEquals(SessionFlaw.TOO_HOT, flawOf(useful.copy(maxTemperatureC = 45f)))
        assertEquals(SessionFlaw.IMPLAUSIBLE, flawOf(useful.copy(currentChargeCounterUah = 1_200_000)))
        assertEquals(SessionFlaw.IMPLAUSIBLE, flawOf(useful, designCapacityMah = 3_000))
    }

    private fun flawOf(session: ChargeSessionMetrics, designCapacityMah: Int? = null): SessionFlaw? {
        return (assess(session, designCapacityMah) as? SessionAssessment.Weak)?.flaw
    }
}
