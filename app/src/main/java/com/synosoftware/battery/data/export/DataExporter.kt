package com.synosoftware.battery.data.export

import android.content.Context
import android.net.Uri
import com.synosoftware.battery.BuildConfig
import com.synosoftware.battery.data.preferences.UserPreferences
import com.synosoftware.battery.data.session.ChargeSessionRepository
import com.synosoftware.battery.domain.assess
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ExportFormat(
    val mimeType: String,
    /** The file name the save dialog proposes. */
    val fileName: String,
) {
    CSV("text/csv", "battery-lumen-charges.csv"),
    JSON("application/json", "battery-lumen.json"),
}

class DataExporter(
    private val context: Context,
    private val sessions: ChargeSessionRepository,
) {
    /**
     * Writes every session to [destination], a document the person picked in the system's
     * save dialog. Throws when the document cannot be written.
     */
    suspend fun write(format: ExportFormat, destination: Uri, preferences: UserPreferences) {
        withContext(Dispatchers.IO) {
            val designCapacityMah = preferences.designCapacityMah
            val exported = sessions.sessionsWithReadings().map { (session, readings) ->
                ExportedSession(
                    session = session,
                    assessment = assess(session, designCapacityMah),
                    readings = readings,
                )
            }
            val text = when (format) {
                ExportFormat.CSV -> sessionsCsv(exported)
                ExportFormat.JSON -> exportJson(
                    sessions = exported,
                    targetChargePercent = preferences.targetChargePercent,
                    designCapacityMah = designCapacityMah,
                    appVersion = BuildConfig.VERSION_NAME,
                    exportedAtMs = System.currentTimeMillis(),
                )
            }
            // The "t" empties the document first. Without it the end of a longer, older export can stay.
            val opened = try {
                context.contentResolver.openOutputStream(destination, "wt")
            } catch (refused: RuntimeException) {
                // A document provider may refuse the mode, and Android passes its exception on.
                throw IOException("The document provider refused to open the document", refused)
            }
            val document = opened ?: throw IOException("The document did not open for writing")
            document.use { it.write(text.toByteArray()) }
        }
    }
}
