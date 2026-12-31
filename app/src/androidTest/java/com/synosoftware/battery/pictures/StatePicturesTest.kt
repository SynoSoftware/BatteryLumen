package com.synosoftware.battery.pictures

import com.synosoftware.battery.ui.theme.heatGlow
import com.synosoftware.battery.ui.components.LightBattery
import androidx.compose.material3.MaterialTheme
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.platform.app.InstrumentationRegistry
import com.synosoftware.battery.data.battery.AppAccess
import com.synosoftware.battery.data.battery.BatteryUse
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.domain.AlarmResult
import com.synosoftware.battery.domain.BatteryCondition
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.assess
import com.synosoftware.battery.domain.batteryDecision
import com.synosoftware.battery.domain.batteryHealth
import com.synosoftware.battery.domain.capacityTrend
import com.synosoftware.battery.domain.estimateCapacity
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.withLanguage
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.ChargeDay
import com.synosoftware.battery.ui.model.SessionRow
import com.synosoftware.battery.ui.model.SettingsCard
import com.synosoftware.battery.ui.screens.ChargeScreen
import com.synosoftware.battery.ui.screens.ChargesScreen
import com.synosoftware.battery.ui.screens.HealthScreen
import com.synosoftware.battery.ui.screens.HowItWorksScreen
import com.synosoftware.battery.ui.screens.NowScreen
import com.synosoftware.battery.ui.screens.SettingsScreen
import com.synosoftware.battery.ui.theme.BatteryTheme
import com.synosoftware.battery.ui.theme.NORMAL_C
import com.synosoftware.battery.ui.theme.heatBackdrop
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Rule
import org.junit.Test

