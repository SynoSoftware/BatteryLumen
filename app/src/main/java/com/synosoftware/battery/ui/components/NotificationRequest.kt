package com.synosoftware.battery.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.synosoftware.battery.R
import com.synosoftware.battery.data.notification.ALARM_CHANNEL
import com.synosoftware.battery.data.notification.HEAT_CHANNEL
import com.synosoftware.battery.data.notification.showsNotifications
import com.synosoftware.battery.i18n.T

/** Lets the alarm ring: by Android's dialog, or on Android's settings page when no dialog can help. */
@Composable
fun AllowAlarmButton(onAnswered: () -> Unit) {
    AllowButton(ALARM_CHANNEL, T(R.string.action_allow_alarm), onAnswered)
}

/** Lets the heat warnings come, as [AllowAlarmButton] does for the alarm. */
@Composable
fun AllowHeatWarningsButton(onAnswered: () -> Unit) {
    AllowButton(HEAT_CHANNEL, T(R.string.action_allow_heat_warnings), onAnswered)
}

@Composable
private fun AllowButton(channel: String, description: String, onAnswered: () -> Unit) {
    AppButton(
        label = T(R.string.action_allow),
        iconRes = R.drawable.lucide_bell,
        description = description,
        onClick = rememberNotificationRequest(channel, onAnswered),
    )
}

@Composable
private fun rememberNotificationRequest(channel: String, onAnswered: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return { context.openNotificationSettings() }
    }

    fun refusedOnce(): Boolean {
        return activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true
    }
    var wasRefusedOnce by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // After a second refusal Android answers no without a dialog, and says "refused once"
        // neither before nor after the request.
        val refusedForGood = !granted && !wasRefusedOnce && !refusedOnce()
        // The permission can be there while the person switched off the channel itself.
        val channelIsOff = granted && !context.showsNotifications(channel)
        if (refusedForGood || channelIsOff) context.openNotificationSettings()
        onAnswered()
    }
    return {
        wasRefusedOnce = refusedOnce()
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun Context.openNotificationSettings() {
    startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            // The localized context is not an activity, and Android then asks for a new task.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

/** Android's page for the alarm, where the person picks its sound. */
fun Context.openAlarmSound() {
    startActivity(
        Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, ALARM_CHANNEL)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
