package com.synosoftware.battery.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.data.battery.BatteryUse
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.domain.PLAUSIBLE_CAPACITY_MAH
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.batteryUseText
import com.synosoftware.battery.i18n.themeText
import com.synosoftware.battery.ui.components.AllowAlarmButton
import com.synosoftware.battery.ui.components.AllowHeatWarningsButton
import com.synosoftware.battery.ui.components.AppButton
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.ChoiceRow
import com.synosoftware.battery.ui.components.FactRow
import com.synosoftware.battery.ui.components.QuietLine
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone
import com.synosoftware.battery.ui.components.WarningScale
import com.synosoftware.battery.ui.components.openAlarmSound
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.SettingsCard

/** [openAt] is the card the list starts at, for a caller that sends the person to one setting. */
@Composable
fun SettingsScreen(
    state: BatteryUiState,
    openAt: SettingsCard,
    onAccessChanged: () -> Unit,
    onWarnsAboutHeatChanged: (Boolean) -> Unit,
    onRecordsInBackgroundChanged: (Boolean) -> Unit,
    onDesignCapacitySelected: (Int?) -> Unit,
    onTemperatureUnitSelected: (TemperatureUnit) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    contentPadding: PaddingValues,
) {
    val preferences = state.preferences
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .consumeWindowInsets(contentPadding)
            .imePadding()
            .padding(horizontal = 16.dp),
        state = rememberLazyListState(initialFirstVisibleItemIndex = openAt.ordinal),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(SettingsCard.entries.size) { index ->
            when (SettingsCard.entries[index]) {
                SettingsCard.ALARM -> CardFrame(T(R.string.settings_alarm_title)) {
                    AlarmSettings(
                        showsAlarm = state.access.showsAlarm,
                        showsHeatWarnings = state.access.showsHeatWarnings,
                        warnsAboutHeat = preferences.warnsAboutHeat,
                        unit = preferences.temperatureUnit,
                        onAccessChanged = onAccessChanged,
                        onWarnsAboutHeatChanged = onWarnsAboutHeatChanged,
                    )
                }

                SettingsCard.BACKGROUND_RECORDING -> CardFrame(T(R.string.settings_recording_title)) {
                    RecordingSettings(
                        records = preferences.recordsInBackground,
                        batteryUse = state.access.batteryUse,
                        missedCharges = state.health.missedChargeCount > 0,
                        onRecordsChanged = onRecordsInBackgroundChanged,
                    )
                }

                SettingsCard.DESIGN_CAPACITY -> CardFrame(T(R.string.settings_design_title)) {
                    CapacityField(preferences.designCapacityMah, onDesignCapacitySelected)
                }

                SettingsCard.TEMPERATURE_UNIT -> CardFrame(T(R.string.settings_temperature_title)) {
                    ChoiceRow(
                        choices = TemperatureUnit.entries,
                        selected = preferences.temperatureUnit,
                        labelForChoice = { unit ->
                            when (unit) {
                                TemperatureUnit.CELSIUS -> T(R.string.settings_temperature_celsius)
                                TemperatureUnit.FAHRENHEIT -> T(R.string.settings_temperature_fahrenheit)
                            }
                        },
                        onSelected = onTemperatureUnitSelected,
                    )
                }

                SettingsCard.THEME -> CardFrame(T(R.string.settings_theme_title)) {
                    ChoiceRow(
                        choices = ThemeMode.entries,
                        selected = preferences.themeMode,
                        labelForChoice = { mode -> themeText(mode).asString() },
                        onSelected = onThemeModeSelected,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun AlarmSettings(
    showsAlarm: Boolean,
    showsHeatWarnings: Boolean,
    warnsAboutHeat: Boolean,
    unit: TemperatureUnit,
    onAccessChanged: () -> Unit,
    onWarnsAboutHeatChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    if (!showsAlarm) {
        StatusLine(T(R.string.alarm_notifications_off), StatusTone.CAUTION) {
            AllowAlarmButton(onAnswered = onAccessChanged)
        }
    }
    FactRow(label = T(R.string.settings_alarm_sound), value = "") {
        AppButton(
            label = T(R.string.action_open),
            iconRes = R.drawable.lucide_external_link,
            description = T(R.string.action_open_alarm_sound),
            onClick = { context.openAlarmSound() },
        )
    }
    SwitchRow(
        label = T(R.string.settings_heat_switch),
        checked = warnsAboutHeat,
        onCheckedChange = onWarnsAboutHeatChanged,
        // Without notifications no warning can come.
        enabled = showsHeatWarnings,
    )
    // With the alarm blocked too, the line at the top already asks for the notifications.
    if (showsAlarm && !showsHeatWarnings) {
        StatusLine(T(R.string.heat_warnings_blocked), StatusTone.CAUTION) {
            AllowHeatWarningsButton(onAnswered = onAccessChanged)
        }
    }
    WarningScale(unit, isOn = warnsAboutHeat && showsHeatWarnings, Modifier.padding(horizontal = 16.dp))
    QuietLine(T(R.string.settings_heat_near_full))
}

/** The whole row takes the touch, so the switch is not a second target. */
@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .alpha(if (enabled) 1f else 0.45f),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Keeps what is typed until it is a possible capacity, and saves only that or an empty field. */
@Composable
private fun CapacityField(savedMah: Int?, onChanged: (Int?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(savedMah?.toString().orEmpty()) }
    var isFocused by remember { mutableStateOf(false) }
    LaunchedEffect(savedMah) {
        // A saved value comes back late, and must not replace what the person types meanwhile.
        if (!isFocused) text = savedMah?.toString().orEmpty()
    }
    fun isPossible(capacityMah: Int?) = capacityMah != null && capacityMah.toDouble() in PLAUSIBLE_CAPACITY_MAH
    val isWrong = text.isNotEmpty() && !isPossible(text.toIntOrNull())

    OutlinedTextField(
        value = text,
        onValueChange = { input ->
            text = input.filter(Char::isDigit)
            val capacityMah = text.toIntOrNull()
            if (text.isEmpty() || isPossible(capacityMah)) onChanged(capacityMah)
        },
        modifier = Modifier.fillMaxWidth().onFocusChanged { isFocused = it.isFocused },
        singleLine = true,
        isError = isWrong,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        label = { AppText(T(R.string.settings_design_label)) },
    )
    if (isWrong) {
        val limits = PLAUSIBLE_CAPACITY_MAH
        StatusLine(
            text = T(R.string.settings_design_error, limits.start.toInt(), limits.endInclusive.toInt()),
            tone = StatusTone.CAUTION,
        )
    } else {
        QuietLine(T(R.string.settings_design_hint))
    }
}

@Composable
private fun RecordingSettings(
    records: Boolean,
    batteryUse: BatteryUse,
    missedCharges: Boolean,
    onRecordsChanged: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    SwitchRow(T(R.string.settings_recording_switch), checked = records, onCheckedChange = onRecordsChanged)
    FactRow(label = T(R.string.battery_use_label), value = batteryUseText(batteryUse).asString()) {
        AppButton(
            label = T(R.string.action_open),
            iconRes = R.drawable.lucide_external_link,
            description = T(R.string.action_open_battery_use),
            onClick = { context.openAppInfo() },
        )
    }
    when {
        !records -> StatusLine(T(R.string.settings_recording_off), StatusTone.CAUTION)
        batteryUse == BatteryUse.UNRESTRICTED -> StatusLine(T(R.string.settings_recording_safe), StatusTone.GOOD)
        batteryUse == BatteryUse.RESTRICTED -> StatusLine(T(R.string.settings_recording_blocked), StatusTone.CAUTION)
        missedCharges -> StatusLine(T(R.string.settings_recording_missed), StatusTone.CAUTION)
        else -> StatusLine(T(R.string.settings_recording_may_stop), StatusTone.NEUTRAL)
    }
}

/** Android's page of this app, which holds its battery setting. No public page opens the setting itself. */
private fun Context.openAppInfo() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            // The localized context is not an activity, and Android then asks for a new task.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

@Composable
private fun CardFrame(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard {
        CardTitle(title)
        content()
    }
}
