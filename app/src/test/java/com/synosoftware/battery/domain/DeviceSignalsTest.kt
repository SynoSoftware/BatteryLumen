package com.synosoftware.battery.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceSignalsTest {
    @Test
    fun aValueThePhoneDoesNotGiveIsMissing() {
        val snapshot = reading()

        assertEquals(
            Signal.entries.associateWith { SignalState.MISSING },
            Signal.entries.associateWith { snapshot.stateOf(it) },
        )
    }

    @Test
    fun aCurrentInMilliamperesIsImplausible() {
        assertEquals(SignalState.IMPLAUSIBLE, reading(currentUa = 900).stateOf(Signal.CURRENT))
        assertEquals(SignalState.REPORTED, reading(currentUa = -900_000).stateOf(Signal.CURRENT))
    }

    @Test
    fun noCurrentIsPlausibleOnlyWhileNoChargeFlows() {
        assertEquals(SignalState.IMPLAUSIBLE, reading(currentUa = 0).stateOf(Signal.CURRENT))
        assertEquals(
            SignalState.REPORTED,
            reading(currentUa = 0, chargingState = ChargingState.FULL).stateOf(Signal.CURRENT),
        )
    }

    @Test
    fun theCounterGivesTheCapacityFromHalfFullOn() {
        assertEquals(3_500.0, reading(levelPercent = 80, chargeCounterUah = 2_800_000).gaugeCapacityMah()!!, 0.1)
        assertNull(reading(levelPercent = 49, chargeCounterUah = 1_715_000).gaugeCapacityMah())
    }

    @Test
    fun aCounterThatImpliesNoPhoneBatteryIsImplausible() {
        val snapshot = reading(levelPercent = 80, chargeCounterUah = 2_800)

        assertEquals(SignalState.IMPLAUSIBLE, snapshot.stateOf(Signal.CHARGE_COUNTER))
        assertNull(snapshot.gaugeCapacityMah())
    }

    @Test
    fun aCounterAtZeroIsImplausibleAtALowLevelToo() {
        val snapshot = reading(levelPercent = 30, chargeCounterUah = 0)

        assertEquals(SignalState.IMPLAUSIBLE, snapshot.stateOf(Signal.CHARGE_COUNTER))
    }

    private fun reading(
        levelPercent: Int = 60,
        currentUa: Int? = null,
        chargeCounterUah: Int? = null,
        chargingState: ChargingState = ChargingState.CHARGING,
    ) = BatterySnapshot(
        timestampMs = 1_000L,
        levelPercent = levelPercent,
        temperatureC = null,
        voltageMv = null,
        currentUa = currentUa,
        chargeCounterUah = chargeCounterUah,
        chargingSource = ChargingSource.USB,
        chargingState = chargingState,
    )
}
