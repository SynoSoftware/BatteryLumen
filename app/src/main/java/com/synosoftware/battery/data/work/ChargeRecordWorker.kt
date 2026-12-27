package com.synosoftware.battery.data.work

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.synosoftware.battery.BatteryApp
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.buildChargeRateBuckets
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Records the battery while the app is closed. Each run takes one reading and plans the next
 * run, so the runs form a chain: every few minutes while a charger is connected, and one run
 * at the next plug-in after the phone left the charger. The run after the unplug ends the
 * session.
 */
class ChargeRecordWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val minutes = try {
            record()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // A run that failed still plans the next one: with the chain broken, recording
            // would stop until the person opens the app again.
            Log.e(TAG, "The reading was not recorded", failure)
            MAX_GAP_MINUTES
        }
        // The next run is appended to this one. Replacing would cancel the run that asks.
        WorkManager.getInstance(applicationContext)
            .enqueueUniqueWork(NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, nextRun(minutes))
        return Result.success()
    }

    /** Returns the minutes to the next reading, or null when the phone is on battery. */
    private suspend fun record(): Long? {
        val container = (applicationContext as BatteryApp).container
        val snapshot = container.batteryMonitor.current() ?: return MAX_GAP_MINUTES
        val preferences = container.settingsRepository.preferences.first()
        val target = preferences.targetChargePercent
        val sessions = container.chargeSessionRepository

        container.recorder.record(snapshot, preferences)

        val minutesToTarget = container.decisionEngine.analyze(
            snapshot = snapshot,
            session = sessions.observeActiveSession().first(),
            targetPercent = target,
            historicalBuckets = buildChargeRateBuckets(sessions.observeFinishedSessions().first()),
        ).timeToTargetMinutes
        return minutesToNextReading(snapshot, target, minutesToTarget)
    }

    companion object {
        private const val TAG = "ChargeRecordWorker"
        private const val NAME = "charge-record"

        /** Starts the chain when none runs. Each app start calls it, which costs nothing then. */
        fun start(context: Context) {
            WorkManager.getInstance(context)
                .enqueueUniqueWork(NAME, ExistingWorkPolicy.KEEP, nextRun(minutes = null))
        }

        /** Ends the chain, and with it the target alarm while the app is closed. */
        fun stop(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }

        private fun nextRun(minutes: Long?): OneTimeWorkRequest {
            val request = OneTimeWorkRequestBuilder<ChargeRecordWorker>()
            return if (minutes == null) {
                request.setConstraints(Constraints.Builder().setRequiresCharging(true).build()).build()
            } else {
                // No charging condition: one run must come after the unplug to end the session.
                request.setInitialDelay(minutes, TimeUnit.MINUTES).build()
            }
        }
    }
}

/**
 * The minutes until the recorder reads again, or null when it waits for the next plug-in.
 * Below the target the next reading comes when the target is expected, so the alarm is
 * minutes late at most. [minutesToTarget] is null when no rate predicts the target.
 */
internal fun minutesToNextReading(snapshot: BatterySnapshot, targetPercent: Int, minutesToTarget: Int?): Long? {
    return when {
        !snapshot.isPluggedIn -> null
        snapshot.levelPercent >= targetPercent -> MAX_GAP_MINUTES
        else -> (minutesToTarget?.toLong() ?: MAX_GAP_MINUTES).coerceIn(MIN_GAP_MINUTES, MAX_GAP_MINUTES)
    }
}

private const val MIN_GAP_MINUTES = 1L
private const val MAX_GAP_MINUTES = 15L
