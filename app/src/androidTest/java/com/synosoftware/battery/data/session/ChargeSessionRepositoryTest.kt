package com.synosoftware.battery.data.session

import androidx.room.Room
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import androidx.test.platform.app.InstrumentationRegistry

class ChargeSessionRepositoryTest {
    @Test
    fun staleChargingSessionStartsFreshSessionWithoutCountingTheGap() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BatteryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ChargeSessionRepository(database, database.chargeSessionDao())
            val now = 1_000_000L
            val stale = seedActiveSession(
                startedAtMs = now - 2 * 60 * 60 * 1000L,
                lastSeenAtMs = now - 46 * 60 * 1000L,
                currentLevelPercent = 92,
                timeAbove85Sec = 600L,
                timeAbove90Sec = 120L,
            )
            val staleId = database.chargeSessionDao().insert(stale)

            val news = repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now,
                    levelPercent = 93,
                    temperatureC = 41f,
                    chargingState = ChargingState.CHARGING,
                ),
                targetPercent = 90,
            )

            val staleRow = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(staleId, staleRow.id)
            assertEquals(SessionStatus.COMPLETED, staleRow.status)
            assertEquals(staleRow.lastSeenAtMs, staleRow.endedAtMs)
            assertEquals(600L, staleRow.timeAbove85Sec)
            assertEquals(120L, staleRow.timeAbove90Sec)
            val activeRow = database.chargeSessionDao().getActiveSession()
            assertNotNull(activeRow)
            assertEquals(now, activeRow?.startedAtMs)
            assertEquals(now, activeRow?.lastSeenAtMs)
            assertEquals(0L, activeRow?.timeAbove85Sec)
            assertEquals(0L, activeRow?.timeAbove90Sec)
            // The level was above the target before, so nothing passed it now.
            assertNull(news.alarmSessionId)
        } finally {
            database.close()
        }
    }

    @Test
    fun staleUnpluggedSessionClosesWithoutCountingTheGap() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BatteryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ChargeSessionRepository(database, database.chargeSessionDao())
            val now = 2_000_000L
            val stale = seedActiveSession(
                startedAtMs = now - 90 * 60 * 1000L,
                lastSeenAtMs = now - 50 * 60 * 1000L,
                currentLevelPercent = 88,
                timeAbove85Sec = 900L,
                timeAbove90Sec = 0L,
            )
            database.chargeSessionDao().insert(stale)

            val news = repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now,
                    levelPercent = 87,
                    temperatureC = 34f,
                    chargingState = ChargingState.DISCHARGING,
                ),
                targetPercent = 90,
            )

            val staleRow = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(SessionStatus.COMPLETED, staleRow.status)
            assertEquals(staleRow.lastSeenAtMs, staleRow.endedAtMs)
            assertEquals(900L, staleRow.timeAbove85Sec)
            assertEquals(0L, staleRow.timeAbove90Sec)
            assertNull(database.chargeSessionDao().getActiveSession())
            assertNull(news.alarmSessionId)
        } finally {
            database.close()
        }
    }

    @Test
    fun unpluggingKeepsTheChargerOfTheSession() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BatteryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ChargeSessionRepository(database, database.chargeSessionDao())
            val now = 5_000_000L
            val active = seedActiveSession(
                startedAtMs = now - 40 * 60 * 1000L,
                lastSeenAtMs = now,
                currentLevelPercent = 84,
                timeAbove85Sec = 0L,
                timeAbove90Sec = 0L,
            )
            database.chargeSessionDao().insert(active)

            repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now + 60_000L,
                    levelPercent = 84,
                    temperatureC = 34f,
                    chargingState = ChargingState.DISCHARGING,
                ),
                targetPercent = 90,
            )

            val finished = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(SessionStatus.COMPLETED, finished.status)
            assertEquals(ChargingSource.USB, finished.chargingSource)
        } finally {
            database.close()
        }
    }

    @Test
    fun activeSessionCountsTimeBetweenReadingsThatAgree() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BatteryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ChargeSessionRepository(database, database.chargeSessionDao())
            val now = 3_000_000L
            val active = seedActiveSession(
                startedAtMs = now - 5 * 60 * 1000L,
                lastSeenAtMs = now,
                currentLevelPercent = 84,
                currentTemperatureC = 39f,
                maxTemperatureC = 39f,
                timeAbove35Sec = 0L,
                timeAbove40Sec = 0L,
                timeAbove43Sec = 0L,
                timeAbove45Sec = 0L,
                timeAbove80Sec = 0L,
                timeAbove85Sec = 0L,
                timeAbove90Sec = 0L,
                timeAbove95Sec = 0L,
            )
            database.chargeSessionDao().insert(active)

            repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now + 60_000L,
                    levelPercent = 86,
                    temperatureC = 41f,
                    chargingState = ChargingState.CHARGING,
                ),
                targetPercent = 90,
            )

            repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now + 120_000L,
                    levelPercent = 91,
                    temperatureC = 44f,
                    chargingState = ChargingState.CHARGING,
                ),
                targetPercent = 90,
            )

            val row = checkNotNull(database.chargeSessionDao().getActiveSession())
            assertEquals(120L, row.timeAbove35Sec)
            assertEquals(60L, row.timeAbove40Sec)
            assertEquals(0L, row.timeAbove43Sec)
            assertEquals(0L, row.timeAbove45Sec)
            assertEquals(120L, row.timeAbove80Sec)
            assertEquals(60L, row.timeAbove85Sec)
            assertEquals(0L, row.timeAbove90Sec)
            assertEquals(0L, row.timeAbove95Sec)
            // 39C/84% then 41C/86% then 44C/91%: only the last gap has 40C or more and 85% or
            // more at both of its ends.
            assertEquals(60L, row.timeHotAndAbove85Sec)
            assertEquals(0L, row.timeVeryHotAndAbove90Sec)
        } finally {
            database.close()
        }
    }

    @Test
    fun activeSessionAccumulatesVeryHotNearFullExposure() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, BatteryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ChargeSessionRepository(database, database.chargeSessionDao())
            val now = 4_000_000L
            val active = seedActiveSession(
                startedAtMs = now - 5 * 60 * 1000L,
                lastSeenAtMs = now,
                currentLevelPercent = 91,
                timeAbove85Sec = 0L,
                timeAbove90Sec = 0L,
                currentTemperatureC = 44f,
                maxTemperatureC = 44f,
            )
            database.chargeSessionDao().insert(active)

            repository.recordSnapshot(
                snapshot = snapshot(
                    timestampMs = now + 60_000L,
                    levelPercent = 92,
                    temperatureC = 44f,
                    chargingState = ChargingState.CHARGING,
                ),
                targetPercent = 85,
            )

            val row = checkNotNull(database.chargeSessionDao().getActiveSession())
            assertEquals(60L, row.timeHotAndAbove85Sec)
            assertEquals(60L, row.timeVeryHotAndAbove90Sec)
        } finally {
            database.close()
        }
    }

    private fun seedActiveSession(
        startedAtMs: Long,
        lastSeenAtMs: Long,
        currentLevelPercent: Int,
        timeAbove85Sec: Long,
        timeAbove90Sec: Long,
        currentTemperatureC: Float = 41f,
        maxTemperatureC: Float = 41f,
        timeAbove35Sec: Long = 0L,
        timeAbove40Sec: Long = 0L,
        timeAbove43Sec: Long = 0L,
        timeAbove45Sec: Long = 0L,
        timeAbove80Sec: Long = 0L,
        timeAbove95Sec: Long = 0L,
    ): ChargeSessionEntity {
        return ChargeSessionEntity(
            startedAtMs = startedAtMs,
            lastSeenAtMs = lastSeenAtMs,
            endedAtMs = null,
            startLevelPercent = 60,
            currentLevelPercent = currentLevelPercent,
            startChargeCounterUah = 1_000_000,
            currentChargeCounterUah = 2_000_000,
            startTemperatureC = 33f,
            currentTemperatureC = currentTemperatureC,
            maxTemperatureC = maxTemperatureC,
            averageTemperatureC = 39f,
            chargingSource = ChargingSource.USB,
            chargingState = ChargingState.CHARGING,
            status = SessionStatus.ACTIVE,
            sampleCount = 3,
            timeAbove85Sec = timeAbove85Sec,
            timeAbove90Sec = timeAbove90Sec,
            lastNotifiedTargetPercent = null,
            gainPercent = 32,
            timeAbove35Sec = timeAbove35Sec,
            timeAbove40Sec = timeAbove40Sec,
            timeAbove43Sec = timeAbove43Sec,
            timeAbove45Sec = timeAbove45Sec,
            timeAbove80Sec = timeAbove80Sec,
            timeAbove95Sec = timeAbove95Sec,
        )
    }

    private fun snapshot(
        timestampMs: Long,
        levelPercent: Int,
        temperatureC: Float,
        chargingState: ChargingState,
    ): BatterySnapshot {
        return BatterySnapshot(
            timestampMs = timestampMs,
            levelPercent = levelPercent,
            temperatureC = temperatureC,
            voltageMv = 4100,
            currentUa = 900_000,
            chargeCounterUah = 2_100_000,
            // An unplugged device reports no charger.
            chargingSource = if (chargingState == ChargingState.DISCHARGING) ChargingSource.NONE else ChargingSource.USB,
            chargingState = chargingState,
        )
    }
}
