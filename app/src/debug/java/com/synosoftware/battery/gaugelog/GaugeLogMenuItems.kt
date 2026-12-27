package com.synosoftware.battery.gaugelog

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.synosoftware.battery.R
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.ui.AppMenuItem
import com.synosoftware.battery.ui.AppMenuValueItem

/** The menu items that start, stop and share the gauge log. */
@Composable
fun GaugeLogMenuItems(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val service = Intent(context, GaugeLogService::class.java)
    val readings by GaugeLogService.readings.collectAsStateWithLifecycle()
    val count = readings

    if (count == null) {
        AppMenuItem(
            label = T(R.string.gauge_log_start),
            onClick = {
                onDismiss()
                ContextCompat.startForegroundService(context, service)
            },
        )
    } else {
        AppMenuValueItem(
            label = T(R.string.gauge_log_stop),
            value = pluralStringResource(R.plurals.gauge_log_readings, count, count),
            onClick = {
                onDismiss()
                context.stopService(service)
            },
        )
    }

    // A log appears when a run starts, so the list is read again at each start and stop.
    val logs = remember(count == null) { context.gaugeLogs() }
    AppMenuItem(
        label = T(R.string.gauge_log_share),
        enabled = logs.isNotEmpty(),
        onClick = {
            onDismiss()
            context.shareGaugeLogs(logs)
        },
    )
}
