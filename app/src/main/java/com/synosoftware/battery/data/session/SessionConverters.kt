package com.synosoftware.battery.data.session

import androidx.room.TypeConverter
import com.synosoftware.battery.data.toEnumOr
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.SessionStatus

/** Stores each enum by name, and reads a name this version does not know as its fallback value. */
class SessionConverters {
    @TypeConverter
    fun toSource(name: String): ChargingSource = name.toEnumOr(ChargingSource.UNKNOWN)

    @TypeConverter
    fun fromSource(source: ChargingSource): String = source.name

    @TypeConverter
    fun toState(name: String): ChargingState = name.toEnumOr(ChargingState.UNKNOWN)

    @TypeConverter
    fun fromState(state: ChargingState): String = state.name

    @TypeConverter
    fun toStatus(name: String): SessionStatus = name.toEnumOr(SessionStatus.INCOMPLETE)

    @TypeConverter
    fun fromStatus(status: SessionStatus): String = status.name
}
