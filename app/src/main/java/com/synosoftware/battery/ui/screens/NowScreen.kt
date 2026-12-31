package com.synosoftware.battery.ui.screens

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TARGET_PERCENTS
import com.synosoftware.battery.data.preferences.TARGET_STEP_PERCENT
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.FULL_PERCENT
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.StressLevel
import com.synosoftware.battery.domain.chargeCourse
import com.synosoftware.battery.domain.plausibleTemperatureC
import com.synosoftware.battery.domain.summarize
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TR
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.i18n.UiText
import com.synosoftware.battery.i18n.appLocale
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.decisionActionText
import com.synosoftware.battery.i18n.decisionReasonText
import com.synosoftware.battery.i18n.durationText
import com.synosoftware.battery.i18n.healthAnswerText
import com.synosoftware.battery.i18n.rememberTimeTexts
import com.synosoftware.battery.i18n.stressText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.components.ActionLine
import com.synosoftware.battery.ui.components.AlarmLine
import com.synosoftware.battery.ui.components.AllowAlarmButton
import com.synosoftware.battery.ui.components.AnswerTitle
import com.synosoftware.battery.ui.components.AppButton
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.BATTERY_HEIGHT
import com.synosoftware.battery.ui.components.BatteryHero
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.ChargeMark
import com.synosoftware.battery.ui.components.ChargeProgress
import com.synosoftware.battery.ui.components.ChargingSummaryLine
import com.synosoftware.battery.ui.components.DayStrip
import com.synosoftware.battery.ui.components.HeroTag
import com.synosoftware.battery.ui.components.LightBattery
import com.synosoftware.battery.ui.components.LucideIcon
import com.synosoftware.battery.ui.components.NextIcon
import com.synosoftware.battery.ui.components.QuietLine
import com.synosoftware.battery.ui.components.SmallBattery
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone
import com.synosoftware.battery.ui.components.TemperatureScale
import com.synosoftware.battery.ui.components.levelOffset
import com.synosoftware.battery.ui.model.AlarmFault
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.SessionRow
import com.synosoftware.battery.ui.model.SettingsCard
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.caution
import com.synosoftware.battery.ui.theme.heat
import com.synosoftware.battery.ui.theme.heatGlow

@Composable
fun NowScreen(
    state: BatteryUiState,
    onAlarmMoved: (byPercent: Int) -> Unit,
    onAccessChanged: () -> Unit,
    onRecordingNoteClosed: () -> Unit,
    onOpenCharge: (sessionId: Long) -> Unit,
    onOpenHealth: () -> Unit,
    onOpenSettings: (SettingsCard) -> Unit,
    contentPadding: PaddingValues,
) {
    val preferences = state.preferences
    val times = rememberTimeTexts(state.today)

    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (preferences.recordsInBackground && !preferences.recordingNoteRead) {
                RecordingNote(onClose = onRecordingNoteClosed)
            }
            Answer(state)
            BatteryNow(state, times, onAccessChanged, onOpenSettings)
            AlarmControl(preferences.targetChargePercent, onAlarmMoved)
        }
        Column(
            Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.latestCharge?.let { charge -> LatestChargeCard(state, charge, times, onOpenCharge) }
            if (!state.health.isWaiting) HealthCard(state.health, onOpenHealth)
            if (state.todaysCharges.size > 1) TodayCard(state, times)
        }
    }
}

/** How the battery stands now, why, and what to do. */
@Composable
private fun Answer(state: BatteryUiState) {
    val snapshot = state.currentSnapshot
    val decision = state.decision
    val titleStyle = MaterialTheme.typography.displaySmall
    if (snapshot == null || decision == null) {
        AnswerTitle(T(R.string.now_waiting), warns = false, style = titleStyle)
        QuietLine(T(R.string.first_reading_hint))
        return
    }
    AnswerTitle(stressText(decision.stress).asString(), warns = decision.stress >= StressLevel.HIGH_STRESS, style = titleStyle)
    val locale = LocalContext.current.appLocale
    val reason = decisionReasonText(decision.reason, snapshot, state.activeSession?.session).asString()
    QuietLine(reason.replaceFirstChar { it.titlecase(locale) })
    decisionActionText(decision.action)?.let { ActionLine(it.asString()) }
}