/** Draws each state of the screens with made-up readings, for a person to look at. */
class StatePicturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private class Scene(
        val name: String,
        val language: AppLanguage = AppLanguage.ENGLISH,
        val dark: Boolean = false,
        val screen: @Composable () -> Unit,
    )

    @Test
    fun drawEveryState() {
        // `pictures.sh` names the languages, and `dark`, that this run draws, as "de-fr-dark".
        val groups = InstrumentationRegistry.getArguments().getString("scenes")?.split("-")
        val scenes = (
            AppLanguage.entries.flatMap { language ->
                screens().map { (name, screen) -> Scene("${language.tag}-$name", language, screen = screen) }
            } + screens().map { (name, screen) -> Scene("dark-$name", dark = true, screen = screen) }
            ).filter { groups == null || it.name.substringBefore("-") in groups }

        var scene by mutableStateOf(scenes.first())
        composeRule.setContent { key(scene) { Frame(scene) } }
        scenes.forEach { next ->
            composeRule.runOnIdle { scene = next }
            composeRule.waitForIdle()
            // The chart works out its lines on a thread the test does not wait for.
            Thread.sleep(400)
            composeRule.waitForIdle()
            takePicture(next.name)
            if (scrollToEnd()) takePicture("${next.name}-end")
        }
    }

    /** False when the whole screen is in view already. */
    private fun scrollToEnd(): Boolean {
        val scrolling = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
        val screens = composeRule.onAllNodes(scrolling)
        val scroll = screens.fetchSemanticsNodes().firstOrNull()?.config?.get(SemanticsProperties.VerticalScrollAxisRange)
        if (scroll == null || scroll.maxValue() - scroll.value() < WORTH_A_PICTURE_PX) return false
        repeat(3) { screens.onFirst().performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
        return true
    }

    @Composable
    private fun Frame(scene: Scene) {
        Localized(LocalContext.current.withLanguage(scene.language)) {
            BatteryTheme(darkTheme = scene.dark, content = scene.screen)
        }
    }

    @Composable
    private fun Page(temperatureC: Float?, glows: Boolean = false, content: @Composable () -> Unit) {
        Box(Modifier.heatBackdrop(temperatureC, glows).systemBarsPadding()) { content() }
    }

    private fun screens(): List<Pair<String, @Composable () -> Unit>> {
        return healthStates().map { (name, state) -> "health-$name" to screen { Health(state) } } +
            listOf("info-mixed" to screen { Info(mixedSignals()) }, "info-all" to screen { Info(allSignals()) }) +
            settingsStates().map { (name, state) -> "settings-$name" to screen { Settings(state) } } +
            nowStates().map { (name, state) -> "now-$name" to screen { Now(state) } } +
            listOf(
                "charges-1-list" to screen { Charges(chargesState()) },
                "charges-2-empty" to screen { Charges(BatteryUiState(today = TODAY)) },
            ) +
            chargeStates().map { (name, charge) -> "charge-$name" to screen { Charge(charge) } } +
            // The emulator has animations off, so the moving light is drawn here by itself, at its first moment.
            ("now-d-moving" to screen { Page(NORMAL_C, glows = true) { MovingBattery() } })
    }

    private fun screen(content: @Composable () -> Unit): @Composable () -> Unit = content

    @Composable
    private fun Health(state: BatteryUiState) = Page(NORMAL_C, glows = true) {
        HealthScreen(state, onOpenSettings = {}, PaddingValues())
    }

    @Composable
    private fun Info(snapshot: BatterySnapshot) = Page(snapshot.temperatureC) {
        HowItWorksScreen(BatteryUiState(currentSnapshot = snapshot), PaddingValues())
    }

    @Composable
    private fun Settings(state: BatteryUiState) = Page(state.currentSnapshot?.temperatureC) {
        SettingsScreen(
            state = state,
            openAt = SettingsCard.ALARM,
            onAccessChanged = {},
            onWarnsAboutHeatChanged = {},
            onRecordsInBackgroundChanged = {},
            onDesignCapacitySelected = {},
            onTemperatureUnitSelected = {},
            onThemeModeSelected = {},
            contentPadding = PaddingValues(),
        )
    }

    @Composable
    private fun Now(state: BatteryUiState) = Page(state.currentSnapshot?.temperatureC, glows = true) {
        NowScreen(
            state = state,
            onAlarmMoved = {},
            onAccessChanged = {},
            onRecordingNoteClosed = {},
            onOpenCharge = {},
            onOpenHealth = {},
            onOpenSettings = {},
            contentPadding = PaddingValues(),
        )
    }

    @Composable
    private fun MovingBattery() = LightBattery(
        percent = 62,
        color = MaterialTheme.colorScheme.heatGlow(NORMAL_C),
        figure = "62%",
        description = "62%",
        moves = true,
    )

    @Composable
    private fun Charges(state: BatteryUiState) = Page(state.currentSnapshot?.temperatureC) {
        ChargesScreen(state, onOpenCharge = {}, onOpenRecordingSettings = {}, PaddingValues())
    }

    @Composable
    private fun Charge(charge: MadeCharge) = Page(charge.session.maxTemperatureC) {
        ChargeScreen(charge.row, charge.readings, TODAY, TemperatureUnit.CELSIUS, PaddingValues())
    }

    private fun healthStates(): List<Pair<String, BatteryUiState>> {
        val five = listOf(3_390, 3_370, 3_350, 3_360, 3_340)
        return listOf(
            "1-waiting" to BatteryUiState(),
            "2-no-figure" to healthState(allSignals().copy(chargeCounterUah = null), emptyList(), null),
            "3-implausible" to healthState(allSignals().copy(chargeCounterUah = 2_672), emptyList(), null),
            "4-low-level" to healthState(allSignals().copy(levelPercent = 30, chargeCounterUah = 1_002_000), emptyList(), null),
            "5-first-day" to healthState(allSignals(), emptyList(), null),
            "6-capacity" to healthState(allSignals(), five, null),
            "7-health" to healthState(allSignals(), listOf(3_000, 2_980, 2_960, 2_970, 2_900), 3_700),
            "8-missed" to healthState(allSignals(), five, 3_700, missed = 2),
            "9-worn" to healthState(allSignals(), listOf(2_790, 2_780, 2_770, 2_760, 2_750), 3_700),
            "a-no-wear" to healthState(allSignals(), listOf(3_700, 3_700, 3_700, 3_700, 3_700), 3_700),
            "b-too-low" to healthState(allSignals().copy(cycleCount = 40), listOf(2_350, 2_330, 2_340), 4_500),
            "c-android-says" to healthState(
                allSignals().copy(condition = BatteryCondition.OVERHEATED, androidHealthPercent = 91),
                five,
                3_700,
            ),
            "d-lower" to healthState(
                allSignals(),
                listOf(3_400, 3_410, 3_390, 3_400, 3_230, 3_220, 3_230, 3_240),
                3_700,
                daysApart = 15,
            ),
            "e-two-charges" to healthState(
                allSignals().copy(levelPercent = 30, chargeCounterUah = 1_002_000),
                listOf(3_390, 3_370),
                3_700,
            ),
        )
    }

    private fun healthState(
        snapshot: BatterySnapshot,
        capacitiesMah: List<Int>,
        designCapacityMah: Int?,
        missed: Int = 0,
        daysApart: Int = 4,
    ): BatteryUiState {
        val firstDayMs = 1_764_600_000_000L
        val points = capacitiesMah.mapIndexed { index, capacityMah ->
            CapacityPoint(
                timestampMs = firstDayMs + index * daysApart * 86_400_000L,
                estimatedFullCapacityMah = capacityMah.toDouble(),
                averageTemperatureC = 30f,
                middleLevelPercent = 55,
            )
        }
        return BatteryUiState(
            preferences = UserPreferences(designCapacityMah = designCapacityMah, recordingNoteRead = true),
            currentSnapshot = snapshot,
            health = batteryHealth(
                snapshot = snapshot,
                estimate = estimateCapacity(points),
                trend = capacityTrend(points),
                designCapacityMah = designCapacityMah,
                missedChargeCount = missed,
            ),
            healthTrend = points,
        )
    }

    private fun settingsStates(): List<Pair<String, BatteryUiState>> {
        val state = BatteryUiState(
            preferences = UserPreferences(designCapacityMah = 3_700),
            currentSnapshot = allSignals(),
        )
        return listOf(
            "1-optimized" to state,
            "2-missed" to state.copy(health = BatteryHealth(missedChargeCount = 2)),
            "3-restricted" to state.copy(access = AppAccess(batteryUse = BatteryUse.RESTRICTED)),
            "4-unrestricted" to state.copy(access = AppAccess(batteryUse = BatteryUse.UNRESTRICTED)),
            "5-off" to state.copy(preferences = UserPreferences(recordsInBackground = false)),
            "6-heat-warnings" to state.copy(preferences = state.preferences.copy(warnsAboutHeat = true)),
            "7-notifications-off" to state.copy(access = AppAccess(showsAlarm = false, showsHeatWarnings = false)),
            "8-heat-warnings-off" to state.copy(access = AppAccess(showsHeatWarnings = false)),
        )
    }

    private fun nowStates(): List<Pair<String, BatteryUiState>> {
        val health = healthState(allSignals(), listOf(3_390, 3_370, 3_350, 3_360, 3_340), 3_700)
        val morning = charge(34, 85, "07:10", minutes = 75, peakC = 36.4f)
        val rang = AlarmResult(targetPercent = 85, timeMs = at("08:23"), rang = true)
        val running = charge(34, 62, "07:10", minutes = 42, peakC = 31.2f, isRunning = true)
        val hot = charge(34, 88, "07:10", minutes = 100, peakC = 42.4f, source = ChargingSource.WIRELESS, isRunning = true)
        val past = charge(34, 88, "07:10", minutes = 80, peakC = 33.4f, isRunning = true)
        val early = charge(30, 62, "01:10", minutes = 80, peakC = 33f)

        fun state(charge: MadeCharge, chargingState: ChargingState, temperatureC: Float, levelPercent: Int = charge.session.currentLevelPercent, alarmPercent: Int = 85, vararg earlier: MadeCharge) =
            health.withCharge(charge, chargingState, temperatureC, levelPercent, alarmPercent, earlier.toList())

        val charging = state(running, ChargingState.CHARGING, 31.2f)
        return listOf(
            "1-first-start" to BatteryUiState(
                preferences = UserPreferences(recordingNoteRead = false),
                access = AppAccess(showsAlarm = false),
            ),
            "2-charging" to charging,
            "3-hot-two-charges" to state(hot, ChargingState.CHARGING, 42f, alarmPercent = 100, earlier = arrayOf(early)),
            "4-past-alarm" to state(past.with(rang), ChargingState.CHARGING, 33f),
            "5-did-not-ring" to state(past.with(rang.copy(rang = false)), ChargingState.CHARGING, 33f)
                .copy(access = AppAccess(batteryUse = BatteryUse.RESTRICTED)),
            "6-full-for-hours" to state(
                charge(34, 100, "00:10", minutes = 425, peakC = 33f, isRunning = true, nearFullMinutes = 325).with(rang),
                ChargingState.FULL,
                30f,
            ),
            "7-paused" to state(charge(34, 85, "07:10", 75, 36.4f, isRunning = true).with(rang), ChargingState.PAUSED, 29.4f),
            "8-alarm-off" to charging.copy(access = AppAccess(showsAlarm = false)),
            "9-low-alarm-off" to state(running, ChargingState.CHARGING, 31.2f, alarmPercent = 50).let {
                it.copy(preferences = it.preferences.copy(recordsInBackground = false))
            },
            "a-severe" to state(charge(34, 78, "07:10", 62, 46f, isRunning = true), ChargingState.CHARGING, 46f),
            "b-hot-unplugged" to state(morning.with(rang), ChargingState.DISCHARGING, 42f, levelPercent = 71),
            "c-on-battery" to state(morning.with(rang), ChargingState.DISCHARGING, 28.4f, levelPercent = 71),
        )
    }

    /** The state the app is in while, or after, [charge] ran. */
    private fun BatteryUiState.withCharge(
        charge: MadeCharge,
        chargingState: ChargingState,
        temperatureC: Float,
        levelPercent: Int,
        alarmPercent: Int,
        earlier: List<MadeCharge>,
    ): BatteryUiState {
        val isRunning = charge.session.status == SessionStatus.ACTIVE
        val snapshot = allSignals().copy(
            timestampMs = charge.session.lastSeenAtMs,
            levelPercent = levelPercent,
            temperatureC = temperatureC,
            chargingState = chargingState,
            chargingSource = if (isRunning) charge.session.chargingSource else ChargingSource.NONE,
        )
        val finished = (if (isRunning) earlier else listOf(charge) + earlier).map { it.row }
        return copy(
            currentSnapshot = snapshot,
            decision = batteryDecision(snapshot, charge.session.takeIf { isRunning }, targetPercent = alarmPercent),
            preferences = preferences.copy(targetChargePercent = alarmPercent),
            activeSession = charge.row.takeIf { isRunning },
            finishedDays = if (finished.isEmpty()) emptyList() else listOf(ChargeDay(TODAY, finished)),
            latestReadings = charge.readings,
            today = TODAY,
        )
    }

    private fun chargesState(): BatteryUiState {
        fun day(ago: Long, vararg charges: MadeCharge) = ChargeDay(TODAY.minusDays(ago), charges.map { it.row })
        val days = listOf(
            day(0, charge(34, 85, "07:10", 75, 36.4f)),
            day(
                1,
                charge(41, 63, "18:30", 35, 34f, ago = 1),
                charge(22, 100, "01:15", 145, 42.6f, ago = 1, source = ChargingSource.WIRELESS),
            ),
            day(2, charge(55, 90, "08:00", 50, 46f, ago = 2), charge(18, 100, "00:10", 400, 34.4f, ago = 2, nearFullMinutes = 200)),
            day(3, charge(35, 86, "07:10", 75, 32f, ago = 3, isAfterMissed = true)),
            day(5, charge(30, 84, "08:40", 80, 33f, ago = 5)),
            day(6, charge(20, 100, "20:15", 130, 37f, ago = 6)),
            day(9, charge(25, 90, "07:00", 95, 34.6f, ago = 9)),
            day(12, charge(45, 70, "18:10", 40, 31f, ago = 12)),
            day(480, charge(28, 88, "21:10", 95, 35.5f, ago = 480)),
        )
        val running = charge(71, 78, "13:05", 18, 31f, source = ChargingSource.USB, isRunning = true)
        return BatteryUiState(
            currentSnapshot = allSignals(),
            activeSession = running.row,
            finishedDays = days,
            today = TODAY,
        )
    }

    private fun chargeStates(): List<Pair<String, MadeCharge>> = listOf(
        "1-good" to charge(34, 85, "07:10", 75, 36.4f),
        "2-too-hot" to charge(55, 90, "08:00", 50, 45.8f, ago = 2),
        "3-running" to charge(34, 62, "07:10", 42, 31.2f, isRunning = true),
        "4-old" to charge(28, 88, "21:10", 95, 35.5f, ago = 480).let { MadeCharge(it.session, emptyList()) },
    )

    private class MadeCharge(val session: ChargeSessionMetrics, val readings: List<ChargeReading>) {
        val row: SessionRow
            get() = SessionRow(session, assess(session, designCapacityMah = 3_700))

        fun with(alarm: AlarmResult) = MadeCharge(session.copy(alarm = alarm), readings)
    }

    private fun at(time: String, ago: Long = 0): Long {
        return TODAY.minusDays(ago).atTime(LocalTime.parse(time)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** A charge that warms up to [peakC] and cools near its end, read every 15 minutes or less. */
    private fun charge(
        from: Int,
        to: Int,
        start: String,
        minutes: Int,
        peakC: Float,
        ago: Long = 0,
        source: ChargingSource = ChargingSource.AC,
        isRunning: Boolean = false,
        nearFullMinutes: Int = 0,
        isAfterMissed: Boolean = false,
    ): MadeCharge {
        val startMs = at(start, ago)
        val risingMinutes = minutes - nearFullMinutes
        val readings = ((0 until minutes step 15) + minutes).map { minute ->
            val part = minute / minutes.toFloat()
            ChargeReading(
                timeMs = startMs + minute * 60_000L,
                levelPercent = from + ((to - from) * minOf(1f, minute / risingMinutes.toFloat())).toInt(),
                temperatureC = 28f + (peakC - 28f) * sin(minOf(1f, part * 1.5f) * PI.toFloat() / 2) - 6f * maxOf(0f, part - 0.7f),
            )
        }
        val hottestC = checkNotNull(readings.maxOf { it.temperatureC ?: 0f })
        fun seconds(holds: (ChargeReading) -> Boolean): Long {
            return readings.zipWithNext().filter { (a, b) -> holds(a) && holds(b) }.sumOf { (a, b) -> (b.timeMs - a.timeMs) / 1000 }
        }
        return MadeCharge(
            session = ChargeSessionMetrics(
                id = startMs,
                startedAtMs = startMs,
                lastSeenAtMs = startMs + minutes * 60_000L,
                startLevelPercent = from,
                currentLevelPercent = to,
                startChargeCounterUah = from * 33_500,
                currentChargeCounterUah = to * 33_500,
                maxTemperatureC = hottestC,
                averageTemperatureC = readings.mapNotNull { it.temperatureC }.average().toFloat(),
                sampleCount = readings.size,
                chargingSource = source,
                status = if (isRunning) SessionStatus.ACTIVE else SessionStatus.COMPLETED,
                timeAbove40Sec = seconds { (it.temperatureC ?: 0f) >= 40f },
                timeAbove85Sec = seconds { it.levelPercent >= 85 },
                timeAbove90Sec = seconds { it.levelPercent >= 90 },
                longestGapSec = 15 * 60L,
                followsMissedCharge = isAfterMissed,
            ),
            readings = readings,
        )
    }

    private fun allSignals() = BatterySnapshot(
        timestampMs = 1_766_700_000_000L,
        levelPercent = 80,
        temperatureC = 31.2f,
        voltageMv = 4_312,
        currentUa = 1_450_000,
        chargeCounterUah = 2_672_000,
        chargingSource = ChargingSource.USB,
        chargingState = ChargingState.CHARGING,
        cycleCount = 412,
        condition = BatteryCondition.GOOD,
    )

    private fun mixedSignals() = allSignals().copy(
        temperatureC = null,
        currentUa = 1_450,
        chargeCounterUah = null,
        cycleCount = null,
    )

    private companion object {
        const val WORTH_A_PICTURE_PX = 150f
        val TODAY: LocalDate = LocalDate.of(2025, 12, 25)
    }
}
