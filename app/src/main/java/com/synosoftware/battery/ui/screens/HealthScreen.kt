package com.synosoftware.battery.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.domain.BatteryCondition
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.CapacityTrend
import com.synosoftware.battery.domain.HealthDoubt
import com.synosoftware.battery.domain.HealthVerdict
import com.synosoftware.battery.domain.MIN_TREND_DAYS
import com.synosoftware.battery.domain.MIN_TREND_SESSIONS
import com.synosoftware.battery.domain.MIN_USEFUL_CAPACITY_SESSION_COUNT
import com.synosoftware.battery.domain.NEWEST_CAPACITY_SESSION_COUNT
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.capacityRangeText
import com.synosoftware.battery.i18n.conditionText
import com.synosoftware.battery.i18n.healthAnswerText
import com.synosoftware.battery.i18n.healthFigureText
import com.synosoftware.battery.i18n.percentRangeText
import com.synosoftware.battery.i18n.rememberTimeTexts
import com.synosoftware.battery.ui.components.ActionLine
import com.synosoftware.battery.ui.components.AnswerTitle
import com.synosoftware.battery.ui.components.AppButton
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.BATTERY_HEIGHT
import com.synosoftware.battery.ui.components.BatteryHero
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.FactRow
import com.synosoftware.battery.ui.components.HeroTag
import com.synosoftware.battery.ui.components.LightBattery
import com.synosoftware.battery.ui.components.QuietLine
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone
import com.synosoftware.battery.ui.components.TrendGraph
import com.synosoftware.battery.ui.components.levelOffset
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.SettingsCard
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heat
import com.synosoftware.battery.ui.theme.heatGlow
import kotlin.math.roundToInt

@Composable
fun HealthScreen(
    state: BatteryUiState,
    onOpenSettings: (SettingsCard) -> Unit,
    contentPadding: PaddingValues,
) {
    val health = state.health
    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Answer(health)
            BatteryLeft(health, state.preferences.designCapacityMah, onOpenSettings)
            Evidence(health, onOpenSettings)
        }
        if (health.capacityMah != null) {
            TrendCard(
                trend = health.trend,
                points = state.healthTrend,
                // Without a percent on the screen, the graph shows the capacity itself.
                designCapacityMah = state.preferences.designCapacityMah.takeIf { health.percent != null },
                times = rememberTimeTexts(state.today),
            )
        }
    }
}

@Composable
private fun Answer(health: BatteryHealth) {
    val action = when (health.finding as? HealthVerdict) {
        HealthVerdict.WORN -> T(R.string.health_action_worn)
        HealthVerdict.VERY_WORN -> T(R.string.health_action_very_worn)
        HealthVerdict.HOLDS_CHARGE, HealthVerdict.NEARLY_WORN, null -> null
    }
    AnswerTitle(
        text = healthAnswerText(health).asString(),
        warns = action != null || health.finding is HealthDoubt,
        style = MaterialTheme.typography.headlineMedium,
    )
    if (action != null) ActionLine(action)
    when {
        health.capacityMah != null -> QuietLine(T(R.string.health_source))
        !health.isWaiting -> QuietLine(T(R.string.health_other_features))
    }
}

/** The outline is the battery when it was new, and the light is what is left of it. */
@Composable
private fun BatteryLeft(health: BatteryHealth, designCapacityMah: Int?, onOpenSettings: (SettingsCard) -> Unit) {
    val percent = health.percent
    val capacityMah = health.capacityMah
    val figure = when {
        percent != null -> T(R.string.value_percent, percent)
        capacityMah != null -> T(R.string.value_count, capacityMah)
        else -> ""
    }
    val caption = when {
        percent != null -> T(R.string.health_about)
        capacityMah != null -> T(R.string.unit_mah)
        else -> null
    }
    BatteryHero(
        battery = {
            LightBattery(
                // A new battery can hold a little more than its data sheet says.
                percent = percent?.coerceAtMost(100),
                color = MaterialTheme.colorScheme.heatGlow(NORMAL_C),
                figure = figure,
                description = (healthFigureText(health) ?: healthAnswerText(health)).asString(),
                caption = caption,
            )
        },
    ) {
        if (capacityMah != null) {
            CapacityTags(health, capacityMah, designCapacityMah) { onOpenSettings(SettingsCard.DESIGN_CAPACITY) }
        }
        if (health.cycleCount != null) {
            Column(Modifier.align(Alignment.BottomStart)) {
                AppText(T(R.string.value_count, health.cycleCount), style = MaterialTheme.typography.headlineSmall)
                QuietLine(T(R.string.fact_cycles))
            }
        }
    }
}