@Composable
private fun BatteryNow(
    state: BatteryUiState,
    times: TimeTexts,
    onAccessChanged: () -> Unit,
    onOpenSettings: (SettingsCard) -> Unit,
) {
    val snapshot = state.currentSnapshot
    val levelPercent = snapshot?.levelPercent
    val temperatureC = snapshot?.plausibleTemperatureC
    val alarmPercent = state.preferences.targetChargePercent
    val fault = state.alarmFault
    val fontScale = LocalDensity.current.fontScale

    // An alarm at 100% rings when the battery is full, so one text says both.
    val minutesToFull = state.decision?.timeToFullMinutes
        ?.takeIf { it > 0 && alarmPercent != FULL_PERCENT }
    val alarmTop = alarmTextTop(alarmPercent, hasFullAbove = minutesToFull != null, hasButton = fault != null, fontScale)
    val level = levelPercent?.let { T(R.string.value_percent, it) }

    BatteryHero(
        battery = {
            LightBattery(
                percent = levelPercent,
                color = MaterialTheme.colorScheme.heatGlow(temperatureC),
                figure = level.orEmpty(),
                description = level?.let { T(R.string.battery_level, it) } ?: T(R.string.now_waiting),
                alarm = AlarmLine(alarmPercent, textCenter = alarmTop + 10.dp * fontScale, isOff = fault != null),
                // Android stops these drawings itself while the screen is off.
                moves = snapshot?.isCharging == true && ValueAnimator.areAnimatorsEnabled(),
            )
        },
    ) {
        if (minutesToFull != null) {
            HeroTag(T(R.string.charging_state_full), timeLeftText(minutesToFull).asString(), top = (-2).dp)
        }
        HeroTag(
            name = T(R.string.alarm_title),
            value = alarmText(state, times)?.asString(),
            top = alarmTop,
            iconRes = if (fault != null) R.drawable.lucide_bell_off else R.drawable.lucide_bell,
            iconTint = if (fault != null) MaterialTheme.colorScheme.caution else MaterialTheme.colorScheme.onSurface,
            control = fault?.let {
                { AlarmRepair(it, onAccessChanged, onOpenSettings) }
            },
        )
        if (snapshot != null) {
            Temperature(temperatureC, state.preferences.temperatureUnit, Modifier.align(Alignment.BottomStart))
        }
    }
}

/**
 * The alarm's text stands at its level, below the text about full and above the temperature, and
 * the dashed line bends to it. A fault can take two lines and has a button below it.
 */
private fun alarmTextTop(alarmPercent: Int, hasFullAbove: Boolean, hasButton: Boolean, fontScale: Float): Dp {
    val highest = if (hasFullAbove) 46.dp * fontScale else (-2).dp
    val textHeight = if (hasButton) 60.dp * fontScale + 52.dp else 40.dp * fontScale
    val lowest = (BATTERY_HEIGHT - 72.dp * fontScale - textHeight).coerceAtLeast(highest)
    return (levelOffset(alarmPercent) - 10.dp * fontScale).coerceIn(highest, lowest)
}

private fun timeLeftText(minutes: Int): UiText = TR(R.string.time_left, durationText(minutes * 60L))

/** What became of the alarm, what keeps it from ringing, or when it will ring. Null when nothing is known. */
private fun alarmText(state: BatteryUiState, times: TimeTexts): UiText? {
    val snapshot = state.currentSnapshot
    val result = state.alarmResult
    val fault = state.alarmFault
    val minutesLeft = state.decision?.timeToTargetMinutes
    return when {
        result != null && !result.rang -> TR(R.string.alarm_did_not_ring)
        fault != null -> when (fault) {
            AlarmFault.NOTIFICATIONS_OFF -> TR(R.string.alarm_notifications_off)
            AlarmFault.RECORDING_OFF -> TR(R.string.alarm_recording_off)
            AlarmFault.RESTRICTED -> TR(R.string.alarm_restricted)
        }
        result != null -> TR(R.string.alarm_rang_at, times.time(result.timeMs))
        snapshot == null || !snapshot.isPluggedIn -> null
        snapshot.levelPercent >= state.preferences.targetChargePercent -> TR(R.string.alarm_passed)
        else -> minutesLeft?.let(::timeLeftText)
    }
}

@Composable
private fun AlarmRepair(fault: AlarmFault, onAccessChanged: () -> Unit, onOpenSettings: (SettingsCard) -> Unit) {
    when (fault) {
        AlarmFault.NOTIFICATIONS_OFF -> AllowAlarmButton(onAnswered = onAccessChanged)
        AlarmFault.RECORDING_OFF, AlarmFault.RESTRICTED -> AppButton(
            label = T(R.string.settings_title),
            iconRes = R.drawable.lucide_settings,
            description = T(R.string.action_open_recording_settings),
            onClick = { onOpenSettings(SettingsCard.BACKGROUND_RECORDING) },
        )
    }
}

