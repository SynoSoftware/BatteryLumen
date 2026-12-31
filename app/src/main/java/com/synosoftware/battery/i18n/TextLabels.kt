package com.synosoftware.battery.i18n

import com.synosoftware.battery.R
import com.synosoftware.battery.data.battery.BatteryUse
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.domain.BatteryCondition
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.ChargingIssue
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingSummary
import com.synosoftware.battery.domain.DecisionAction
import com.synosoftware.battery.domain.DecisionReason
import com.synosoftware.battery.domain.EvidenceGrade
import com.synosoftware.battery.domain.HealthDoubt
import com.synosoftware.battery.domain.HealthVerdict
import com.synosoftware.battery.domain.MIN_COUNTER_LEVEL_PERCENT
import com.synosoftware.battery.domain.MIN_USEFUL_GAIN_PERCENT
import com.synosoftware.battery.domain.MIN_USEFUL_MINUTES
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.SessionFlaw
import com.synosoftware.battery.domain.Signal
import com.synosoftware.battery.domain.SignalState
import com.synosoftware.battery.domain.StressLevel
import com.synosoftware.battery.domain.TOO_HOT_C
import com.synosoftware.battery.domain.isMonitored
import com.synosoftware.battery.domain.stateOf

fun languageText(language: AppLanguage): UiText = when (language) {
    AppLanguage.ENGLISH -> TR(R.string.language_name_en)
    AppLanguage.PORTUGUESE -> TR(R.string.language_name_pt)
    AppLanguage.GERMAN -> TR(R.string.language_name_de)
    AppLanguage.FRENCH -> TR(R.string.language_name_fr)
}

fun themeText(mode: ThemeMode): UiText = when (mode) {
    ThemeMode.SYSTEM -> TR(R.string.settings_theme_system)
    ThemeMode.LIGHT -> TR(R.string.settings_theme_light)
    ThemeMode.DARK -> TR(R.string.settings_theme_dark)
}

fun evidenceText(grade: EvidenceGrade): UiText = when (grade) {
    EvidenceGrade.MEASURED -> TR(R.string.evidence_measured)
    EvidenceGrade.ESTIMATED -> TR(R.string.evidence_estimated)
    EvidenceGrade.INFERRED -> TR(R.string.evidence_inferred)
    EvidenceGrade.EXPERIMENTAL -> TR(R.string.evidence_experimental)
}

fun percentRangeText(range: IntRange): UiText {
    if (range.first == range.last) return TR(R.string.value_percent, range.first)
    return TR(R.string.value_percent_range, range.first, range.last)
}

fun capacityRangeText(range: IntRange): UiText {
    if (range.first == range.last) return TR(R.string.value_mah, range.first)
    return TR(R.string.value_mah_range, range.first, range.last)
}

fun healthVerdictText(verdict: HealthVerdict): UiText = when (verdict) {
    HealthVerdict.HOLDS_CHARGE -> TR(R.string.health_verdict_holds_charge)
    HealthVerdict.NEARLY_WORN -> TR(R.string.health_verdict_nearly_worn)
    HealthVerdict.WORN -> TR(R.string.health_verdict_worn)
    HealthVerdict.VERY_WORN -> TR(R.string.health_verdict_very_worn)
}

/** The health in one figure: the percent, or the capacity while there is no percent. Null without both. */
fun healthFigureText(health: BatteryHealth): UiText? = when {
    health.percent != null -> TR(R.string.health_approx_percent, health.percent)
    health.capacityMah != null -> TR(R.string.value_mah, health.capacityMah)
    else -> null
}

/** The one line that answers how the battery is, or says why the app cannot tell. */
fun healthAnswerText(health: BatteryHealth): UiText = when {
    health.finding is HealthDoubt -> healthDoubtText(health.finding)
    health.finding is HealthVerdict -> healthVerdictText(health.finding)
    health.percent != null -> TR(R.string.health_first_estimate)
    health.capacityMah != null -> TR(R.string.health_capacity_title)
    else -> when (health.counterState) {
        null -> TR(R.string.waiting_for_battery_data)
        SignalState.MISSING -> TR(R.string.health_counter_missing)
        SignalState.IMPLAUSIBLE -> TR(R.string.health_counter_implausible)
        // The counter is there, and the level is too low for one reading to give a figure.
        SignalState.REPORTED -> TR(R.string.health_level_too_low, MIN_COUNTER_LEVEL_PERCENT)
    }
}

fun healthDoubtText(doubt: HealthDoubt): UiText = when (doubt) {
    HealthDoubt.WEAR_NOT_TRACKED -> TR(R.string.health_doubt_wear)
    HealthDoubt.DESIGN_CAPACITY -> TR(R.string.health_doubt_design_capacity)
}

fun conditionText(condition: BatteryCondition): UiText = when (condition) {
    BatteryCondition.GOOD -> TR(R.string.condition_good)
    BatteryCondition.COLD -> TR(R.string.condition_cold)
    BatteryCondition.OVERHEATED -> TR(R.string.condition_overheated)
    BatteryCondition.OVER_VOLTAGE -> TR(R.string.condition_over_voltage)
    BatteryCondition.FAILING -> TR(R.string.condition_failing)
    BatteryCondition.DEAD -> TR(R.string.condition_dead)
}

