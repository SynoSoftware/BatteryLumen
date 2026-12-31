package com.synosoftware.battery.data

import com.synosoftware.battery.data.notification.ChargingNotificationManager
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.data.session.ChargeSessionRepository
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.plausibleTemperatureC

/**
 * Takes in every battery reading, whether the open app or the background job took it: stores it,
 * tells the person what it brings, and keeps what became of the alarm.
 */
class ChargeRecorder(
    private val sessions: ChargeSessionRepository,
    private val notifications: ChargingNotificationManager,
) {
    /** Returns true when the level passed the target with this reading. */
    suspend fun record(snapshot: BatterySnapshot, preferences: UserPreferences): Boolean {
        val news = sessions.recordSnapshot(snapshot, preferences.targetChargePercent)
        if (news.heatWarning != null && preferences.warnsAboutHeat) {
            notifications.warnAboutHeat(news.heatWarning, snapshot.plausibleTemperatureC, preferences)
        }
        if (news.alarmSessionId == null) return false

        val rang = notifications.ringAlarm(snapshot.levelPercent, preferences)
        sessions.saveAlarm(news.alarmSessionId, snapshot.timestampMs, rang)
        return true
    }
}
