package com.synosoftware.battery.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.BuildConfig
import com.synosoftware.battery.R
import com.synosoftware.battery.data.export.ExportFormat
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.gaugelog.GaugeLogMenuItems
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.languageText
import com.synosoftware.battery.i18n.themeText
import com.synosoftware.battery.ui.components.LucideIcon

/** The title of the open page, with the menu of the app. */
@Composable
internal fun AppTopBar(
    @StringRes titleRes: Int,
    /** Null on the tabs, which lead back nowhere. */
    onBack: (() -> Unit)?,
    currentThemeMode: ThemeMode,
    currentLanguage: AppLanguage,
    onSettingsOpen: () -> Unit,
    onSeedDemoData: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onOpenQuickSetting: (QuickSetting) -> Unit,
) {
    var menuExpanded by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = if (onBack == null) 20.dp else 4.dp, top = 8.dp, end = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                LucideIcon(
                    resId = R.drawable.lucide_arrow_left,
                    contentDescription = T(R.string.action_back),
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        AppText(
            text = T(titleRes),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(
                onClick = { menuExpanded = true },
            ) {
                LucideIcon(
                    resId = R.drawable.lucide_more_vertical,
                    contentDescription = T(R.string.menu_more),
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.widthIn(min = 240.dp),
            ) {
                Localized(context) {
                    AppMenuItem(
                        label = T(R.string.settings_title),
                        onClick = {
                            menuExpanded = false
                            onSettingsOpen()
                        },
                    )
                    HorizontalDivider()
                    MenuSectionHeader(text = T(R.string.settings_quick_settings_label))
                    AppMenuValueItem(
                        label = T(R.string.settings_language_title),
                        value = languageText(currentLanguage).asString(),
                        onClick = {
                            menuExpanded = false
                            onOpenQuickSetting(QuickSetting.LANGUAGE)
                        },
                    )
                    AppMenuValueItem(
                        label = T(R.string.settings_theme_title),
                        value = themeText(currentThemeMode).asString(),
                        onClick = {
                            menuExpanded = false
                            onOpenQuickSetting(QuickSetting.THEME)
                        },
                    )
                    HorizontalDivider()
                    AppMenuItem(
                        label = T(R.string.menu_export_csv),
                        onClick = {
                            menuExpanded = false
                            onExport(ExportFormat.CSV)
                        },
                    )
                    AppMenuItem(
                        label = T(R.string.menu_export_json),
                        onClick = {
                            menuExpanded = false
                            onExport(ExportFormat.JSON)
                        },
                    )
                    if (BuildConfig.DEBUG) {
                        HorizontalDivider()
                        AppMenuItem(
                            label = T(R.string.health_debug_seed_action),
                            onClick = {
                                menuExpanded = false
                                onSeedDemoData()
                            },
                        )
                        GaugeLogMenuItems(onDismiss = { menuExpanded = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuSectionHeader(text: String) {
    AppText(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
internal fun AppMenuItem(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    DropdownMenuItem(
        text = { AppText(text = label) },
        onClick = onClick,
        enabled = enabled,
    )
}

@Composable
internal fun AppMenuValueItem(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppText(text = label)
                AppText(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        },
        onClick = onClick,
    )
}
