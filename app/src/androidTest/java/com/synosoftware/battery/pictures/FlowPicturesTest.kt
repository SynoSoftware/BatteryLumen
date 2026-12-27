package com.synosoftware.battery.pictures

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.StringRes
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.synosoftware.battery.MainActivity
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.withLanguage
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Walks through the real app as a new user does, with a picture of each step. It needs the app
 * without data and without the notification permission, as `.github/pictures.sh` leaves it.
 */
class FlowPicturesTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private var language = AppLanguage.ENGLISH
    private var step = 0

    @Before
    fun readSystemButtons() {
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
    }

    @Test
    fun newUser() {
        waitForText(R.string.alarm_notifications_off)
        picture("first-start")

        // Two refusals, after which Android shows no dialog and the app opens Android's settings.
        press(R.string.action_allow_alarm)
        val firstNo = systemButton("permission_deny_button")
        picture("permission-dialog")
        firstNo.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitForText(R.string.alarm_notifications_off)
        press(R.string.action_allow_alarm)
        systemButton("permission_deny_and_dont_ask_again_button", "permission_deny_button")
            .performAction(AccessibilityNodeInfo.ACTION_CLICK)
        waitForText(R.string.alarm_notifications_off)
        Thread.sleep(1_000)
        picture("refused-twice")
        press(R.string.action_allow_alarm)
        Thread.sleep(3_000)
        picture("android-notification-settings")
        runShell("pm grant com.synosoftware.battery android.permission.POST_NOTIFICATIONS")
        goBack()
        waitUntilGone(R.string.alarm_notifications_off)
        picture("alarm-allowed")
        press(R.string.action_close_note)
        waitUntilGone(R.string.now_recording_note)
        picture("note-closed")

        openTab(R.string.navigation_health)
        picture("health-before-any-charge")
        openMenu()
        picture("menu")
        pressText(R.string.health_debug_seed_action)
        // The emulator is on its charger from the start, so one charge is recorded already.
        waitForText(R.string.demo_year_question)
        Thread.sleep(500)
        picture("demo-year-question")
        press(R.string.action_delete_charges)
        waitForText(R.string.health_trend_title)
        Thread.sleep(1_500)
        picture("health-with-demo-year")

        press(R.string.action_edit_design_capacity)
        waitForText(R.string.settings_design_title)
        picture("settings-at-design-capacity")
        composeRule.onNode(hasSetTextAction()).performClick()
        Thread.sleep(2_000)
        picture("design-capacity-keyboard")
        composeRule.onNode(hasSetTextAction()).performTextReplacement("4300")
        Thread.sleep(500)
        picture("design-capacity-typed")
        goBack()
        Thread.sleep(1_000)
        press(R.string.action_back)
        waitForText(R.string.health_when_new)
        Thread.sleep(1_000)
        picture("health-in-percent")

        openTab(R.string.navigation_charges)
        picture("charges")
        pressNode(hasClickAction() and hasText("% to ", substring = true))
        waitForText(R.string.charge_use)
        Thread.sleep(1_000)
        picture("charge")
        press(R.string.action_back)
        press(R.string.month_title)
        Thread.sleep(1_000)
        picture("months")
        pressNode(hasText("November"))
        Thread.sleep(1_000)
        picture("charges-november")
        pressText(R.string.filter_hot)
        Thread.sleep(500)
        picture("charges-hot")
        openTab(R.string.navigation_now)
        picture("now-with-demo-year")
        openTab(R.string.navigation_info)
        picture("info")

        openMenu()
        pressText(R.string.settings_title)
        waitForText(R.string.settings_recording_title)
        press(R.string.action_open_battery_use)
        Thread.sleep(3_000)
        picture("android-app-settings")
        goBack()
        waitForText(R.string.settings_recording_switch)
        pressText(R.string.settings_recording_switch)
        waitForText(R.string.settings_recording_off)
        picture("recording-off")
        pressText(R.string.settings_recording_switch)
        waitUntilGone(R.string.settings_recording_off)
        // Android's back leaves Settings as the close button does.
        goBack()
        waitForText(R.string.navigation_info)
        picture("back-from-settings")

        openMenu()
        pressText(R.string.settings_language_title)
        waitForText(R.string.language_name_de)
        Thread.sleep(500)
        picture("language-sheet")
        pressText(R.string.language_name_de)
        language = AppLanguage.GERMAN
        waitForText(R.string.navigation_health)
        Thread.sleep(1_000)
        listOf(R.string.navigation_now, R.string.navigation_health, R.string.navigation_info).forEach { tab ->
            openTab(tab)
            picture("german")
        }

        openMenu()
        picture("german-menu")
        pressText(R.string.menu_export_json)
        Thread.sleep(3_000)
        picture("export-dialog")
    }

    private fun picture(name: String) {
        composeRule.waitForIdle()
        step++
        takePicture("flow-%02d-%s".format(step, name))
    }

    private fun text(@StringRes resId: Int): String = composeRule.activity.withLanguage(language).T(resId)

    private fun waitForText(@StringRes resId: Int) = composeRule.waitUntil(WAIT_MS) {
        composeRule.onAllNodesWithText(text(resId)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun waitUntilGone(@StringRes resId: Int) = composeRule.waitUntil(WAIT_MS) {
        composeRule.onAllNodesWithText(text(resId)).fetchSemanticsNodes().isEmpty()
    }

    /** Presses the button that a screen reader names so. */
    private fun press(@StringRes descriptionRes: Int) = pressNode(hasContentDescription(text(descriptionRes)))

    private fun pressText(@StringRes resId: Int) = pressNode(hasText(text(resId)))

    private fun pressNode(matcher: SemanticsMatcher) {
        if (composeRule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            composeRule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(matcher)
        }
        val node = composeRule.onAllNodes(matcher).onFirst()
        // A button of the bars has nothing around it that scrolls, and needs no scrolling.
        runCatching { node.performScrollTo() }
        node.performClick()
        composeRule.waitForIdle()
    }

    private fun openTab(@StringRes labelRes: Int) {
        pressText(labelRes)
        Thread.sleep(1_000)
    }

    private fun openMenu() {
        press(R.string.menu_more)
        Thread.sleep(500)
    }

    private fun goBack() {
        automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        Thread.sleep(1_000)
    }

    /** The first of the named buttons that Android's permission dialog shows. */
    private fun systemButton(vararg names: String): AccessibilityNodeInfo {
        val endMs = SystemClock.uptimeMillis() + WAIT_MS
        while (SystemClock.uptimeMillis() < endMs) {
            val window = automation.rootInActiveWindow
            names.forEach { name ->
                window?.findAccessibilityNodeInfosByViewId("com.android.permissioncontroller:id/$name")
                    ?.firstOrNull()
                    ?.let { return it }
            }
            Thread.sleep(200)
        }
        error("Android's permission dialog shows none of ${names.toList()}")
    }

    private companion object {
        const val WAIT_MS = 10_000L
    }
}
