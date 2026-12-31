package com.synosoftware.battery.data.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.domain.HeatWarning
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.resolveText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.i18n.withLanguage

/** Android keeps a sound, and an on or off switch, for each channel. */
const val ALARM_CHANNEL = "charging_target"
const val HEAT_CHANNEL = "heat_warnings"

/** True when Android shows what the app sends to [channel]. A channel that does not exist yet is on. */
fun Context.showsNotifications(channel: String): Boolean {
    val importance = getSystemService(NotificationManager::class.java).getNotificationChannel(channel)?.importance
    return NotificationManagerCompat.from(this).areNotificationsEnabled() &&
        importance != NotificationManager.IMPORTANCE_NONE
}

class ChargingNotificationManager(
    private val context: Context,
) {
    /** Android's page for a channel opens only once the channel exists. Creating it again renames it. */
    fun createChannels(language: AppLanguage) {
        val texts = context.withLanguage(language)
        val alarm = NotificationChannel(
            ALARM_CHANNEL,
            texts.T(R.string.notification_channel_alarm_title),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = texts.T(R.string.notification_channel_alarm_description) }
        val heat = NotificationChannel(
            HEAT_CHANNEL,
            texts.T(R.string.notification_channel_heat_title),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = texts.T(R.string.notification_channel_heat_description) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(alarm, heat))
    }

    /** Returns false when Android lets no alarm through. */
    fun ringAlarm(levelPercent: Int, preferences: UserPreferences): Boolean {
        val target = preferences.targetChargePercent
        val texts = context.withLanguage(preferences.language)
        return show(
            id = ALARM_ID,
            channel = ALARM_CHANNEL,
            icon = R.drawable.lucide_bell,
            // A reading that comes late finds the level past the target, and says so.
            title = if (levelPercent >= target + PASSED_BY_PERCENT) {
                texts.T(R.string.target_passed_title, target)
            } else {
                texts.T(R.string.target_reached_title, target)
            },
            body = texts.T(R.string.target_reached_body, levelPercent),
            preferences = preferences,
        )
    }

    fun warnAboutHeat(warning: HeatWarning, temperatureC: Float?, preferences: UserPreferences) {
        val texts = context.withLanguage(preferences.language)
        val temperature = texts.resolveText(temperatureText(temperatureC, preferences.temperatureUnit))
        show(
            id = HEAT_ID,
            channel = HEAT_CHANNEL,
            icon = R.drawable.lucide_thermometer,
            title = when (warning) {
                HeatWarning.WARM_NEAR_FULL -> texts.T(R.string.heat_warning_near_full_title)
                HeatWarning.HOT -> texts.T(R.string.heat_warning_hot_title, temperature)
                HeatWarning.VERY_HOT -> texts.T(R.string.heat_warning_very_hot_title, temperature)
            },
            body = when (warning) {
                HeatWarning.WARM_NEAR_FULL -> texts.T(R.string.decision_action_unplug_if_not_needed)
                HeatWarning.HOT -> texts.T(R.string.decision_action_cool_or_unplug)
                HeatWarning.VERY_HOT -> texts.T(R.string.decision_action_unplug_now)
            },
            preferences = preferences,
        )
    }

    @SuppressLint("MissingPermission")
    private fun show(id: Int, channel: String, icon: Int, title: String, body: String, preferences: UserPreferences): Boolean {
        createChannels(preferences.language)
        if (!context.showsNotifications(channel)) return false
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
        return true
    }

    /** Opens the app as its icon does. An app that is open comes to the front as it stands. */
    private fun openApp(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val PASSED_BY_PERCENT = 3
        const val ALARM_ID = 1
        const val HEAT_ID = 2
    }
}
