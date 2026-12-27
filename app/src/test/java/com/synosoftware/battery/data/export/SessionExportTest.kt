package com.synosoftware.battery.data.export

import com.synosoftware.battery.data.session.ChargeSampleEntity
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.ChargingSource
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.SessionStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionExportTest {
    private val exported = ExportedSession(
        session = ChargeSessionMetrics(
            id = 7L,
            startedAtMs = 0L,
            lastSeenAtMs = 40 * 60_000L,
            startLevelPercent = 30,
            currentLevelPercent = 80,
            startChargeCounterUah = 1_200_000,
            currentChargeCounterUah = 3_200_000,
            maxTemperatureC = 36f,
            averageTemperatureC = 33.5f,
            sampleCount = 40,
            chargingSource = ChargingSource.AC,
            status = SessionStatus.COMPLETED,
            longestGapSec = 15 * 60L,
        ),
        assessment = SessionAssessment.Useful(capacityMah = 4000.0),
        readings = listOf(
            ChargeSampleEntity(
                sessionId = 7L,
                timeMs = 0L,
                levelPercent = 30,
                chargeCounterUah = 1_200_000,
                temperatureC = 31f,
                currentUa = null,
                voltageMv = 3900,
            ),
        ),
    )

    @Test
    fun csvHasOneRowPerSessionUnderTheColumnNames() {
        val lines = sessionsCsv(listOf(exported)).trim().lines()
        val row = lines[0].split(",").zip(lines[1].split(",")).toMap()

        assertEquals(2, lines.size)
        assertEquals("7", row["session_id"])
        assertEquals("1970-01-01T00:40:00Z", row["last_seen_at"])
        assertEquals("80", row["end_level_percent"])
        assertEquals("4000.0", row["gauge_capacity_mah"])
        assertEquals("ESTIMATED", row["gauge_capacity_evidence"])
        assertEquals("SAMPLED", row["recording"])
        assertEquals("ESTIMATED", row["seconds_exposure_evidence"])
    }

    @Test
    fun jsonCarriesSettingsSessionsAndReadings() {
        val text = exportJson(
            sessions = listOf(exported),
            targetChargePercent = 85,
            designCapacityMah = null,
            appVersion = "0.1.0",
            exportedAtMs = 0L,
        )

        val root = Json.parseToJsonElement(text).jsonObject
        val session = root.getValue("sessions").jsonArray.single().jsonObject
        assertEquals(EXPORT_SCHEMA_VERSION, root.getValue("schema_version").jsonPrimitive.int)
        assertEquals(85, root.getValue("settings").jsonObject.getValue("target_charge_percent").jsonPrimitive.int)
        assertEquals(7, session.getValue("session_id").jsonPrimitive.int)
        assertEquals("USEFUL", session.getValue("quality").jsonPrimitive.content)
        assertEquals(30, session.getValue("readings").jsonArray.single().jsonObject.getValue("level_percent").jsonPrimitive.int)
    }
}
