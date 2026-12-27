package com.synosoftware.battery.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.EvidenceGrade
import com.synosoftware.battery.domain.Signal
import com.synosoftware.battery.domain.SignalState
import com.synosoftware.battery.domain.stateOf
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.signalLossText
import com.synosoftware.battery.i18n.signalText
import com.synosoftware.battery.i18n.signalValueText
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.EvidenceBadge
import com.synosoftware.battery.ui.components.IconBadge
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.theme.caution

@Composable
fun HowItWorksScreen(
    state: BatteryUiState,
    contentPadding: PaddingValues,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SignalCard(
                snapshot = state.currentSnapshot,
                temperatureUnit = state.preferences.temperatureUnit,
            )
        }

        item {
            InfoCard(iconRes = R.drawable.lucide_info, title = T(R.string.info_grades_title)) {
                GradeRow(EvidenceGrade.MEASURED, R.string.info_grades_measured_body)
                GradeRow(EvidenceGrade.ESTIMATED, R.string.info_grades_estimated_body)
                GradeRow(EvidenceGrade.INFERRED, R.string.info_grades_inferred_body)
                GradeRow(EvidenceGrade.EXPERIMENTAL, R.string.info_grades_experimental_body)
            }
        }

        item {
            InfoCard(iconRes = R.drawable.lucide_history, title = T(R.string.info_models_title)) {
                RuleRow(
                    EvidenceGrade.INFERRED,
                    R.string.info_models_thermal_title,
                    R.string.info_models_thermal_body,
                )
                RuleRow(
                    EvidenceGrade.ESTIMATED,
                    R.string.info_models_charge_title,
                    R.string.info_models_charge_body,
                )
                RuleRow(
                    EvidenceGrade.INFERRED,
                    R.string.info_models_session_title,
                    R.string.info_models_session_body,
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun SignalCard(
    snapshot: BatterySnapshot?,
    temperatureUnit: TemperatureUnit,
) {
    InfoCard(
        iconRes = R.drawable.lucide_battery_full,
        title = T(R.string.info_signals_title),
        subtitle = if (snapshot != null) T(R.string.info_signals_subtitle) else T(R.string.waiting_for_battery_data),
    ) {
        if (snapshot != null) {
            Signal.entries.forEach { signal ->
                SignalRow(
                    name = signalText(signal).asString(),
                    value = signalValueText(snapshot, signal, temperatureUnit).asString(),
                    state = snapshot.stateOf(signal),
                    loss = signalLossText(signal)?.asString(),
                )
            }
        }
    }
}

@Composable
private fun SignalRow(
    name: String,
    value: String,
    state: SignalState,
    loss: String?,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // The value names the state in words, so the icon needs no description.
            Icon(
                painter = painterResource(
                    when (state) {
                        SignalState.REPORTED -> R.drawable.lucide_check
                        SignalState.MISSING -> R.drawable.lucide_minus
                        SignalState.IMPLAUSIBLE -> R.drawable.lucide_triangle_alert
                    },
                ),
                contentDescription = null,
                tint = when (state) {
                    SignalState.REPORTED -> MaterialTheme.colorScheme.primary
                    SignalState.MISSING -> MaterialTheme.colorScheme.onSurfaceVariant
                    SignalState.IMPLAUSIBLE -> MaterialTheme.colorScheme.caution
                },
                modifier = Modifier.size(SignalIconSize),
            )
            AppText(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            AppText(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
        }
        if (state != SignalState.REPORTED && loss != null) {
            AppText(
                text = loss,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = SignalIconSize + 8.dp),
            )
        }
    }
}

@Composable
private fun InfoCard(
    iconRes: Int,
    title: String,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconBadge(resId = iconRes, contentDescription = null)
            Column {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (subtitle != null) {
                    AppText(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        content()
    }
}

@Composable
private fun GradeRow(
    grade: EvidenceGrade,
    @StringRes meaningRes: Int,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // One width for the four badges, so the four texts start at one edge.
        Box(Modifier.width(112.dp)) {
            EvidenceBadge(grade = grade)
        }
        AppText(
            text = T(meaningRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RuleRow(
    grade: EvidenceGrade,
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.width(32.dp)) {
            EvidenceBadge(grade = grade, compact = true)
        }
        Column {
            AppText(
                text = T(titleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            AppText(
                text = T(bodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val SignalIconSize = 20.dp
