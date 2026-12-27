package com.synosoftware.battery.data.session

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus

@Entity(tableName = "charge_sessions")
data class ChargeSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startedAtMs: Long,
    val lastSeenAtMs: Long,
    val endedAtMs: Long? = null,
    val startLevelPercent: Int,
    val currentLevelPercent: Int,
    val startChargeCounterUah: Int? = null,
    val currentChargeCounterUah: Int? = null,
    val startTemperatureC: Float? = null,
    val currentTemperatureC: Float? = null,
    val maxTemperatureC: Float? = null,
    val averageTemperatureC: Float? = null,
    val chargingSource: ChargingSource,
    val chargingState: ChargingState,
    val status: SessionStatus,
    val sampleCount: Int,
    val timeAbove85Sec: Long,
    val timeAbove90Sec: Long,
    val lastNotifiedTargetPercent: Int? = null,
    val gainPercent: Int,
    val timeAbove35Sec: Long = 0L,
    val timeAbove40Sec: Long = 0L,
    val timeAbove43Sec: Long = 0L,
    val timeAbove45Sec: Long = 0L,
    val timeAbove80Sec: Long = 0L,
    val timeAbove95Sec: Long = 0L,
    val timeHotAndAbove85Sec: Long = 0L,
    val timeVeryHotAndAbove90Sec: Long = 0L,
    val longestGapSec: Long = 0L,
    val followsMissedCharge: Boolean = false,
    val timeWarmAndAbove90Sec: Long = 0L,
    /** When the alarm for [lastNotifiedTargetPercent] was due, and whether it rang. */
    val alarmAtMs: Long? = null,
    val alarmRang: Boolean? = null,
)
