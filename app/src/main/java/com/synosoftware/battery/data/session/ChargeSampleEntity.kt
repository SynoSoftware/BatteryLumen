package com.synosoftware.battery.data.session

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One battery reading of a session, kept so the course of a charge can be shown and exported. */
@Entity(
    tableName = "charge_samples",
    indices = [Index("sessionId", "timeMs")],
)
data class ChargeSampleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val timeMs: Long,
    val levelPercent: Int,
    val chargeCounterUah: Int?,
    val temperatureC: Float?,
    val currentUa: Int?,
    val voltageMv: Int?,
)
