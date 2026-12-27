package com.synosoftware.battery.data.session

import android.content.Context
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import androidx.test.platform.app.InstrumentationRegistry

class BatteryDatabaseMigrationTest {
    @Test
    fun migrateV1KeepsSessionRow() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-v1"
        context.deleteDatabase(name)
        createLegacyDatabaseV1(context, name)

        val database = Room.databaseBuilder(context, BatteryDatabase::class.java, name)
            .allowMainThreadQueries()
            .addMigrations(*MIGRATIONS)
            .build()
        try {
            val session = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(1L, session.id)
            assertEquals(1_000L, session.startedAtMs)
            assertEquals(2_000L, session.lastSeenAtMs)
            assertEquals(2_000L, session.endedAtMs)
            assertEquals(55, session.startLevelPercent)
            assertEquals(92, session.currentLevelPercent)
            assertNull(session.startChargeCounterUah)
            assertNull(session.currentChargeCounterUah)
            assertEquals(3, session.sampleCount)
            assertEquals(600L, session.timeAbove85Sec)
            assertEquals(120L, session.timeAbove90Sec)
            assertEquals(0L, session.timeAbove35Sec)
            assertEquals(0L, session.timeAbove40Sec)
            assertEquals(0L, session.timeAbove43Sec)
            assertEquals(0L, session.timeAbove45Sec)
            assertEquals(0L, session.timeAbove80Sec)
            assertEquals(0L, session.timeAbove95Sec)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrateV2KeepsSessionRow() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-v2"
        context.deleteDatabase(name)
        createLegacyDatabaseV2(context, name)

        val database = Room.databaseBuilder(context, BatteryDatabase::class.java, name)
            .allowMainThreadQueries()
            .addMigrations(*MIGRATIONS)
            .build()
        try {
            val session = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(1L, session.id)
            assertEquals(5_000L, session.startedAtMs)
            assertEquals(6_000L, session.lastSeenAtMs)
            assertEquals(6_000L, session.endedAtMs)
            assertEquals(40, session.startLevelPercent)
            assertEquals(81, session.currentLevelPercent)
            assertNull(session.startChargeCounterUah)
            assertNull(session.currentChargeCounterUah)
            assertEquals(4, session.sampleCount)
            assertEquals(300L, session.timeAbove85Sec)
            assertEquals(0L, session.timeAbove90Sec)
            assertEquals(0L, session.timeAbove35Sec)
            assertEquals(0L, session.timeAbove40Sec)
            assertEquals(0L, session.timeAbove43Sec)
            assertEquals(0L, session.timeAbove45Sec)
            assertEquals(0L, session.timeAbove80Sec)
            assertEquals(0L, session.timeAbove95Sec)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrateV3AddsRawExposureColumns() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-v3"
        context.deleteDatabase(name)
        createLegacyDatabaseV3(context, name)

        val database = Room.databaseBuilder(context, BatteryDatabase::class.java, name)
            .allowMainThreadQueries()
            .addMigrations(*MIGRATIONS)
            .build()
        try {
            val session = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(1L, session.id)
            assertEquals(0L, session.timeAbove35Sec)
            assertEquals(0L, session.timeAbove40Sec)
            assertEquals(0L, session.timeAbove43Sec)
            assertEquals(0L, session.timeAbove45Sec)
            assertEquals(0L, session.timeAbove80Sec)
            assertEquals(0L, session.timeAbove95Sec)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrateV4AddsCombinedExposureAndGapColumns() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-v4"
        context.deleteDatabase(name)
        createLegacyDatabaseV4(context, name)

        val database = Room.databaseBuilder(context, BatteryDatabase::class.java, name)
            .allowMainThreadQueries()
            .addMigrations(*MIGRATIONS)
            .build()
        try {
            val session = database.chargeSessionDao().observeFinishedSessions().first().single()
            assertEquals(1L, session.id)
            assertEquals(0L, session.timeHotAndAbove85Sec)
            assertEquals(0L, session.timeVeryHotAndAbove90Sec)
            assertEquals(0L, session.longestGapSec)
            assertEquals(false, session.followsMissedCharge)
            // The old row says which target it announced, but not whether the alarm rang.
            assertEquals(85, session.lastNotifiedTargetPercent)
            assertNull(session.alarmAtMs)
            assertNull(session.alarmRang)
            assertEquals(0L, session.timeWarmAndAbove90Sec)
        } finally {
            database.close()
        }
    }

    private fun createLegacyDatabaseV1(context: Context, name: String) {
        val database = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `charge_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `startedAtMs` INTEGER NOT NULL,
                    `lastSeenAtMs` INTEGER NOT NULL,
                    `endedAtMs` INTEGER,
                    `startLevelPercent` INTEGER NOT NULL,
                    `currentLevelPercent` INTEGER NOT NULL,
                    `startTemperatureC` REAL,
                    `currentTemperatureC` REAL,
                    `maxTemperatureC` REAL,
                    `averageTemperatureC` REAL,
                    `chargingSource` TEXT NOT NULL,
                    `chargingState` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `sampleCount` INTEGER NOT NULL,
                    `timeAbove85Sec` INTEGER NOT NULL,
                    `timeAbove90Sec` INTEGER NOT NULL,
                    `lastNotifiedTargetPercent` INTEGER,
                    `gainPercent` INTEGER NOT NULL,
                    `quality` TEXT NOT NULL,
                    `usefulForHealth` INTEGER NOT NULL,
                    `evidenceGrade` TEXT NOT NULL,
                    `confidenceLevel` TEXT NOT NULL,
                    `confidenceReason` TEXT NOT NULL,
                    `thermalStress` TEXT NOT NULL,
                    `chargeLevelStress` TEXT NOT NULL,
                    `combinedStress` TEXT NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO `charge_sessions` (
                    `id`,
                    `startedAtMs`,
                    `lastSeenAtMs`,
                    `endedAtMs`,
                    `startLevelPercent`,
                    `currentLevelPercent`,
                    `startTemperatureC`,
                    `currentTemperatureC`,
                    `maxTemperatureC`,
                    `averageTemperatureC`,
                    `chargingSource`,
                    `chargingState`,
                    `status`,
                    `sampleCount`,
                    `timeAbove85Sec`,
                    `timeAbove90Sec`,
                    `lastNotifiedTargetPercent`,
                    `gainPercent`,
                    `quality`,
                    `usefulForHealth`,
                    `evidenceGrade`,
                    `confidenceLevel`,
                    `confidenceReason`,
                    `thermalStress`,
                    `chargeLevelStress`,
                    `combinedStress`
                ) VALUES (
                    1,
                    1000,
                    2000,
                    2000,
                    55,
                    92,
                    31.5,
                    32.5,
                    33.5,
                    32.0,
                    'USB',
                    'DISCHARGING',
                    'COMPLETED',
                    3,
                    600,
                    120,
                    90,
                    37,
                    'USEFUL',
                    1,
                    'ESTIMATED',
                    'HIGH',
                    'confidence reason',
                    'NORMAL',
                    'HIGH_STRESS',
                    'HIGH_STRESS'
                )
                """.trimIndent(),
            )
            database.version = 1
        } finally {
            database.close()
        }
    }

    private fun createLegacyDatabaseV2(context: Context, name: String) {
        val database = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `charge_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `startedAtMs` INTEGER NOT NULL,
                    `lastSeenAtMs` INTEGER NOT NULL,
                    `endedAtMs` INTEGER,
                    `startLevelPercent` INTEGER NOT NULL,
                    `currentLevelPercent` INTEGER NOT NULL,
                    `startTemperatureC` REAL,
                    `currentTemperatureC` REAL,
                    `maxTemperatureC` REAL,
                    `averageTemperatureC` REAL,
                    `chargingSource` TEXT NOT NULL,
                    `chargingState` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `sampleCount` INTEGER NOT NULL,
                    `timeAbove85Sec` INTEGER NOT NULL,
                    `timeAbove90Sec` INTEGER NOT NULL,
                    `lastNotifiedTargetPercent` INTEGER,
                    `gainPercent` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO `charge_sessions` (
                    `id`,
                    `startedAtMs`,
                    `lastSeenAtMs`,
                    `endedAtMs`,
                    `startLevelPercent`,
                    `currentLevelPercent`,
                    `startTemperatureC`,
                    `currentTemperatureC`,
                    `maxTemperatureC`,
                    `averageTemperatureC`,
                    `chargingSource`,
                    `chargingState`,
                    `status`,
                    `sampleCount`,
                    `timeAbove85Sec`,
                    `timeAbove90Sec`,
                    `lastNotifiedTargetPercent`,
                    `gainPercent`
                ) VALUES (
                    1,
                    5000,
                    6000,
                    6000,
                    40,
                    81,
                    29.0,
                    30.0,
                    31.0,
                    30.5,
                    'AC',
                    'DISCHARGING',
                    'COMPLETED',
                    4,
                    300,
                    0,
                    85,
                    41
                )
                """.trimIndent(),
            )
            database.version = 2
        } finally {
            database.close()
        }
    }

    private fun createLegacyDatabaseV3(context: Context, name: String) {
        val database = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `charge_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `startedAtMs` INTEGER NOT NULL,
                    `lastSeenAtMs` INTEGER NOT NULL,
                    `endedAtMs` INTEGER,
                    `startLevelPercent` INTEGER NOT NULL,
                    `currentLevelPercent` INTEGER NOT NULL,
                    `startChargeCounterUah` INTEGER,
                    `currentChargeCounterUah` INTEGER,
                    `startTemperatureC` REAL,
                    `currentTemperatureC` REAL,
                    `maxTemperatureC` REAL,
                    `averageTemperatureC` REAL,
                    `chargingSource` TEXT NOT NULL,
                    `chargingState` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `sampleCount` INTEGER NOT NULL,
                    `timeAbove85Sec` INTEGER NOT NULL,
                    `timeAbove90Sec` INTEGER NOT NULL,
                    `lastNotifiedTargetPercent` INTEGER,
                    `gainPercent` INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO `charge_sessions` (
                    `id`,
                    `startedAtMs`,
                    `lastSeenAtMs`,
                    `endedAtMs`,
                    `startLevelPercent`,
                    `currentLevelPercent`,
                    `startChargeCounterUah`,
                    `currentChargeCounterUah`,
                    `startTemperatureC`,
                    `currentTemperatureC`,
                    `maxTemperatureC`,
                    `averageTemperatureC`,
                    `chargingSource`,
                    `chargingState`,
                    `status`,
                    `sampleCount`,
                    `timeAbove85Sec`,
                    `timeAbove90Sec`,
                    `lastNotifiedTargetPercent`,
                    `gainPercent`
                ) VALUES (
                    1,
                    7000,
                    8000,
                    8000,
                    48,
                    86,
                    1500000,
                    2400000,
                    31.0,
                    33.0,
                    34.0,
                    32.5,
                    'USB',
                    'DISCHARGING',
                    'COMPLETED',
                    5,
                    420,
                    60,
                    85,
                    38
                )
                """.trimIndent(),
            )
            database.version = 3
        } finally {
            database.close()
        }
    }

