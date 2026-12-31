package com.synosoftware.battery.ui.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.synosoftware.battery.R
import com.synosoftware.battery.data.battery.AppAccess
import com.synosoftware.battery.data.battery.BatteryUse
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.domain.AlarmResult
import com.synosoftware.battery.domain.BatteryDecision
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.SessionAssessment
import java.time.LocalDate

enum class BatteryTab(
    @StringRes val titleRes: Int,
    @StringRes val navLabelRes: Int,
    @DrawableRes val iconRes: Int,
) {
    NOW(R.string.navigation_now, R.string.navigation_now, R.drawable.lucide_battery_charging),
    HEALTH(R.string.health_title, R.string.navigation_health, R.drawable.lucide_heart),
    CHARGES(R.string.navigation_charges, R.string.navigation_charges, R.drawable.lucide_history),
    HOW_IT_WORKS(R.string.info_title, R.string.navigation_info, R.drawable.lucide_info),
}

/** The cards of the Settings screen, in their order on it. */
enum class SettingsCard {
    ALARM,
    BACKGROUND_RECORDING,
    DESIGN_CAPACITY,
    TEMPERATURE_UNIT,
    THEME,
}

data class SessionRow(
    val session: ChargeSessionMetrics,
    val assessment: SessionAssessment,
)

/** The charges that ended on one day, newest first. A running charge belongs to the day of its last reading. */
data class ChargeDay(
    val date: LocalDate,
    val charges: List<SessionRow>,
) {
    /** Null when no charge of the day has a temperature. */
    val maxTemperatureC: Float?
        get() = charges.mapNotNull { it.session.maxTemperatureC }.maxOrNull()

    val missedChargeCount: Int
        get() = charges.count { it.session.followsMissedCharge }
}

/** Why the alarm cannot ring, or not always. */
enum class AlarmFault {
    NOTIFICATIONS_OFF,

    /** It rings only while the app is open. */
    RECORDING_OFF,
    RESTRICTED,
}

data class BatteryUiState(
    val preferences: UserPreferences = UserPreferences(),
    val currentSnapshot: BatterySnapshot? = null,
    val decision: BatteryDecision? = null,
    val activeSession: SessionRow? = null,
    /** The days with finished charges, newest first. */
    val finishedDays: List<ChargeDay> = emptyList(),
    /** The readings kept for [latestCharge], oldest first. */
    val latestReadings: List<ChargeReading> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val health: BatteryHealth = BatteryHealth(),
    /** One point for each useful charge, oldest first. */
    val healthTrend: List<CapacityPoint> = emptyList(),
    val access: AppAccess = AppAccess(),
) {
    /** The running charge, or else the last one. */
    val latestCharge: SessionRow?
        get() = activeSession ?: finishedDays.firstOrNull()?.charges?.first()

    /** Every day with charges, newest first. The running charge leads today. */
    val chargeDays: List<ChargeDay>
        get() = when {
            activeSession == null -> finishedDays
            finishedDays.firstOrNull()?.date == today -> listOf(ChargeDay(today, todaysCharges)) + finishedDays.drop(1)
            else -> listOf(ChargeDay(today, todaysCharges)) + finishedDays
        }

    fun charge(sessionId: Long): SessionRow? {
        return activeSession?.takeIf { it.session.id == sessionId }
            ?: finishedDays.firstNotNullOfOrNull { day -> day.charges.find { it.session.id == sessionId } }
    }

    val todaysCharges: List<SessionRow>
        get() = listOfNotNull(activeSession) + finishedDays.firstOrNull()?.takeIf { it.date == today }?.charges.orEmpty()

    val alarmFault: AlarmFault?
        get() = when {
            !access.showsAlarm -> AlarmFault.NOTIFICATIONS_OFF
            !preferences.recordsInBackground -> AlarmFault.RECORDING_OFF
            access.batteryUse == BatteryUse.RESTRICTED -> AlarmFault.RESTRICTED
            else -> null
        }

    /** What became of the alarm in today's latest charge, while it still stands at the same level. */
    val alarmResult: AlarmResult?
        get() = todaysCharges.firstOrNull()?.session?.alarm
            ?.takeIf { it.targetPercent == preferences.targetChargePercent }
}

sealed interface BatteryEvent {
    data class TargetReached(val targetPercent: Int) : BatteryEvent

    /** A reading could not be stored, so neither the charge nor the alarm can be relied on. */
    data object RecordingFailed : BatteryEvent

    /** An export ended; [saved] is false when the chosen document could not be written. */
    data class Exported(val saved: Boolean) : BatteryEvent
}
