package com.synosoftware.battery.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.synosoftware.battery.R
import com.synosoftware.battery.data.battery.AppAccess
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.domain.BatteryDecision
import com.synosoftware.battery.domain.BatteryHealth
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.CapacityTrend
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.DecisionAction
import com.synosoftware.battery.domain.DecisionReason
import com.synosoftware.battery.domain.HealthVerdict
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.SessionFlaw
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.SignalState
import com.synosoftware.battery.domain.StressLevel
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.healthUseText
import com.synosoftware.battery.i18n.resolveText
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.SessionRow
import com.synosoftware.battery.ui.model.SettingsCard
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BatteryScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun nowScreenShowsTheAdviceAndMovesTheAlarm() {
        val moves = mutableListOf<Int>()
        composeRule.setContent { Now(sampleNowState(), onAlarmMoved = { moves += it }) }

        composeRule.onNodeWithText(text(R.string.stress_high)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.decision_action_cool_or_unplug)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.action_alarm_higher, 5)).performScrollTo().performClick()
        composeRule.onNodeWithContentDescription(text(R.string.action_alarm_lower, 5)).performClick()
        assertEquals(listOf(5, -5), moves)

        composeRule.onNodeWithText(text(R.string.health_title)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun eachFlawOfAChargeHasItsOwnReason() {
        val session = sampleCharge()
        val reasons = SessionFlaw.entries.map { flaw ->
            context.resolveText(healthUseText(SessionAssessment.Weak(flaw), TemperatureUnit.CELSIUS))
        }
        assertEquals(SessionFlaw.entries.size, reasons.distinct().size)

        composeRule.setContent {
            ChargeScreen(
                charge = SessionRow(session, SessionAssessment.Weak(SessionFlaw.WIRELESS)),
                readings = emptyList(),
                today = LocalDate.of(2026, 1, 1),
                unit = TemperatureUnit.CELSIUS,
                contentPadding = PaddingValues(),
            )
        }
        composeRule.onNodeWithText(reasons[SessionFlaw.WIRELESS.ordinal]).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun healthScreenSaysWhenThePhoneReportsNoCapacity() {
        composeRule.setContent {
            HealthScreen(
                state = BatteryUiState(health = BatteryHealth(counterState = SignalState.MISSING, cycleCount = 412)),
                onOpenSettings = {},
                contentPadding = PaddingValues(),
            )
        }

        composeRule.onNodeWithText(text(R.string.health_counter_missing)).assertIsDisplayed()
        composeRule.onNodeWithText("412").assertIsDisplayed()
        composeRule.onAllNodesWithText(text(R.string.health_trend_title)).assertCountEquals(0)
    }

    @Test
    fun healthScreenShowsTheAnswerAndSendsToTheSettingItNames() {
        val opened = mutableListOf<SettingsCard>()
        composeRule.setContent {
            HealthScreen(
                state = BatteryUiState(
                    preferences = UserPreferences(designCapacityMah = 4000),
                    health = BatteryHealth(
                        capacityMah = 3358,
                        capacitySessionCount = 5,
                        capacityRangeMah = 3240..3480,
                        percent = 84,
                        percentRange = 81..87,
                        trend = CapacityTrend.Stable(days = 90, sessionCount = 12),
                        missedChargeCount = 2,
                        finding = HealthVerdict.HOLDS_CHARGE,
                    ),
                    healthTrend = listOf(3390.0, 3360.0, 3358.0).mapIndexed { index, capacityMah ->
                        CapacityPoint(
                            timestampMs = index * 3 * DAY_MS,
                            estimatedFullCapacityMah = capacityMah,
                            averageTemperatureC = 30f,
                            middleLevelPercent = 55,
                        )
                    },
                ),
                onOpenSettings = { opened += it },
                contentPadding = PaddingValues(),
            )
        }

        composeRule.onNodeWithText(text(R.string.value_mah, 3358)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.health_verdict_holds_charge)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.health_from_charges, 5)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(text(R.string.action_open_recording_settings)).performScrollTo().performClick()
        assertEquals(listOf(SettingsCard.BACKGROUND_RECORDING), opened)

        composeRule.onNodeWithText(text(R.string.health_trend_title)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun infoScreenShowsWhatFollowsFromAMissingSignal() {
        composeRule.setContent {
            HowItWorksScreen(
                state = sampleNowState().let { state ->
                    state.copy(currentSnapshot = state.currentSnapshot?.copy(chargeCounterUah = null))
                },
                contentPadding = PaddingValues(),
            )
        }

        composeRule.onNodeWithText(text(R.string.info_signals_title)).assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.signal_loss_charge_counter)).assertIsDisplayed()
        show(R.string.evidence_measured)
        show(R.string.evidence_experimental)
    }

    @Test
    fun whatIsNotAllowedGoesOnceItIsSettled() {
        var state by mutableStateOf(
            sampleNowState().copy(
                preferences = UserPreferences(recordingNoteRead = false),
                access = AppAccess(showsAlarm = false),
            ),
        )
        composeRule.setContent {
            Now(
                state = state,
                onRecordingNoteClosed = {
                    state = state.copy(preferences = state.preferences.copy(recordingNoteRead = true))
                },
            )
        }

        composeRule.onNodeWithText(text(R.string.alarm_notifications_off)).assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.action_close_note)).performClick()
        composeRule.onAllNodesWithText(text(R.string.now_recording_note)).assertCountEquals(0)

        composeRule.runOnIdle { state = state.copy(access = AppAccess(showsAlarm = true)) }
        composeRule.onAllNodesWithText(text(R.string.alarm_notifications_off)).assertCountEquals(0)
    }

    @Composable
    private fun Now(state: BatteryUiState, onAlarmMoved: (Int) -> Unit = {}, onRecordingNoteClosed: () -> Unit = {}) {
        NowScreen(
            state = state,
            onAlarmMoved = onAlarmMoved,
            onAccessChanged = {},
            onRecordingNoteClosed = onRecordingNoteClosed,
            onOpenCharge = {},
            onOpenHealth = {},
            onOpenSettings = {},
            contentPadding = PaddingValues(),
        )
    }

    private fun sampleCharge() = ChargeSessionMetrics(
        id = 1L,
        startedAtMs = 0L,
        lastSeenAtMs = 60 * 60_000L,
        startLevelPercent = 22,
        currentLevelPercent = 80,
        startChargeCounterUah = null,
        currentChargeCounterUah = null,
        maxTemperatureC = 36f,
        averageTemperatureC = 33f,
        sampleCount = 6,
        chargingSource = ChargingSource.WIRELESS,
        status = SessionStatus.COMPLETED,
    )

    /** Scrolls the list to the text and checks that it is on the screen. */
    private fun show(resId: Int): SemanticsNodeInteraction {
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text(resId)))
        return composeRule.onNodeWithText(text(resId)).assertIsDisplayed()
    }

    private fun sampleNowState(): BatteryUiState {
        return BatteryUiState(
            preferences = UserPreferences(targetChargePercent = 85, designCapacityMah = 5000, recordingNoteRead = true),
            health = BatteryHealth(
                capacityMah = 4000,
                capacitySessionCount = 5,
                capacityRangeMah = 3900..4100,
                percent = 80,
                percentRange = 78..82,
                trend = CapacityTrend.Stable(days = 90, sessionCount = 12),
            ),
            currentSnapshot = BatterySnapshot(
                timestampMs = 1_000L,
                levelPercent = 86,
                temperatureC = 42f,
                voltageMv = 4100,
                currentUa = 980_000,
                chargeCounterUah = 2_800_000,
                chargingSource = ChargingSource.AC,
                chargingState = ChargingState.CHARGING,
            ),
            decision = BatteryDecision(
                stress = StressLevel.HIGH_STRESS,
                reason = DecisionReason.HOT_CHARGING,
                action = DecisionAction.COOL_OR_UNPLUG,
                timeToTargetMinutes = 12,
                timeToFullMinutes = 42,
            ),
        )
    }

    private fun text(resId: Int, vararg args: Any): String {
        return context.T(resId, *args)
    }

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