    private fun createLegacyDatabaseV4(context: Context, name: String) {
        val database = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        try {
            database.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `charge_sessions` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `startedAtMs` INTEGER NOT NULL,
                    `lastSeenAtMs` INTEGER NOT NULL,
                    `endedAtMs` INTEGER,
                    `startLevelPercent` INTEGER NOT NULL,
                    `currentLevelPercent` INTEGER NOT NULL,
                    `startChargeCounterUah` INTEGER,
                    `currentChargeCounterUah` INTEGER,
                    `startTemperatureC` REAL,
                    `currentTemperatureC` REAL,
                    `maxTemperatureC` REAL,
                    `averageTemperatureC` REAL,
                    `chargingSource` TEXT NOT NULL,
                    `chargingState` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `sampleCount` INTEGER NOT NULL,
                    `timeAbove85Sec` INTEGER NOT NULL,
                    `timeAbove90Sec` INTEGER NOT NULL,
                    `lastNotifiedTargetPercent` INTEGER,
                    `gainPercent` INTEGER NOT NULL,
                    `timeAbove35Sec` INTEGER NOT NULL DEFAULT 0,
                    `timeAbove40Sec` INTEGER NOT NULL DEFAULT 0,
                    `timeAbove43Sec` INTEGER NOT NULL DEFAULT 0,
                    `timeAbove45Sec` INTEGER NOT NULL DEFAULT 0,
                    `timeAbove80Sec` INTEGER NOT NULL DEFAULT 0,
                    `timeAbove95Sec` INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            database.execSQL(
                """
                INSERT INTO `charge_sessions` (
                    `id`,
                    `startedAtMs`,
                    `lastSeenAtMs`,
                    `endedAtMs`,
                    `startLevelPercent`,
                    `currentLevelPercent`,
                    `startChargeCounterUah`,
                    `currentChargeCounterUah`,
                    `startTemperatureC`,
                    `currentTemperatureC`,
                    `maxTemperatureC`,
                    `averageTemperatureC`,
                    `chargingSource`,
                    `chargingState`,
                    `status`,
                    `sampleCount`,
                    `timeAbove85Sec`,
                    `timeAbove90Sec`,
                    `lastNotifiedTargetPercent`,
                    `gainPercent`
                ) VALUES (
                    1,
                    9000,
                    10000,
                    10000,
                    50,
                    88,
                    1600000,
                    2500000,
                    32.0,
                    34.0,
                    35.0,
                    33.5,
                    'USB',
                    'DISCHARGING',
                    'COMPLETED',
                    6,
                    480,
                    90,
                    85,
                    38
                )
                """.trimIndent(),
            )
            database.version = 4
        } finally {
            database.close()
        }
    }
}
