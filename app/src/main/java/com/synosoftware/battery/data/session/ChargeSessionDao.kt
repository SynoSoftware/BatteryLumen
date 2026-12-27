package com.synosoftware.battery.data.session

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChargeSessionDao {
    @Query("SELECT * FROM charge_sessions WHERE status != 'ACTIVE' ORDER BY startedAtMs DESC")
    fun observeFinishedSessions(): Flow<List<ChargeSessionEntity>>

    @Query("SELECT * FROM charge_sessions WHERE status = 'ACTIVE' ORDER BY startedAtMs DESC LIMIT 1")
    fun observeActiveSession(): Flow<ChargeSessionEntity?>

    @Query("SELECT * FROM charge_sessions WHERE status = 'ACTIVE' ORDER BY startedAtMs DESC LIMIT 1")
    suspend fun getActiveSession(): ChargeSessionEntity?

    @Query("SELECT * FROM charge_sessions ORDER BY startedAtMs DESC")
    suspend fun allSessions(): List<ChargeSessionEntity>

    @Query("SELECT COUNT(*) FROM charge_sessions")
    suspend fun countSessions(): Int

    @Query("SELECT * FROM charge_samples ORDER BY sessionId, timeMs")
    suspend fun allSamples(): List<ChargeSampleEntity>

    @Query("SELECT * FROM charge_samples WHERE sessionId = :sessionId ORDER BY timeMs")
    fun observeSamples(sessionId: Long): Flow<List<ChargeSampleEntity>>

    /** The level at which the latest finished session ended. */
    @Query("SELECT currentLevelPercent FROM charge_sessions WHERE status != 'ACTIVE' ORDER BY lastSeenAtMs DESC LIMIT 1")
    suspend fun lastEndLevel(): Int?

    @Query("SELECT * FROM charge_samples WHERE sessionId = :sessionId ORDER BY timeMs DESC LIMIT 1")
    suspend fun latestSample(sessionId: Long): ChargeSampleEntity?

    @Insert
    suspend fun insert(sample: ChargeSampleEntity)

    @Query("DELETE FROM charge_samples WHERE timeMs < :timeMs")
    suspend fun deleteSamplesBefore(timeMs: Long)

    @Query("DELETE FROM charge_samples")
    suspend fun deleteAllSamples()

    @Query("DELETE FROM charge_sessions")
    suspend fun deleteAll()

    @Insert
    suspend fun insert(session: ChargeSessionEntity): Long

    @Insert
    suspend fun insertAll(sessions: List<ChargeSessionEntity>)

    @Insert
    suspend fun insertSamples(samples: List<ChargeSampleEntity>)

    @Query("UPDATE charge_sessions SET alarmAtMs = :timeMs, alarmRang = :rang WHERE id = :sessionId")
    suspend fun saveAlarm(sessionId: Long, timeMs: Long, rang: Boolean)

    @Update
    suspend fun update(session: ChargeSessionEntity)
}
