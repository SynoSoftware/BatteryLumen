package com.synosoftware.battery.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.synosoftware.battery.R
import com.synosoftware.battery.data.export.ExportFormat
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.domain.plausibleTemperatureC
import com.synosoftware.battery.ui.components.LucideIcon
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
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.languageText
import com.synosoftware.battery.i18n.themeText
import com.synosoftware.battery.i18n.withLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BatteryAppRoot(
    viewModel: BatteryViewModel,
    state: BatteryUiState,
) {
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
        // The events are collected once, and each message takes the language set at that moment.
        val context by rememberUpdatedState(LocalContext.current)
        val openSettings = { card: SettingsCard ->
            navController.navigate("settings/${card.name}") {
                launchSingleTop = true
            }
        }
        val openCharge = { sessionId: Long -> navController.navigate("charge/$sessionId") { launchSingleTop = true } }
        val showTab = { tab: BatteryTab ->
            scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
            Unit
        }
        val tabs = OpenPage.Tabs(BatteryTab.entries[pagerState.currentPage])
        val page = navController.currentBackStackEntryAsState().value?.openPage(tabs) ?: tabs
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

                    BatteryEvent.RecordingFailed -> snackbarHostState.showSnackbar(
                        message = context.T(R.string.recording_failed),
                        duration = SnackbarDuration.Long,
                    )

                    is BatteryEvent.Exported -> snackbarHostState.showSnackbar(
                        context.T(if (event.saved) R.string.export_saved else R.string.export_failed),
                    )
                }
            }
        }

        Box(
            Modifier.heatBackdrop(
                // The charge a page shows gives the page its colour, and elsewhere the battery now does.
                temperatureC = when {
                    page is OpenPage.Charge -> state.charge(page.sessionId)?.session?.maxTemperatureC
                    page is OpenPage.Tabs && page.tab == BatteryTab.HEALTH -> NORMAL_C
                    else -> state.currentSnapshot?.plausibleTemperatureC
                },
                glows = page is OpenPage.Tabs && (page.tab == BatteryTab.NOW || page.tab == BatteryTab.HEALTH),
            ),
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    AppTopBar(
                        titleRes = when (page) {
                            is OpenPage.Tabs -> page.tab.titleRes
                            is OpenPage.Charge -> R.string.charge_title
                            OpenPage.Settings -> R.string.settings_title
                        },
                        onBack = { navController.popBackStack(); Unit }.takeIf { page !is OpenPage.Tabs },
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
                    if (page is OpenPage.Tabs) {
                        AppBottomBar(currentTab = page.tab, onNavigate = showTab)
                    }
                },
            ) { padding ->
                NavHost(
                    navController = navController,
                    startDestination = TABS_ROUTE,
                ) {
                    composable(TABS_ROUTE) {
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
                    composable(CHARGE_ROUTE) { entry ->
                        val sessionId = entry.sessionId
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
                    composable(SETTINGS_ROUTE) { entry ->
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
                optionLabel = { languageText(it).asString() },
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
                optionLabel = { themeText(it).asString() },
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
private const val TABS_ROUTE = "main"
private const val SETTINGS_ROUTE = "settings/{$SETTINGS_CARD}"
private const val CHARGE_ROUTE = "charge/{$CHARGE_ID}"

/** The page on the screen, which decides the title, the bars and the backdrop around it. */
private sealed interface OpenPage {
    data class Tabs(val tab: BatteryTab) : OpenPage

    data class Charge(val sessionId: Long) : OpenPage

    data object Settings : OpenPage
}

/** The page of this entry. The pager and not the entry knows the open tab, so [tabs] brings it. */
private fun NavBackStackEntry.openPage(tabs: OpenPage.Tabs): OpenPage = when (destination.route) {
    CHARGE_ROUTE -> OpenPage.Charge(sessionId)
    SETTINGS_ROUTE -> OpenPage.Settings
    else -> tabs
}

/** The charge that an entry of [CHARGE_ROUTE] shows. */
private val NavBackStackEntry.sessionId: Long
    get() = checkNotNull(arguments?.getString(CHARGE_ID)).toLong()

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
