package com.synosoftware.battery

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.synosoftware.battery.data.ChargeRecorder
import com.synosoftware.battery.data.battery.BatteryMonitor
import com.synosoftware.battery.data.battery.appAccess
import com.synosoftware.battery.data.export.DataExporter
import com.synosoftware.battery.data.notification.ChargingNotificationManager
import com.synosoftware.battery.data.preferences.SettingsRepository
import com.synosoftware.battery.data.session.BatteryDatabase
import com.synosoftware.battery.data.session.MIGRATIONS
import com.synosoftware.battery.data.session.ChargeSessionRepository
import com.synosoftware.battery.ui.BatteryViewModel

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database: BatteryDatabase by lazy {
        Room.databaseBuilder(
            appContext,
            BatteryDatabase::class.java,
            "battery_lumen.db",
        )
            .addMigrations(*MIGRATIONS)
            .build()
    }

    val batteryMonitor: BatteryMonitor by lazy {
        BatteryMonitor(appContext)
    }

    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(appContext)
    }

    val notificationManager: ChargingNotificationManager by lazy {
        ChargingNotificationManager(appContext)
    }

    val chargeSessionRepository: ChargeSessionRepository by lazy {
        ChargeSessionRepository(
            database = database,
            dao = database.chargeSessionDao(),
        )
    }

    val recorder: ChargeRecorder by lazy {
        ChargeRecorder(chargeSessionRepository, notificationManager)
    }

    val batteryViewModelFactory: ViewModelProvider.Factory by lazy {
        viewModelFactory {
            initializer {
                BatteryViewModel(
                    batteryMonitor = batteryMonitor,
                    sessionRepository = chargeSessionRepository,
                    settingsRepository = settingsRepository,
                    recorder = recorder,
                    exporter = DataExporter(appContext, chargeSessionRepository),
                    readAccess = appContext::appAccess,
                )
            }
        }
    }
}
