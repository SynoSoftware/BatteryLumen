package com.synosoftware.battery.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.session.SAMPLE_KEEP_DAYS
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.chargeCourse
import com.synosoftware.battery.domain.isMonitored
import com.synosoftware.battery.domain.summarize
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TR
import com.synosoftware.battery.i18n.UiText
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.chargerText
import com.synosoftware.battery.i18n.durationText
import com.synosoftware.battery.i18n.exposureText
import com.synosoftware.battery.i18n.healthUseText
import com.synosoftware.battery.i18n.rememberTimeTexts
import com.synosoftware.battery.i18n.temperatureLimitText
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.components.ActionLine
import com.synosoftware.battery.ui.components.AnswerTitle
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.ChargeCurves
import com.synosoftware.battery.ui.components.ChargeSpan
import com.synosoftware.battery.ui.components.ChargingSummaryLine
import com.synosoftware.battery.ui.components.FactRow
import com.synosoftware.battery.ui.components.QuietLine
import com.synosoftware.battery.ui.model.SessionRow
import java.time.LocalDate
import kotlin.math.roundToInt

/** One charge. [readings] is null until they are loaded, and empty when none are kept. */
@Composable
fun ChargeScreen(
    charge: SessionRow,
    readings: List<ChargeReading>?,
    today: LocalDate,
    unit: TemperatureUnit,
    contentPadding: PaddingValues,
) {
    val session = charge.session
    val times = rememberTimeTexts(today)
    val day = times.day(times.date(session.lastSeenAtMs))
    val isRunning = session.status == SessionStatus.ACTIVE

    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState()),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            AnswerTitle(
                text = T(R.string.charge_from_to, session.startLevelPercent, session.currentLevelPercent),
                warns = false,
                style = MaterialTheme.typography.displaySmall,
            )
            ActionLine(
                if (isRunning) {
                    T(R.string.charge_day_since, day, times.time(session.startedAtMs))
                } else {
                    "$day ${times.range(session.startedAtMs, session.lastSeenAtMs)}"
                },
            )
            val duration = durationText((session.lastSeenAtMs - session.startedAtMs) / 1000)
            QuietLine(T(R.string.charge_duration_on, duration.asString(), chargerText(session.chargingSource).asString()))
            Spacer(Modifier.height(8.dp))
            ChargingSummaryLine(summarize(listOf(session)), unit)

            if (readings != null && readings.isNotEmpty()) {
                val course = remember(session, readings) { chargeCourse(session, readings) }
                ChargeCurves(course, times, unit)
            } else if (readings != null) {
                ChargeSpan(session)
                val isOld = times.date(session.lastSeenAtMs) <= today.minusDays(SAMPLE_KEEP_DAYS.toLong())
                Spacer(Modifier.height(8.dp))
                QuietLine(if (isOld) T(R.string.charge_charts_kept, SAMPLE_KEEP_DAYS) else T(R.string.charge_charts_missing))
            }
        }
        AppCard(Modifier.padding(start = 16.dp, top = 24.dp, end = 16.dp, bottom = 20.dp)) {
            ChargeFacts(charge, showsHottest = readings?.isEmpty() == true, unit)
        }
    }
}

@Composable
private fun ChargeFacts(charge: SessionRow, showsHottest: Boolean, unit: TemperatureUnit) {
    val session = charge.session
    if (showsHottest && session.maxTemperatureC != null) {
        FactRow(T(R.string.charge_hottest), temperatureText(session.maxTemperatureC, unit).asString())
    }
    if (session.averageTemperatureC != null) {
        FactRow(T(R.string.charge_average), temperatureText(session.averageTemperatureC, unit).asString())
    }
    if (session.timeAbove40Sec >= MIN_SHOWN_SEC) {
        FactRow(
            label = T(R.string.charge_time_hot, temperatureLimitText(HOT_C, unit).asString()),
            value = exposureText(session.timeAbove40Sec, !session.isMonitored).asString(),
        )
    }
    if (session.timeAbove85Sec >= MIN_SHOWN_SEC) {
        FactRow(T(R.string.charge_time_above_85), exposureText(session.timeAbove85Sec, !session.isMonitored).asString())
    }
    FactRow(T(R.string.charge_readings), readingsText(session).asString())
    if (charge.assessment is SessionAssessment.Useful) {
        FactRow(T(R.string.fact_capacity), T(R.string.value_mah, charge.assessment.capacityMah.roundToInt()))
    }
    FactRow(T(R.string.charge_use), healthUseText(charge.assessment, unit).asString())
}

/** The texts count whole minutes, so a shorter time would show as zero. */
private const val MIN_SHOWN_SEC = 60L

private fun readingsText(session: ChargeSessionMetrics): UiText = when {
    session.sampleCount < 2 -> TR(R.string.value_count, session.sampleCount)
    session.isMonitored -> TR(R.string.charge_readings_close, session.sampleCount)
    else -> TR(R.string.charge_readings_apart, session.sampleCount, durationText(session.longestGapSec))
}
