package com.synosoftware.battery.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.synosoftware.battery.BuildConfig
import com.synosoftware.battery.R
import com.synosoftware.battery.data.export.ExportFormat
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.gaugelog.GaugeLogMenuItems
import com.synosoftware.battery.ui.components.AppButton
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.LucideIcon
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone
import com.synosoftware.battery.ui.model.BatteryEvent
import com.synosoftware.battery.ui.model.BatteryTab
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.SettingsCard
import com.synosoftware.battery.ui.screens.ChargeScreen
import com.synosoftware.battery.ui.screens.ChargesScreen
import com.synosoftware.battery.ui.screens.HealthScreen
import com.synosoftware.battery.ui.screens.HowItWorksScreen
import com.synosoftware.battery.ui.screens.NowScreen
import com.synosoftware.battery.ui.screens.SettingsScreen
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heatBackdrop
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.withLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatteryAppRoot(
    viewModel: BatteryViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val preferences = state.preferences
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, preferences.language) { baseContext.withLanguage(preferences.language) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshAccess()
        onPauseOrDispose { }
    }

    Localized(localizedContext) {
        val navController = rememberNavController()
        val pagerState = rememberPagerState(pageCount = { BatteryTab.entries.size })
        val scope = rememberCoroutineScope()
        val snackbarHostState = remember { SnackbarHostState() }
        val context = LocalContext.current
        val mainRoute = "main"
        val settingsRoute = "settings/{$SETTINGS_CARD}"
        val openSettings = { card: SettingsCard ->
            navController.navigate("settings/${card.name}") {
                launchSingleTop = true
            }
        }
        val chargeRoute = "charge/{$CHARGE_ID}"
        val openCharge = { sessionId: Long -> navController.navigate("charge/$sessionId") { launchSingleTop = true } }
        val entry = navController.currentBackStackEntryAsState().value
        val currentRoute = entry?.destination?.route ?: mainRoute
        val currentTab = BatteryTab.entries[pagerState.currentPage]
        val showTab = { tab: BatteryTab ->
            scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            Unit
        }
        // The charge a page shows gives the page its colour, and elsewhere the battery now does.
        val shownCharge = entry?.takeIf { currentRoute == chargeRoute }?.arguments?.getString(CHARGE_ID)
            ?.let { state.charge(it.toLong()) }
        var activeQuickSetting by rememberSaveable { mutableStateOf<QuickSetting?>(null) }
        // The number of charges the demo year would delete, while the app asks about it.
        var chargesAtRisk by rememberSaveable { mutableStateOf<Int?>(null) }
        // One save dialog per format: the system dialog takes the file type when it is made.
        val exportDialogs = ExportFormat.entries.associateWith { format ->
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mimeType)) { destination ->
                if (destination != null) viewModel.export(format, destination)
            }
        }

        LaunchedEffect(Unit) {
            viewModel.events.collect { event ->
                when (event) {
                    is BatteryEvent.TargetReached -> snackbarHostState.showSnackbar(
                        context.T(R.string.target_reached_snackbar, event.targetPercent),
                    )

                    is BatteryEvent.Exported -> snackbarHostState.showSnackbar(
                        context.T(if (event.saved) R.string.export_saved else R.string.export_failed),
                    )
                }
            }
        }

        Box(
            Modifier.heatBackdrop(
                temperatureC = when {
                    currentRoute == chargeRoute -> shownCharge?.session?.maxTemperatureC
                    currentRoute == mainRoute && currentTab == BatteryTab.HEALTH -> NORMAL_C
                    else -> state.currentSnapshot?.temperatureC
                },
                glows = currentRoute == mainRoute && (currentTab == BatteryTab.NOW || currentTab == BatteryTab.HEALTH),
            ),
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    AppTopBar(
                        titleRes = when (currentRoute) {
                            settingsRoute -> R.string.settings_title
                            chargeRoute -> R.string.charge_title
                            else -> currentTab.titleRes
                        },
                        onBack = { navController.popBackStack(); Unit }.takeIf { currentRoute != mainRoute },
                        currentThemeMode = preferences.themeMode,
                        currentLanguage = preferences.language,
                        onSettingsOpen = { openSettings(SettingsCard.entries.first()) },
                        onSeedDemoData = {
                            scope.launch {
                                val count = viewModel.countCharges()
                                if (count == 0) {
                                    viewModel.seedDebugSessions()
                                } else {
                                    chargesAtRisk = count
                                }
                            }
                        },
                        onExport = { format -> exportDialogs.getValue(format).launch(format.fileName) },
                        onOpenQuickSetting = { setting -> activeQuickSetting = setting },
                    )
                },
                bottomBar = {
                    if (currentRoute == mainRoute) {
                        AppBottomBar(currentTab = currentTab, onNavigate = showTab)
                    }
                },
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = mainRoute,
                ) {
                    composable(mainRoute) {
                        MainTabsPager(
                            state = state,
                            pagerState = pagerState,
                            contentPadding = padding,
                            onAlarmMoved = viewModel::moveTarget,
                            onAccessChanged = viewModel::refreshAccess,
                            onRecordingNoteClosed = viewModel::closeRecordingNote,
                            onOpenCharge = openCharge,
                            onOpenHealth = { showTab(BatteryTab.HEALTH) },
                            onOpenSettings = openSettings,
                        )
                    }
                    composable(chargeRoute) { entry ->
                        val sessionId = checkNotNull(entry.arguments?.getString(CHARGE_ID)).toLong()
                        val readings by remember(sessionId) { viewModel.readings(sessionId) }
                            .collectAsStateWithLifecycle(initialValue = null)
                        // After Android restored the page, the charges take a moment to load.
                        state.charge(sessionId)?.let { charge ->
                            ChargeScreen(
                                charge = charge,
                                readings = readings,
                                today = state.today,
                                unit = preferences.temperatureUnit,
                                contentPadding = padding,
                            )
                        }
                    }
                    composable(settingsRoute) { entry ->
                        SettingsScreen(
                            state = state,
                            openAt = SettingsCard.valueOf(checkNotNull(entry.arguments?.getString(SETTINGS_CARD))),
                            onAccessChanged = viewModel::refreshAccess,
                            onWarnsAboutHeatChanged = viewModel::setWarnsAboutHeat,
                            onRecordsInBackgroundChanged = viewModel::setRecordsInBackground,
                            onDesignCapacitySelected = viewModel::setDesignCapacityMah,
                            onTemperatureUnitSelected = viewModel::setTemperatureUnit,
                            onThemeModeSelected = viewModel::setThemeMode,
                            contentPadding = padding,
                        )
                    }
                }
            }
        }

        when (activeQuickSetting) {
            QuickSetting.LANGUAGE -> QuickSettingSheet(
                title = T(R.string.settings_language_title),
                options = AppLanguage.entries,
                optionLabel = { T(languageNameRes(it)) },
                isSelected = { it == preferences.language },
                onSelect = { language ->
                    viewModel.setLanguage(language)
                    activeQuickSetting = null
                },
                onDismiss = { activeQuickSetting = null },
            )

            QuickSetting.THEME -> QuickSettingSheet(
                title = T(R.string.settings_theme_title),
                options = ThemeMode.entries,
                optionLabel = { T(themeLabel(it)) },
                isSelected = { it == preferences.themeMode },
                onSelect = { mode ->
                    viewModel.setThemeMode(mode)
                    activeQuickSetting = null
                },
                onDismiss = { activeQuickSetting = null },
            )

            null -> Unit
        }

        chargesAtRisk?.let { count ->
            DemoYearSheet(
                chargeCount = count,
                onDelete = {
                    chargesAtRisk = null
                    viewModel.seedDebugSessions()
                },
                onDismiss = { chargesAtRisk = null },
            )
        }
    }
}

