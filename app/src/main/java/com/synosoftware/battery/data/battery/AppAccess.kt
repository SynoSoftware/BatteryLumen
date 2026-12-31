package com.synosoftware.battery.data.battery

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.synosoftware.battery.data.notification.ALARM_CHANNEL
import com.synosoftware.battery.data.notification.HEAT_CHANNEL
import com.synosoftware.battery.data.notification.showsNotifications

/** What Android allows this app. The person decides it in Android's settings, not in the app. */
data class AppAccess(
    val showsAlarm: Boolean = true,
    val showsHeatWarnings: Boolean = true,
    val batteryUse: BatteryUse = BatteryUse.OPTIMIZED,
)

/** How far Android lets this app work in the background: the "Battery" setting of the app. */
enum class BatteryUse {
    RESTRICTED,
    OPTIMIZED,
    UNRESTRICTED,
}

fun Context.appAccess(): AppAccess {
    val isRestricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        getSystemService(ActivityManager::class.java).isBackgroundRestricted
    return AppAccess(
        showsAlarm = showsNotifications(ALARM_CHANNEL),
        showsHeatWarnings = showsNotifications(HEAT_CHANNEL),
        batteryUse = when {
            isRestricted -> BatteryUse.RESTRICTED
            getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName) ->
                BatteryUse.UNRESTRICTED
            else -> BatteryUse.OPTIMIZED
        },
    )
}