@Composable
private fun Temperature(temperatureC: Float?, unit: TemperatureUnit, modifier: Modifier) {
    Column(modifier) {
        if (temperatureC == null) {
            QuietLine(T(R.string.temperature_missing))
        } else {
            AppText(
                text = temperatureText(temperatureC, unit).asString(),
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
            )
            TemperatureScale(temperatureC, unit)
        }
    }
}

@Composable
private fun AlarmControl(alarmPercent: Int, onMoved: (byPercent: Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppText(
            text = T(R.string.alarm_at),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        StepButton(
            iconRes = R.drawable.lucide_minus,
            description = T(R.string.action_alarm_lower, TARGET_STEP_PERCENT),
            enabled = alarmPercent > TARGET_PERCENTS.first,
            onClick = { onMoved(-TARGET_STEP_PERCENT) },
        )
        AppText(
            text = T(R.string.value_percent, alarmPercent),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 64.dp),
        )
        StepButton(
            iconRes = R.drawable.lucide_plus,
            description = T(R.string.action_alarm_higher, TARGET_STEP_PERCENT),
            enabled = alarmPercent < TARGET_PERCENTS.last,
            onClick = { onMoved(TARGET_STEP_PERCENT) },
        )
    }
}

@Composable
private fun StepButton(iconRes: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f),
        ),
    ) {
        LucideIcon(resId = iconRes, contentDescription = description, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun LatestChargeCard(
    state: BatteryUiState,
    charge: SessionRow,
    times: TimeTexts,
    onOpen: (sessionId: Long) -> Unit,
) {
    val session = charge.session
    val isRunning = session.status == SessionStatus.ACTIVE
    val course = remember(session, state.latestReadings) { chargeCourse(session, state.latestReadings) }
    val startTime = times.time(session.startedAtMs)
    AppCard(onClick = { onOpen(session.id) }, spacing = 8.dp) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            CardTitle(T(if (isRunning) R.string.charge_this else R.string.charge_last), Modifier.weight(1f))
            ChargeMark(session, state.currentSnapshot?.chargingState, state.preferences.temperatureUnit)
            NextIcon()
        }
        ChargeProgress(
            course = course,
            startTime = if (isRunning) startTime else "${times.day(times.date(session.startedAtMs))} $startTime",
            endTime = if (isRunning) T(R.string.time_now) else times.time(session.lastSeenAtMs),
        )
    }
}

@Composable
private fun HealthCard(health: BatteryHealth, onOpen: () -> Unit) {
    val figure = when {
        health.percent != null -> T(R.string.health_approx_percent, health.percent)
        health.capacityMah != null -> T(R.string.value_mah, health.capacityMah)
        else -> null
    }
    AppCard(onClick = onOpen) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallBattery(health.percent, MaterialTheme.colorScheme.heat(NORMAL_C), height = 64.dp)
            Column(Modifier.weight(1f)) {
                QuietLine(T(R.string.health_title))
                if (figure != null) AppText(text = figure, style = MaterialTheme.typography.headlineSmall)
                AppText(text = healthAnswerText(health).asString(), style = MaterialTheme.typography.bodyMedium)
            }
            NextIcon()
        }
    }
}

/** Shown from the second charge of a day on, because one charge has its own card. */
@Composable
private fun TodayCard(state: BatteryUiState, times: TimeTexts) {
    val unit = state.preferences.temperatureUnit
    val charges = state.todaysCharges.map { it.session }
    AppCard(spacing = 8.dp) {
        CardTitle(T(R.string.today_title))
        ChargingSummaryLine(summarize(charges), unit)
        DayStrip(charges, state.today, times, unit)
    }
}

/** Tells a new user once that the app records in the background. */
@Composable
private fun RecordingNote(onClose: () -> Unit) {
    AppCard(Modifier.padding(bottom = 16.dp)) {
        StatusLine(text = T(R.string.now_recording_note), tone = StatusTone.NEUTRAL) {
            AppButton(
                label = T(R.string.action_ok),
                iconRes = R.drawable.lucide_check,
                description = T(R.string.action_close_note),
                onClick = onClose,
            )
        }
    }
}
