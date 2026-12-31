package com.synosoftware.battery.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text as AppText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.ChargingIssue
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.ChargingSummary
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.WARM_C
import com.synosoftware.battery.domain.summarize
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.chargingSourceText
import com.synosoftware.battery.i18n.chargingSummaryText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.theme.caution
import com.synosoftware.battery.ui.theme.heat

private val ChargeSessionMetrics.isActive: Boolean
    get() = status == SessionStatus.ACTIVE

/** An icon and a word. Only the icon carries the colour. */
@Composable
private fun Mark(@DrawableRes iconRes: Int, tint: Color, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        AppText(text = text, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
    }
}

/**
 * What a charge does now, or what was hard on the battery. A warm charge gives its temperature,
 * so that its colour never tells it alone, and an easy charge has no mark. [chargingState] is the
 * phone's state now.
 */
@Composable
fun ChargeMark(session: ChargeSessionMetrics, chargingState: ChargingState?, unit: TemperatureUnit) {
    val scheme = MaterialTheme.colorScheme
    if (session.isActive) {
        when (chargingState) {
            ChargingState.FULL -> Mark(R.drawable.lucide_check, scheme.primary, T(R.string.charging_state_full))
            ChargingState.PAUSED -> Mark(R.drawable.lucide_pause, scheme.onSurfaceVariant, T(R.string.charging_state_paused))
            else -> Mark(R.drawable.lucide_zap, scheme.primary, T(R.string.charging_state_charging))
        }
        return
    }
    val summary = summarize(listOf(session))
    val maxTemperatureC = summary.maxTemperatureC
    val temperature = temperatureText(maxTemperatureC, unit).asString()
    when (summary.issue) {
        ChargingIssue.VERY_HOT, ChargingIssue.HOT_LONG, ChargingIssue.HOT ->
            Mark(R.drawable.lucide_triangle_alert, scheme.caution, temperature)
        ChargingIssue.NEAR_FULL_LONG ->
            Mark(R.drawable.lucide_triangle_alert, scheme.caution, T(R.string.charge_near_full))
        ChargingIssue.NONE -> if (maxTemperatureC != null && maxTemperatureC >= WARM_C) {
            AppText(text = temperature, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** One charge in a list. [time] says when it was. */
@Composable
fun ChargeRow(
    session: ChargeSessionMetrics,
    time: String,
    chargingState: ChargingState?,
    unit: TemperatureUnit,
    onClick: () -> Unit,
) {
    val maxTemperatureC = session.maxTemperatureC
    // The mark of a running charge has no room for its temperature, so the second line gives it.
    val detail = if (session.isActive && maxTemperatureC != null && maxTemperatureC >= WARM_C) {
        temperatureText(maxTemperatureC, unit)
    } else {
        chargingSourceText(session.chargingSource)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 68.dp)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallBattery(percent = session.currentLevelPercent, color = MaterialTheme.colorScheme.heat(maxTemperatureC))
        Column(Modifier.weight(1f)) {
            AppText(
                text = T(R.string.charge_from_to, session.startLevelPercent, session.currentLevelPercent),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            AppText(
                text = T(R.string.value_pair, time, detail.asString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        ChargeMark(session, chargingState, unit)
        NextIcon()
    }
}

/** Marks a card or a row that opens something. */
@Composable
fun NextIcon() {
    Icon(
        painter = painterResource(R.drawable.lucide_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
    )
}

/** Whether a charge, or a day of charging, was easy on the battery. */
@Composable
fun ChargingSummaryLine(summary: ChargingSummary, unit: TemperatureUnit) {
    StatusLine(
        text = chargingSummaryText(summary, unit).asString(),
        tone = if (summary.issue == ChargingIssue.NONE) StatusTone.GOOD else StatusTone.CAUTION,
    )
}