fun batteryUseText(use: BatteryUse): UiText = when (use) {
    BatteryUse.RESTRICTED -> TR(R.string.battery_use_restricted)
    BatteryUse.OPTIMIZED -> TR(R.string.battery_use_optimized)
    BatteryUse.UNRESTRICTED -> TR(R.string.battery_use_unrestricted)
}

fun signalText(signal: Signal): UiText = when (signal) {
    Signal.TEMPERATURE -> TR(R.string.temperature_label)
    Signal.VOLTAGE -> TR(R.string.voltage_label)
    Signal.CURRENT -> TR(R.string.current_label)
    Signal.CHARGE_COUNTER -> TR(R.string.signal_charge_counter)
    Signal.CYCLE_COUNT -> TR(R.string.fact_cycles)
    Signal.CONDITION -> TR(R.string.fact_condition)
    Signal.ANDROID_HEALTH -> TR(R.string.fact_android_health)
}

/** What the phone reports for [signal], or that it reports nothing usable. */
fun signalValueText(snapshot: BatterySnapshot, signal: Signal, unit: TemperatureUnit): UiText {
    val value = when (signal) {
        Signal.TEMPERATURE -> temperatureText(snapshot.temperatureC, unit)
        Signal.VOLTAGE -> snapshot.voltageMv?.let { TR(R.string.value_mv, it) }
        Signal.CURRENT -> snapshot.currentUa?.let { TR(R.string.value_ma, it / 1000) }
        Signal.CHARGE_COUNTER -> snapshot.chargeCounterUah?.let { TR(R.string.value_mah, it / 1000) }
        Signal.CYCLE_COUNT -> snapshot.cycleCount?.let { TR(R.string.value_count, it) }
        Signal.CONDITION -> snapshot.condition?.let { conditionText(it) }
        Signal.ANDROID_HEALTH -> snapshot.androidHealthPercent?.let { TR(R.string.value_percent, it) }
    }
    return when (snapshot.stateOf(signal)) {
        SignalState.REPORTED -> value ?: TR(R.string.signal_missing)
        SignalState.MISSING -> TR(R.string.signal_missing)
        SignalState.IMPLAUSIBLE -> TR(R.string.signal_implausible)
    }
}

/** What the app cannot do while the phone gives no usable [signal]; null when nothing changes. */
fun signalLossText(signal: Signal): UiText? = when (signal) {
    Signal.TEMPERATURE -> TR(R.string.signal_loss_temperature)
    Signal.CURRENT -> TR(R.string.signal_loss_current)
    Signal.CHARGE_COUNTER -> TR(R.string.signal_loss_charge_counter)
    Signal.CYCLE_COUNT -> TR(R.string.signal_loss_cycle_count)
    Signal.ANDROID_HEALTH -> TR(R.string.signal_loss_android_health)
    Signal.VOLTAGE, Signal.CONDITION -> null
}

fun stressText(stress: StressLevel): UiText = when (stress) {
    StressLevel.GOOD -> TR(R.string.stress_good)
    StressLevel.NORMAL -> TR(R.string.stress_normal)
    StressLevel.HIGH_STRESS -> TR(R.string.stress_high)
    StressLevel.SEVERE_STRESS -> TR(R.string.stress_severe)
}

/** Why the advice is what it is. A line that starts with the charger starts in lower case. */
fun decisionReasonText(reason: DecisionReason, snapshot: BatterySnapshot, session: ChargeSessionMetrics?): UiText {
    val charger = chargerText(snapshot.chargingSource)
    fun spent(counter: (ChargeSessionMetrics) -> Long): UiText {
        return exposureText(session?.let(counter) ?: 0L, isApproximate = session?.isMonitored != true)
    }
    return when (reason) {
        DecisionReason.HOT_CHARGING -> {
            val isTooHot = snapshot.temperatureC != null && snapshot.temperatureC >= TOO_HOT_C
            TR(if (isTooHot) R.string.decision_reason_too_hot else R.string.decision_reason_hot, charger)
        }
        DecisionReason.WARM_CHARGING -> TR(R.string.decision_reason_warm, charger)
        DecisionReason.HOT_EARLIER -> TR(R.string.decision_reason_hot_earlier)
        DecisionReason.WARM_NEAR_FULL -> TR(R.string.decision_reason_warm_near_full)
        DecisionReason.NEAR_FULL -> TR(R.string.decision_reason_near_full)
        DecisionReason.NEAR_FULL_LONG -> TR(R.string.decision_reason_near_full_long, spent { it.timeAbove90Sec })
        DecisionReason.HOT_ABOVE_85_LONG -> TR(R.string.decision_reason_hot_above_85_long, spent { it.timeHotAndAbove85Sec })
        DecisionReason.VERY_HOT_NEAR_FULL_LONG ->
            TR(R.string.decision_reason_very_hot_near_full_long, spent { it.timeVeryHotAndAbove90Sec })
        DecisionReason.COLD_FAST_CHARGE -> TR(R.string.decision_reason_cold_fast_charge)
        DecisionReason.FAST_CHARGE_HEAT -> TR(R.string.decision_reason_fast_charge_heat)
        DecisionReason.FAST_CHARGE_NEAR_FULL -> TR(R.string.decision_reason_fast_charge_near_full)
        DecisionReason.PAUSED -> TR(R.string.decision_reason_paused)
        DecisionReason.HOT_ON_BATTERY -> TR(R.string.decision_reason_hot_on_battery)
        DecisionReason.ON_BATTERY -> TR(R.string.decision_reason_not_charging)
        DecisionReason.TEMPERATURE_UNAVAILABLE -> TR(R.string.decision_reason_temperature_unavailable)
        DecisionReason.REASONABLE -> charger
    }
}

