package com.synosoftware.battery.data.session

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [ChargeSessionEntity::class, ChargeSampleEntity::class],
    version = 7,
    exportSchema = true,
)
@TypeConverters(SessionConverters::class)
abstract class BatteryDatabase : RoomDatabase() {
    abstract fun chargeSessionDao(): ChargeSessionDao
}