private const val SETTINGS_CARD = "card"
private const val CHARGE_ID = "id"

private enum class QuickSetting {
    LANGUAGE,
    THEME,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainTabsPager(
    state: BatteryUiState,
    pagerState: PagerState,
    contentPadding: PaddingValues,
    onAlarmMoved: (byPercent: Int) -> Unit,
    onAccessChanged: () -> Unit,
    onRecordingNoteClosed: () -> Unit,
    onOpenCharge: (sessionId: Long) -> Unit,
    onOpenHealth: () -> Unit,
    onOpenSettings: (SettingsCard) -> Unit,
) {
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
    ) { page ->
        when (BatteryTab.entries[page]) {
            BatteryTab.NOW -> NowScreen(
                state = state,
                onAlarmMoved = onAlarmMoved,
                onAccessChanged = onAccessChanged,
                onRecordingNoteClosed = onRecordingNoteClosed,
                onOpenCharge = onOpenCharge,
                onOpenHealth = onOpenHealth,
                onOpenSettings = onOpenSettings,
                contentPadding = contentPadding,
            )

            BatteryTab.HEALTH -> HealthScreen(
                state = state,
                onOpenSettings = onOpenSettings,
                contentPadding = contentPadding,
            )

            BatteryTab.CHARGES -> ChargesScreen(
                state = state,
                onOpenCharge = onOpenCharge,
                onOpenRecordingSettings = { onOpenSettings(SettingsCard.BACKGROUND_RECORDING) },
                contentPadding = contentPadding,
            )

            BatteryTab.HOW_IT_WORKS -> HowItWorksScreen(
                state = state,
                contentPadding = contentPadding,
            )
        }
    }
}

@Composable
private fun AppTopBar(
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
                        value = T(languageNameRes(currentLanguage)),
                        onClick = {
                            menuExpanded = false
                            onOpenQuickSetting(QuickSetting.LANGUAGE)
                        },
                    )
                    AppMenuValueItem(
                        label = T(R.string.settings_theme_title),
                        value = T(themeLabel(currentThemeMode)),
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
private fun AppBottomBar(
    currentTab: BatteryTab,
    onNavigate: (BatteryTab) -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
    ) {
        BatteryTab.entries.forEach { tab ->
            val selected = currentTab == tab
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(tab) },
                alwaysShowLabel = true,
                icon = {
                    LucideIcon(
                        resId = tab.iconRes,
                        contentDescription = null,
                    )
                },
                label = {
                    AppText(
                        text = T(tab.navLabelRes),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                ),
            )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> QuickSettingSheet(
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

/** Asks before the demo year takes the place of the recorded charges. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DemoYearSheet(chargeCount: Int, onDelete: () -> Unit, onDismiss: () -> Unit) {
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

private fun languageNameRes(language: AppLanguage): Int {
    return when (language) {
        AppLanguage.ENGLISH -> R.string.language_name_en
        AppLanguage.PORTUGUESE -> R.string.language_name_pt
        AppLanguage.GERMAN -> R.string.language_name_de
        AppLanguage.FRENCH -> R.string.language_name_fr
    }
}

@StringRes
internal fun themeLabel(mode: ThemeMode): Int {
    return when (mode) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }
}
