package com.synosoftware.battery.data.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.synosoftware.battery.domain.BatteryCondition
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

class BatteryMonitor(
    private val context: Context,
) {
    fun snapshots(): Flow<BatterySnapshot> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent?.toSnapshot()?.let { trySend(it) }
            }
        }

        // The returned stored broadcast is the first reading. A receiver that is not exported
        // gets that broadcast delivered only on newer Android versions, so do not rely on it.
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        sticky?.toSnapshot()?.let { trySend(it) }

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }.conflate()

    /** The battery state now: Android keeps its last battery broadcast for a caller to read. */
    fun current(): BatterySnapshot? {
        return ContextCompat.registerReceiver(
            context,
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )?.toSnapshot()
    }

    /** Null when the broadcast carries no battery level: every reading needs one. */
    private fun Intent.toSnapshot(): BatterySnapshot? {
        val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        if (level < 0) return null

        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val scale = getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val temperatureRaw = getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val voltageRaw = getIntExtra(BatteryManager.EXTRA_VOLTAGE, Int.MIN_VALUE)
        val plugged = getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val status = getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)

        return BatterySnapshot(
            timestampMs = System.currentTimeMillis(),
            levelPercent = ((level * 100f) / scale).toInt().coerceIn(0, 100),
            temperatureC = temperatureRaw.takeUnless { it == Int.MIN_VALUE }?.div(10f),
            voltageMv = voltageRaw.takeUnless { it == Int.MIN_VALUE },
            currentUa = batteryManager.getIntPropertyOrNull(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            chargeCounterUah = batteryManager.getIntPropertyOrNull(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            chargingSource = plugged.toChargingSource(),
            chargingState = status.toChargingState(pluggedIn = plugged != 0),
            // Android gives the cycle count from version 14 on, and -1 when the phone has none.
            cycleCount = getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1).takeIf { it >= 0 },
            condition = getIntExtra(BatteryManager.EXTRA_HEALTH, 0).toCondition(),
            androidHealthPercent = batteryManager.getIntPropertyOrNull(STATE_OF_HEALTH),
        )
    }

    /** Null when the phone does not give the property, or Android refuses it to this app. */
    private fun BatteryManager.getIntPropertyOrNull(property: Int): Int? {
        return try {
            getIntProperty(property).takeUnless { it == Int.MIN_VALUE }
        } catch (refused: SecurityException) {
            null
        }
    }

    private fun Int.toCondition(): BatteryCondition? {
        return when (this) {
            BatteryManager.BATTERY_HEALTH_GOOD -> BatteryCondition.GOOD
            BatteryManager.BATTERY_HEALTH_COLD -> BatteryCondition.COLD
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> BatteryCondition.OVERHEATED
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> BatteryCondition.OVER_VOLTAGE
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> BatteryCondition.FAILING
            BatteryManager.BATTERY_HEALTH_DEAD -> BatteryCondition.DEAD
            else -> null
        }
    }

    private fun Int.toChargingSource(): ChargingSource {
        return when (this) {
            BatteryManager.BATTERY_PLUGGED_AC -> ChargingSource.AC
            BatteryManager.BATTERY_PLUGGED_USB -> ChargingSource.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> ChargingSource.WIRELESS
            BatteryManager.BATTERY_PLUGGED_DOCK -> ChargingSource.DOCK
            0 -> ChargingSource.NONE
            else -> ChargingSource.UNKNOWN
        }
    }

    private fun Int.toChargingState(pluggedIn: Boolean): ChargingState {
        return when (this) {
            BatteryManager.BATTERY_STATUS_CHARGING -> ChargingState.CHARGING
            // Android's "not charging" on the charger is a paused charge; on battery it is
            // plain discharging.
            BatteryManager.BATTERY_STATUS_NOT_CHARGING ->
                if (pluggedIn) ChargingState.PAUSED else ChargingState.DISCHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> ChargingState.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> ChargingState.FULL
            else -> ChargingState.UNKNOWN
        }
    }

    private companion object {
        /** Android's id of its battery health percent, which the public SDK does not name. */
        const val STATE_OF_HEALTH = 10
    }
}