/** Null when nothing needs doing. */
fun decisionActionText(action: DecisionAction): UiText? = when (action) {
    DecisionAction.NONE -> null
    DecisionAction.UNPLUG_NOW -> TR(R.string.decision_action_unplug_now)
    DecisionAction.UNPLUG -> TR(R.string.decision_action_unplug)
    DecisionAction.UNPLUG_IF_NOT_NEEDED -> TR(R.string.decision_action_unplug_if_not_needed)
    DecisionAction.SLOW_CHARGE_COLD -> TR(R.string.decision_action_slow_charge_cold)
    DecisionAction.COOL -> TR(R.string.decision_action_cool)
    DecisionAction.COOL_OR_UNPLUG -> TR(R.string.decision_action_cool_or_unplug)
    DecisionAction.AVOID_FULL -> TR(R.string.decision_action_avoid_full)
    DecisionAction.CONTINUE -> TR(R.string.decision_action_continue)
}

fun chargingSummaryText(summary: ChargingSummary, unit: TemperatureUnit): UiText = when (summary.issue) {
    ChargingIssue.VERY_HOT -> TR(R.string.charging_very_hot, temperatureText(summary.maxTemperatureC, unit))
    ChargingIssue.HOT_LONG -> TR(R.string.charging_hot_for, exposureText(summary.hotSec, summary.isApproximate))
    ChargingIssue.HOT -> TR(R.string.charging_hot, temperatureText(summary.maxTemperatureC, unit))
    ChargingIssue.NEAR_FULL_LONG -> TR(R.string.decision_reason_near_full_long, exposureText(summary.above90Sec, summary.isApproximate))
    ChargingIssue.NONE -> TR(R.string.stress_good)
}

/** The charger inside a sentence, as in "Hot, on a wireless charger". */
fun chargerText(source: ChargingSource): UiText = when (source) {
    ChargingSource.USB -> TR(R.string.charger_usb)
    ChargingSource.AC -> TR(R.string.charger_ac)
    ChargingSource.WIRELESS -> TR(R.string.charger_wireless)
    ChargingSource.DOCK -> TR(R.string.charger_dock)
    ChargingSource.NONE, ChargingSource.UNKNOWN -> TR(R.string.charger_unknown)
}

fun chargingSourceText(source: ChargingSource): UiText = when (source) {
    ChargingSource.NONE -> TR(R.string.charging_source_none)
    ChargingSource.UNKNOWN -> TR(R.string.charging_source_unknown)
    ChargingSource.USB -> TR(R.string.charging_source_usb)
    ChargingSource.AC -> TR(R.string.charging_source_ac)
    ChargingSource.WIRELESS -> TR(R.string.charging_source_wireless)
    ChargingSource.DOCK -> TR(R.string.charging_source_dock)
}

/** Whether the health estimate uses the charge, and for one it does not use, what it lacked. */
fun healthUseText(assessment: SessionAssessment, unit: TemperatureUnit): UiText = when (assessment) {
    SessionAssessment.Running -> TR(R.string.charge_use_running, MIN_USEFUL_GAIN_PERCENT)
    is SessionAssessment.Useful -> TR(R.string.charge_use_used)
    is SessionAssessment.Weak -> TR(R.string.charge_use_not, flawText(assessment.flaw, unit))
    SessionAssessment.Incomplete -> TR(R.string.charge_use_not, TR(R.string.charge_flaw_incomplete))
}

private fun flawText(flaw: SessionFlaw, unit: TemperatureUnit): UiText {
    return when (flaw) {
        SessionFlaw.NO_COUNTER -> TR(R.string.charge_flaw_no_counter)
        SessionFlaw.SMALL_GAIN -> TR(R.string.charge_flaw_gain, MIN_USEFUL_GAIN_PERCENT)
        SessionFlaw.SHORT -> TR(R.string.charge_flaw_short, MIN_USEFUL_MINUTES)
        SessionFlaw.WIRELESS -> TR(R.string.charge_flaw_wireless)
        SessionFlaw.TOO_HOT -> TR(R.string.charge_flaw_hot, temperatureLimitText(TOO_HOT_C, unit))
        SessionFlaw.IMPLAUSIBLE -> TR(R.string.charge_flaw_implausible)
    }
}
