package com.synosoftware.battery

import android.app.Application
import com.synosoftware.battery.data.work.ChargeRecordWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class BatteryApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    /** Lives as long as the process, which Android ends without a call. */
    private val processScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        processScope.launch {
            container.settingsRepository.preferences
                .map { it.recordsInBackground }
                .distinctUntilChanged()
                .collect { records ->
                    if (records) ChargeRecordWorker.start(this@BatteryApp) else ChargeRecordWorker.stop(this@BatteryApp)
                }
        }
        processScope.launch {
            container.settingsRepository.preferences
                .map { it.language }
                .distinctUntilChanged()
                .collect { language -> container.notificationManager.createChannels(language) }
        }
    }
}