@Composable
private fun CapacityTags(health: BatteryHealth, capacityMah: Int, designCapacityMah: Int?, onSetCapacity: () -> Unit) {
    val setButton: @Composable (label: String) -> Unit = { label ->
        AppButton(
            label = label,
            iconRes = R.drawable.lucide_pencil,
            description = T(R.string.action_edit_design_capacity),
            onClick = onSetCapacity,
        )
    }
    if (designCapacityMah == null) {
        HeroTag(
            name = T(R.string.settings_design_title),
            value = T(R.string.health_design_needed),
            top = 92.dp,
            control = { setButton(T(R.string.action_set)) },
        )
        return
    }

    val fontScale = LocalDensity.current.fontScale
    val isDoubtful = health.finding == HealthDoubt.DESIGN_CAPACITY
    HeroTag(
        name = T(R.string.health_when_new),
        value = T(R.string.value_mah, designCapacityMah),
        top = 0.dp,
        control = if (isDoubtful) ({ setButton(T(R.string.action_edit)) }) else null,
    )
    val highest = 48.dp * fontScale + if (isDoubtful) 52.dp else 0.dp
    val lowest = (BATTERY_HEIGHT - 116.dp * fontScale).coerceAtLeast(highest)
    HeroTag(
        name = T(R.string.time_now),
        value = T(R.string.value_mah, capacityMah),
        top = (levelOffset(health.percent ?: 100) - 4.dp).coerceIn(highest, lowest),
    )
}

/** What the figure rests on, and what the person should know about it. */
@Composable
private fun Evidence(health: BatteryHealth, onOpenSettings: (SettingsCard) -> Unit) {
    val percentRange = health.percentRange
    val capacityRange = health.capacityRangeMah
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (health.missedChargeCount > 0) {
            StatusLine(
                text = pluralStringResource(R.plurals.health_charges_missed, health.missedChargeCount, health.missedChargeCount),
                tone = StatusTone.CAUTION,
            ) {
                AppButton(
                    label = T(R.string.settings_title),
                    iconRes = R.drawable.lucide_settings,
                    description = T(R.string.action_open_recording_settings),
                    onClick = { onOpenSettings(SettingsCard.BACKGROUND_RECORDING) },
                )
            }
        }
        if (capacityRange != null) {
            FactRow(
                label = T(R.string.health_from_charges, health.usefulSessionCount.coerceAtMost(NEWEST_CAPACITY_SESSION_COUNT)),
                value = (percentRange?.let(::percentRangeText) ?: capacityRangeText(capacityRange)).asString(),
            )
        } else if (health.capacityMah != null) {
            FactRow(T(R.string.fact_based_on), T(R.string.health_reading_now))
            FactRow(T(R.string.fact_range), T(R.string.health_range_pending, MIN_USEFUL_CAPACITY_SESSION_COUNT))
        }
        if (health.condition != null && health.condition != BatteryCondition.GOOD) {
            FactRow(T(R.string.fact_condition), conditionText(health.condition).asString())
        }
        if (health.androidHealthPercent != null) {
            FactRow(T(R.string.fact_android_health), T(R.string.value_percent, health.androidHealthPercent))
        }
    }
}

@Composable
private fun TrendCard(trend: CapacityTrend, points: List<CapacityPoint>, designCapacityMah: Int?, times: TimeTexts) {
    fun months(days: Int) = (days / 30f).roundToInt()
    val answer: String
    val basis: String
    when (trend) {
        CapacityTrend.MoreSessionsNeeded -> {
            answer = T(R.string.health_trend_collecting)
            basis = T(R.string.health_trend_needs, MIN_TREND_SESSIONS, MIN_TREND_DAYS)
        }
        CapacityTrend.TooFewAlike -> {
            answer = T(R.string.health_trend_too_few_alike)
            basis = T(R.string.health_trend_alike_hint)
        }
        CapacityTrend.Noisy -> {
            answer = T(R.string.health_trend_noisy)
            basis = T(R.string.health_from_charges, points.size)
        }
        is CapacityTrend.Stable -> {
            answer = T(R.string.health_trend_stable, months(trend.days))
            basis = T(R.string.health_from_charges, trend.sessionCount)
        }
        is CapacityTrend.Lower -> {
            val months = months(trend.days)
            answer = pluralStringResource(R.plurals.health_trend_lower, months, trend.percent, months)
            val range = trend.percentRange
            basis = if (range.first == range.last) {
                T(R.string.health_from_charges, trend.sessionCount)
            } else {
                T(R.string.health_trend_range, range.first, range.last, trend.sessionCount)
            }
        }
    }
    val showsLine = trend is CapacityTrend.Stable || trend is CapacityTrend.Lower

    AppCard(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 20.dp), spacing = 0.dp) {
        QuietLine(T(R.string.health_trend_title))
        CardTitle(answer)
        QuietLine(basis)
        if (points.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TrendGraph(points, designCapacityMah, showsLine, times, description = answer)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                KeyEntry(
                    text = T(if (designCapacityMah != null) R.string.graph_one_charge else R.string.graph_one_charge_mah),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    isLine = false,
                )
                if (showsLine) KeyEntry(T(R.string.fact_trend), MaterialTheme.colorScheme.heat(NORMAL_C), isLine = true)
            }
        }
    }
}

@Composable
private fun KeyEntry(text: String, color: Color, isLine: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(if (isLine) Modifier.size(18.dp, 4.dp) else Modifier.size(8.dp)) {
            drawRoundRect(color, cornerRadius = CornerRadius(size.height / 2))
        }
        AppText(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
