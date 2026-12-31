package com.synosoftware.battery.data.export

import com.synosoftware.battery.data.session.ChargeSampleEntity
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.EvidenceGrade
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.isMonitored
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/** One session as the export writes it: the stored values and what the app worked out from them. */
class ExportedSession(
    val session: ChargeSessionMetrics,
    val assessment: SessionAssessment,
    val readings: List<ChargeSampleEntity>,
)

/** The format of the export. Raise it when a column changes its name or its meaning. */
const val EXPORT_SCHEMA_VERSION = 2

private class Column(
    val name: String,
    val value: (ExportedSession) -> Any?,
)

/**
 * The session columns of both export formats, so a value has one name in the CSV and in the
 * JSON. Each worked-out value stands beside the evidence grade the app shows for it.
 */
private val SESSION_COLUMNS = listOf(
    Column("session_id") { it.session.id },
    Column("started_at") { utc(it.session.startedAtMs) },
    Column("last_seen_at") { utc(it.session.lastSeenAtMs) },
    Column("status") { it.session.status },
    Column("quality") {
        when (it.assessment) {
            SessionAssessment.Running -> "RUNNING"
            is SessionAssessment.Useful -> "USEFUL"
            is SessionAssessment.Weak -> "WEAK"
            SessionAssessment.Incomplete -> "INCOMPLETE"
        }
    },
    Column("quality_evidence") { EvidenceGrade.INFERRED },
    Column("recording") { if (it.session.isMonitored) "MONITORED" else "SAMPLED" },
    Column("follows_missed_charge") { it.session.followsMissedCharge },
    Column("charger") { it.session.chargingSource },
    Column("reading_count") { it.session.sampleCount },
    Column("longest_gap_seconds") { it.session.longestGapSec },
    Column("start_level_percent") { it.session.startLevelPercent },
    Column("end_level_percent") { it.session.currentLevelPercent },
    Column("start_charge_counter_uah") { it.session.startChargeCounterUah },
    Column("end_charge_counter_uah") { it.session.currentChargeCounterUah },
    Column("gauge_capacity_mah") { (it.assessment as? SessionAssessment.Useful)?.capacityMah },
    Column("gauge_capacity_evidence") { EvidenceGrade.ESTIMATED },
    Column("max_temperature_c") { it.session.maxTemperatureC },
    Column("average_temperature_c") { it.session.averageTemperatureC },
    Column("seconds_at_35c_or_more") { it.session.timeAbove35Sec },
    Column("seconds_at_40c_or_more") { it.session.timeAbove40Sec },
    Column("seconds_at_43c_or_more") { it.session.timeAbove43Sec },
    Column("seconds_at_45c_or_more") { it.session.timeAbove45Sec },
    Column("seconds_at_80_percent_or_more") { it.session.timeAbove80Sec },
    Column("seconds_at_85_percent_or_more") { it.session.timeAbove85Sec },
    Column("seconds_at_90_percent_or_more") { it.session.timeAbove90Sec },
    Column("seconds_at_95_percent_or_more") { it.session.timeAbove95Sec },
    Column("seconds_at_35c_and_90_percent_or_more") { it.session.timeWarmAndAbove90Sec },
    Column("seconds_at_40c_and_85_percent_or_more") { it.session.timeHotAndAbove85Sec },
    Column("seconds_at_43c_and_90_percent_or_more") { it.session.timeVeryHotAndAbove90Sec },
    Column("alarm_target_percent") { it.session.alarm?.targetPercent },
    Column("alarm_at") { row -> row.session.alarm?.let { utc(it.timeMs) } },
    Column("alarm_rang") { it.session.alarm?.rang },
    Column("seconds_exposure_evidence") {
        if (it.session.isMonitored) EvidenceGrade.MEASURED else EvidenceGrade.ESTIMATED
    },
)

/** The sessions as CSV, one row each. No value holds a comma, so none is quoted. */
fun sessionsCsv(sessions: List<ExportedSession>): String = buildString {
    appendLine(SESSION_COLUMNS.joinToString(",") { it.name })
    for (session in sessions) {
        appendLine(SESSION_COLUMNS.joinToString(",") { it.value(session)?.toString().orEmpty() })
    }
}

/** The sessions with their readings as JSON, and the settings that the figures depend on. */
fun exportJson(
    sessions: List<ExportedSession>,
    targetChargePercent: Int,
    designCapacityMah: Int?,
    appVersion: String,
    exportedAtMs: Long,
): String {
    val root = buildJsonObject {
        put("schema_version", json(EXPORT_SCHEMA_VERSION))
        // The rules that worked out quality and capacity change with the app version.
        put("model_version", json(appVersion))
        put("exported_at", json(utc(exportedAtMs)))
        put(
            "settings",
            buildJsonObject {
                put("target_charge_percent", json(targetChargePercent))
                put("design_capacity_mah", json(designCapacityMah))
            },
        )
        put(
            "sessions",
            buildJsonArray {
                for (session in sessions) {
                    add(
                        buildJsonObject {
                            for (column in SESSION_COLUMNS) put(column.name, json(column.value(session)))
                            put("readings", buildJsonArray { session.readings.forEach { add(it.toJson()) } })
                        },
                    )
                }
            },
        )
    }
    return PRETTY.encodeToString(JsonElement.serializer(), root)
}

private fun ChargeSampleEntity.toJson(): JsonElement = buildJsonObject {
    put("time", json(utc(timeMs)))
    put("level_percent", json(levelPercent))
    put("charge_counter_uah", json(chargeCounterUah))
    put("temperature_c", json(temperatureC))
    put("current_ua", json(currentUa))
    put("voltage_mv", json(voltageMv))
}

private fun json(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Number -> JsonPrimitive(value)
    is Boolean -> JsonPrimitive(value)
    else -> JsonPrimitive(value.toString())
}

private fun utc(timeMs: Long): String = Instant.ofEpochMilli(timeMs).toString()

private val PRETTY = Json { prettyPrint = true }
