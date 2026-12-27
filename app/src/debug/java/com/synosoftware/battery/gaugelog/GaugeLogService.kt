package com.synosoftware.battery.gaugelog

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.synosoftware.battery.R
import java.io.BufferedWriter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Writes one line per battery broadcast to a file, for the gauge test of
 * `specs/plan/stage 0 gauge test.md`. One run records one charge: it ends at
 * the unplug, or when the person stops it.
 */
class GaugeLogService : Service() {
    // The writer thread owns the file, the counters below and the value of
    // `readings`, so no reading waits on the main thread.
    private val writerThread = HandlerThread("gauge-log")
    private lateinit var writerHandler: Handler
    private lateinit var writer: BufferedWriter
    private var count = 0
    private var wasPlugged = false

    private lateinit var wakeLock: PowerManager.WakeLock

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, battery: Intent) = record(battery)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.gauge_log_title), NotificationManager.IMPORTANCE_LOW),
        )
        ServiceCompat.startForeground(
            this,
            NOTIFICATION,
            notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            },
        )

        // A phone may sleep with the screen off, and a sleeping phone delivers
        // no broadcast. The lock keeps the log complete for the whole charge.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "battery:gauge-log")
        wakeLock.acquire()

        writerThread.start()
        writerHandler = Handler(writerThread.looper)
        writerHandler.post(::open)
        // Android sends the current battery state at once, so the log starts
        // with a reading.
        ContextCompat.registerReceiver(
            this,
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            null,
            writerHandler,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        // The thread first writes the readings it already holds, then closes.
        writerHandler.post(::close)
        writerThread.quitSafely()
        wakeLock.release()
        super.onDestroy()
    }

    private fun open() {
        val started = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date())
        writer = File(gaugeLogDir().apply { mkdirs() }, "gauge-$started.csv").bufferedWriter()
        writer.appendLine(deviceLine(this))
        writer.appendLine(COLUMNS)
        mutableReadings.value = 0
    }

    private fun record(battery: Intent) {
        writer.appendLine(readingLine(battery, getSystemService(BatteryManager::class.java)))
        // Each line reaches the file at once, so a stopped process loses none.
        writer.flush()
        count += 1
        mutableReadings.value = count
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION, notification())

        val plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        if (wasPlugged && !plugged) stopSelf()
        wasPlugged = plugged
    }

    private fun close() {
        writer.close()
        mutableReadings.value = null
    }

    private fun notification(): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.lucide_battery_charging)
        .setContentTitle(getString(R.string.gauge_log_title))
        .setContentText(resources.getQuantityString(R.plurals.gauge_log_readings, count, count))
        .setContentIntent(
            PendingIntent.getActivity(
                this,
                0,
                // The launcher's intent returns to the open app, where the menu stops the log.
                packageManager.getLaunchIntentForPackage(packageName),
                PendingIntent.FLAG_IMMUTABLE,
            ),
        )
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .build()

    companion object {
        private const val CHANNEL = "gauge_log"
        private const val NOTIFICATION = 1001

        private val mutableReadings = MutableStateFlow<Int?>(null)

        /** The number of readings in the running log, or null while no log runs. */
        val readings: StateFlow<Int?> = mutableReadings
    }
}
