package com.synosoftware.battery.data.session

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `charge_sessions_new` (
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
        db.execSQL(
            """
            INSERT INTO `charge_sessions_new` (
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
            )
            SELECT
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
            FROM `charge_sessions`
            """.trimIndent(),
        )
        db.execSQL("DROP TABLE `charge_sessions`")
        db.execSQL("ALTER TABLE `charge_sessions_new` RENAME TO `charge_sessions`")
        db.execSQL(
            """
            INSERT OR REPLACE INTO `sqlite_sequence` (`name`, `seq`)
            SELECT 'charge_sessions', IFNULL(MAX(`id`), 0)
            FROM `charge_sessions`
            """.trimIndent(),
        )
    }
}

internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `startChargeCounterUah` INTEGER")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `currentChargeCounterUah` INTEGER")
    }
}

internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove35Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove40Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove43Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove45Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove80Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeAbove95Sec` INTEGER NOT NULL DEFAULT 0")
    }
}

internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeHotAndAbove85Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeVeryHotAndAbove90Sec` INTEGER NOT NULL DEFAULT 0")
    }
}

internal val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // A longest gap of 0 marks the sessions recorded before as monitored: the app
        // recorded them with its screen open, reading by reading.
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `longestGapSec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `followsMissedCharge` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `charge_samples` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionId` INTEGER NOT NULL,
                `timeMs` INTEGER NOT NULL,
                `levelPercent` INTEGER NOT NULL,
                `chargeCounterUah` INTEGER,
                `temperatureC` REAL,
                `currentUa` INTEGER,
                `voltageMv` INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_charge_samples_sessionId_timeMs` " +
                "ON `charge_samples` (`sessionId`, `timeMs`)",
        )
    }
}

internal val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `timeWarmAndAbove90Sec` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `alarmAtMs` INTEGER")
        db.execSQL("ALTER TABLE `charge_sessions` ADD COLUMN `alarmRang` INTEGER")
    }
}

internal val MIGRATIONS =
    arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
