package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryDecisionTest {
    @Test
    fun hotChargingAboveTargetIsHighStressAndSuggestsCooling() {
        val snapshot = snapshot(
            levelPercent = 86,
            temperatureC = 42f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionAction.COOL_OR_UNPLUG, decision.action)
    }

    @Test
    fun veryHotChargingIsSevereAndUnplugsNow() {
        val snapshot = snapshot(
            levelPercent = 91,
            temperatureC = 45f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.SEVERE_STRESS, decision.stress)
        assertEquals(DecisionAction.UNPLUG_NOW, decision.action)
    }

    @Test
    fun fullCoolChargingIsNormalStressUntilTimePasses() {
        // Every full charge reaches 100%, so the level alone is normal stress at most.
        val snapshot = snapshot(
            levelPercent = 100,
            temperatureC = 31f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.NORMAL, decision.stress)
        assertEquals(DecisionAction.UNPLUG_IF_NOT_NEEDED, decision.action)
    }

    @Test
    fun pausedChargeKeepsItsHeatStressAndHasNoTimeEstimate() {
        val snapshot = snapshot(
            levelPercent = 50,
            temperatureC = 44f,
            chargingState = ChargingState.PAUSED,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionAction.COOL_OR_UNPLUG, decision.action)
        assertEquals(null, decision.timeToTargetMinutes)
    }

    @Test
    fun coolModerateChargingStaysNormalOrBetter() {
        val snapshot = snapshot(
            levelPercent = 55,
            temperatureC = 31f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertTrue(decision.stress == StressLevel.GOOD || decision.stress == StressLevel.NORMAL)
        assertEquals(DecisionAction.CONTINUE, decision.action)
    }

    @Test
    fun coolChargingAtALowAlarmLevelSuggestsUnplugging() {
        val decision = batteryDecision(snapshot(55, 31f, ChargingState.CHARGING), null, targetPercent = 50)

        assertEquals(StressLevel.GOOD, decision.stress)
        assertEquals(DecisionAction.UNPLUG_IF_NOT_NEEDED, decision.action)
    }

    @Test
    fun earlierHeatCountsWithoutATemperatureNow() {
        val session = sessionMetrics(
            lastSeenAtMs = 20 * 60_000L,
            startLevelPercent = 40,
            currentLevelPercent = 50,
            status = SessionStatus.ACTIVE,
        ).copy(maxTemperatureC = 44f, timeAbove43Sec = 11 * 60L)

        val decision = batteryDecision(snapshot(50, null, ChargingState.CHARGING), session, 85)

        // The hottest moment is past, so it must not read as the temperature now.
        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionReason.HOT_EARLIER, decision.reason)
        assertEquals(DecisionAction.AVOID_FULL, decision.action)
    }

    @Test
    fun longTimeNearFullNamesTheReason() {
        val snapshot = snapshot(
            levelPercent = 96,
            temperatureC = 30f,
            chargingState = ChargingState.CHARGING,
        )
        val session = sessionMetrics(
            lastSeenAtMs = 120 * 60_000L,
            startLevelPercent = 50,
            currentLevelPercent = 96,
            status = SessionStatus.ACTIVE,
            timeAbove90Sec = 65 * 60L,
        )

        val decision = batteryDecision(snapshot, session, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionReason.NEAR_FULL_LONG, decision.reason)
    }

    @Test
    fun hotChargingAtLowSocStaysHighStressNotSevere() {
        // 44C alone must not reach SEVERE: the spec allows that only when the battery is at
        // 43C or more and at 90% or more together.
        val snapshot = snapshot(
            levelPercent = 20,
            temperatureC = 44f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionAction.COOL_OR_UNPLUG, decision.action)
    }

    @Test
    fun veryHotNearFullIsSevereOnlyWithHighSoc() {
        val snapshot = snapshot(
            levelPercent = 92,
            temperatureC = 44f,
            chargingState = ChargingState.CHARGING,
        )

        val decision = batteryDecision(snapshot, null, 85)

        assertEquals(StressLevel.SEVERE_STRESS, decision.stress)
        assertEquals(DecisionAction.UNPLUG_NOW, decision.action)
    }

    @Test
    fun sustainedHotAboveEightyFiveLedgerEscalatesToHighStress() {
        val snapshot = snapshot(
            levelPercent = 50,
            temperatureC = 25f,
            chargingState = ChargingState.CHARGING,
        )
        val session = sessionMetrics(
            lastSeenAtMs = 700_000L,
            startLevelPercent = 50,
            currentLevelPercent = 50,
            status = SessionStatus.ACTIVE,
            timeHotAndAbove85Sec = 700L,
        )

        val decision = batteryDecision(snapshot, session, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionReason.HOT_ABOVE_85_LONG, decision.reason)
    }

    @Test
    fun sustainedVeryHotNearFullLedgerEscalatesToSevere() {
        val snapshot = snapshot(
            levelPercent = 50,
            temperatureC = 25f,
            chargingState = ChargingState.CHARGING,
        )
        val session = sessionMetrics(
            lastSeenAtMs = 300_000L,
            startLevelPercent = 50,
            currentLevelPercent = 50,
            status = SessionStatus.ACTIVE,
            timeVeryHotAndAbove90Sec = 200L,
        )

        val decision = batteryDecision(snapshot, session, 85)

        assertEquals(StressLevel.SEVERE_STRESS, decision.stress)
        assertEquals(DecisionReason.VERY_HOT_NEAR_FULL_LONG, decision.reason)
    }

    @Test
    fun hotPhoneOnBatteryShouldCool() {
        val decision = batteryDecision(snapshot(71, 42f, ChargingState.DISCHARGING, source = ChargingSource.NONE), null, 85)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionReason.HOT_ON_BATTERY, decision.reason)
        assertEquals(DecisionAction.COOL, decision.action)
    }

    @Test
    fun coolPhoneOnBatteryNeedsNothing() {
        val decision = batteryDecision(snapshot(71, 28f, ChargingState.DISCHARGING, source = ChargingSource.NONE), null, 85)

        assertEquals(StressLevel.GOOD, decision.stress)
        assertEquals(DecisionAction.NONE, decision.action)
    }

    @Test
    fun coldFastChargingIsHighStressWithWarmUpAction() {
        val snapshot = snapshot(
            levelPercent = 50,
            temperatureC = 5f,
            chargingState = ChargingState.CHARGING,
            currentUa = -3_000_000,
            chargeCounterUah = 2_000_000,
        )

        val decision = batteryDecision(snapshot, null, 85, capacityMah = 3_000.0)

        assertEquals(StressLevel.HIGH_STRESS, decision.stress)
        assertEquals(DecisionReason.COLD_FAST_CHARGE, decision.reason)
        assertEquals(DecisionAction.SLOW_CHARGE_COLD, decision.action)
    }

    @Test
    fun timeToTargetFallsBackToTheHistoryWhenNoActiveSession() {
        val snapshot = snapshot(
            levelPercent = 80,
            temperatureC = 32f,
            chargingState = ChargingState.CHARGING,
        )
        val rates = mapOf(RateKey(ChargeBand.FROM_80, ChargingSource.AC, TempBand.NORMAL) to 0.5)

        val decision = batteryDecision(snapshot, null, 85, rates = rates)

        assertEquals(10, decision.timeToTargetMinutes)
    }

    @Test
    fun timeToTargetUsesTheSessionsOwnRateInTheCurrentBand() {
        // 60% to 82% in 30 minutes, of which the 2% above 80% took 10 minutes: the 3% left
        // to 85% go at the slow rate of that band, not at the session's average rate.
        val snapshot = snapshot(
            levelPercent = 82,
            temperatureC = 32f,
            chargingState = ChargingState.CHARGING,
        )
        val session = sessionMetrics(
            lastSeenAtMs = 30 * 60_000L,
            startLevelPercent = 60,
            currentLevelPercent = 82,
            status = SessionStatus.ACTIVE,
            timeAbove80Sec = 10 * 60L,
        )

        val decision = batteryDecision(snapshot, session, 85)

        assertEquals(15, decision.timeToTargetMinutes)
    }

    private fun snapshot(
        levelPercent: Int,
        temperatureC: Float?,
        chargingState: ChargingState,
        currentUa: Int? = null,
        chargeCounterUah: Int? = null,
        source: ChargingSource = ChargingSource.AC,
    ): BatterySnapshot {
        return BatterySnapshot(
            timestampMs = 1_000L,
            levelPercent = levelPercent,
            temperatureC = temperatureC,
            voltageMv = null,
            currentUa = currentUa,
            chargeCounterUah = chargeCounterUah,
            chargingSource = source,
            chargingState = chargingState,
        )
    }

    private fun sessionMetrics(
        lastSeenAtMs: Long,
        startLevelPercent: Int,
        currentLevelPercent: Int,
        status: SessionStatus,
        timeAbove80Sec: Long = 0L,
        timeAbove90Sec: Long = 0L,
        timeHotAndAbove85Sec: Long = 0L,
        timeVeryHotAndAbove90Sec: Long = 0L,
    ): ChargeSessionMetrics {
        return ChargeSessionMetrics(
            startedAtMs = 0L,
            lastSeenAtMs = lastSeenAtMs,
            startLevelPercent = startLevelPercent,
            currentLevelPercent = currentLevelPercent,
            startChargeCounterUah = null,
            currentChargeCounterUah = null,
            maxTemperatureC = 30f,
            averageTemperatureC = 28f,
            sampleCount = 6,
            chargingSource = ChargingSource.AC,
            status = status,
            timeAbove80Sec = timeAbove80Sec,
            timeAbove90Sec = timeAbove90Sec,
            timeHotAndAbove85Sec = timeHotAndAbove85Sec,
            timeVeryHotAndAbove90Sec = timeVeryHotAndAbove90Sec,
        )
    }
}
