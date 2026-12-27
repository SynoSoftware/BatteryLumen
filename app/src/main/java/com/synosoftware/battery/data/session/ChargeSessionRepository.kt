package com.synosoftware.battery.data.session

import androidx.room.withTransaction
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.HeatWarning
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The readings of a session go after this time. The session itself stays. */
const val SAMPLE_KEEP_DAYS = 90

/** What the person should hear about one stored reading. */
class ReadingNews(
    /** The session that passed the target with this reading, or null. */
    val alarmSessionId: Long?,
    val heatWarning: HeatWarning?,
)

class ChargeSessionRepository(
    private val database: BatteryDatabase,
    private val dao: ChargeSessionDao,
) {
    /**
     * Finished sessions, newest first. Each battery reading rewrites the active session, and the
     * table then reports a change, so this flow drops the reports that left every finished
     * session as it was.
     */
    fun observeFinishedSessions(): Flow<List<ChargeSessionMetrics>> {
        return dao.observeFinishedSessions()
            .distinctUntilChanged()
            .map { sessions -> sessions.map(ChargeSessionEntity::toMetrics) }
    }

    fun observeActiveSession(): Flow<ChargeSessionMetrics?> {
        return dao.observeActiveSession().map { it?.toMetrics() }
    }

    /** The readings kept for one session, oldest first. */
    fun observeReadings(sessionId: Long): Flow<List<ChargeReading>> {
        return dao.observeSamples(sessionId)
            .distinctUntilChanged()
            .map { samples -> samples.map(ChargeSampleEntity::toReading) }
    }

    /** Every session, newest first, each with the readings kept for it. */
    suspend fun sessionsWithReadings(): List<Pair<ChargeSessionMetrics, List<ChargeSampleEntity>>> {
        return database.withTransaction {
            val readings = dao.allSamples().groupBy { it.sessionId }
            dao.allSessions().map { session -> session.toMetrics() to readings[session.id].orEmpty() }
        }
    }

    suspend fun countSessions(): Int = dao.countSessions()

    /** Replaces every stored session with a year of made-up ones. */
    suspend fun seedDebugSessions() = database.withTransaction {
        dao.deleteAllSamples()
        dao.deleteAll()
        val nowMs = System.currentTimeMillis()
        val sessions = buildDebugSessions(nowMs)
        dao.insertAll(sessions)
        dao.insertSamples(sessions.filter { it.startedAtMs >= nowMs - SAMPLE_KEEP_MS }.flatMap(::debugSamples))
    }

    /** Stores one battery reading in the charging session it belongs to, by the rules of [applyReading]. */
    suspend fun recordSnapshot(
        snapshot: BatterySnapshot,
        targetPercent: Int,
    ): ReadingNews = database.withTransaction {
        val stored = dao.getActiveSession()
        val effect = applyReading(
            active = stored,
            lastEndLevelPercent = if (stored == null) dao.lastEndLevel() else null,
            snapshot = snapshot,
            targetPercent = targetPercent,
        )

        effect.ended?.let { dao.update(it) }
        val activeId = effect.active?.let { session ->
            val sessionId = if (session.id == 0L) start(session) else session.id.also { dao.update(session) }
            if (storesSample(dao.latestSample(sessionId), snapshot)) {
                dao.insert(snapshot.toSample(sessionId))
            }
            sessionId
        }
        ReadingNews(alarmSessionId = activeId.takeIf { effect.alarmDue }, heatWarning = effect.heatWarning)
    }

    suspend fun saveAlarm(sessionId: Long, timeMs: Long, rang: Boolean) = dao.saveAlarm(sessionId, timeMs, rang)

    /** A new session is rare, so it is the moment old readings are cleared out. */
    private suspend fun start(session: ChargeSessionEntity): Long {
        dao.deleteSamplesBefore(session.startedAtMs - SAMPLE_KEEP_MS)
        return dao.insert(session)
    }

    private companion object {
        const val SAMPLE_KEEP_MS = SAMPLE_KEEP_DAYS * 24 * 60 * 60_000L
    }
}
