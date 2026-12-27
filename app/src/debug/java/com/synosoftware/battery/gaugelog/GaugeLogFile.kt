package com.synosoftware.battery.gaugelog

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File

/** Android's id of its own battery health percent, which the public SDK does not name. */
private const val STATE_OF_HEALTH = 10

/**
 * The columns of [readingLine], in its order. The current columns name no
 * unit, because phones report it in microamperes or in milliamperes.
 */
internal const val COLUMNS = "time_ms,level,scale,status,plugged,charge_counter_uah,current_now," +
    "current_average,energy_counter_nwh,voltage_mv,temperature_tenth_c,health,cycle_count," +
    "charging_status,state_of_health"

/** The first line of a log: the phone the readings come from. */
internal fun deviceLine(context: Context): String =
    "# maker=${Build.MANUFACTURER}; model=${Build.MODEL}; android=${Build.VERSION.RELEASE}; " +
        "api=${Build.VERSION.SDK_INT}; power_profile_mah=${profileCapacityMah(context) ?: ""}"

/**
 * One reading as a line of [COLUMNS], with the phone's raw numbers. A value
 * the phone does not give stays empty, so it cannot be read as a real 0.
 */
internal fun readingLine(battery: Intent, manager: BatteryManager): String = listOf(
    System.currentTimeMillis(),
    battery.extra(BatteryManager.EXTRA_LEVEL),
    battery.extra(BatteryManager.EXTRA_SCALE),
    battery.extra(BatteryManager.EXTRA_STATUS),
    battery.extra(BatteryManager.EXTRA_PLUGGED),
    manager.property(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
    manager.property(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
    manager.property(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE),
    manager.energyCounter(),
    battery.extra(BatteryManager.EXTRA_VOLTAGE),
    battery.extra(BatteryManager.EXTRA_TEMPERATURE),
    battery.extra(BatteryManager.EXTRA_HEALTH),
    battery.extra(BatteryManager.EXTRA_CYCLE_COUNT),
    battery.extra(BatteryManager.EXTRA_CHARGING_STATUS),
    manager.property(STATE_OF_HEALTH),
).joinToString(",") { it?.toString().orEmpty() }

private fun Intent.extra(name: String): Int? =
    getIntExtra(name, Int.MIN_VALUE).takeUnless { it == Int.MIN_VALUE }

/** Null when the phone does not give the property, or Android refuses it to this app. */
private fun BatteryManager.property(id: Int): Int? =
    runCatching { getIntProperty(id) }.getOrNull()?.takeUnless { it == Int.MIN_VALUE }

private fun BatteryManager.energyCounter(): Long? =
    getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER).takeUnless { it == Long.MIN_VALUE }

/**
 * The battery capacity in the phone's power profile, a class outside the
 * public SDK. Null when Android refuses the class to this app.
 */
private fun profileCapacityMah(context: Context): Double? = runCatching {
    val profile = Class.forName("com.android.internal.os.PowerProfile")
    val instance = profile.getConstructor(Context::class.java).newInstance(context)
    profile.getMethod("getBatteryCapacity").invoke(instance) as Double
}.getOrNull()

/** The folder the `gaugelog` file provider shares. */
internal fun Context.gaugeLogDir(): File = File(filesDir, "gauge-logs")

internal fun Context.gaugeLogs(): List<File> = gaugeLogDir().listFiles().orEmpty().sortedBy { it.name }

internal fun Context.shareGaugeLogs(logs: List<File>) {
    val uris = ArrayList(logs.map { FileProvider.getUriForFile(this, "$packageName.gaugelog", it) })
    val send = Intent(Intent.ACTION_SEND_MULTIPLE)
        .setType("text/csv")
        .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The menu's context is not an activity, and Android then asks for a new task.
    startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
