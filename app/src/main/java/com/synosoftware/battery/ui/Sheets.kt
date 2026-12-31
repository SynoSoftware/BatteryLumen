package com.synosoftware.battery.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.ui.components.AppButton
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.LucideIcon
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone

/** A setting that the menu changes in a sheet, on whatever page is open. */
internal enum class QuickSetting {
    LANGUAGE,
    THEME,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> QuickSettingSheet(
    title: String,
    options: List<T>,
    optionLabel: @Composable (T) -> String,
    isSelected: (T) -> Boolean,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Localized(context) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
            ) {
                AppText(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
                AppText(
                    text = T(R.string.settings_quick_picker_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                options.forEach { option ->
                    QuickSettingOptionRow(
                        label = optionLabel(option),
                        selected = isSelected(option),
                        onClick = { onSelect(option) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSettingOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = label,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (selected) {
            LucideIcon(
                resId = R.drawable.lucide_check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/** Asks before the demo year takes the place of the recorded charges. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DemoYearSheet(chargeCount: Int, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Localized(context) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
                CardTitle(T(R.string.demo_year_question))
                StatusLine(
                    text = pluralStringResource(R.plurals.demo_year_deletes, chargeCount, chargeCount),
                    tone = StatusTone.CAUTION,
                    modifier = Modifier.padding(top = 12.dp, bottom = 24.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton(
                        label = T(R.string.action_cancel),
                        iconRes = R.drawable.lucide_x,
                        description = T(R.string.action_keep_charges),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    )
                    AppButton(
                        label = T(R.string.action_delete),
                        iconRes = R.drawable.lucide_trash_2,
                        description = T(R.string.action_delete_charges),
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        destroys = true,
                    )
                }
            }
        }
    }
}
