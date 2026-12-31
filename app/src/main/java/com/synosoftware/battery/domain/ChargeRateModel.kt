package com.synosoftware.battery.domain

import kotlin.math.ceil

enum class TempBand {
    COOL,
    NORMAL,
    WARM,
    HOT,
    UNKNOWN,
}

fun tempBandFor(tempC: Float?): TempBand {
    return when {
        tempC == null -> TempBand.UNKNOWN
        tempC < 30f -> TempBand.COOL
        tempC < WARM_C -> TempBand.NORMAL
        tempC < HOT_C -> TempBand.WARM
        else -> TempBand.HOT
    }
}

/**
 * The parts of a charge that run at different speeds, from [fromPercent] up to [toPercent], each
 * with the time a session spent in it. Above 80%, where charging slows down, the bands follow the
 * stored exposure counters: the time in a band is the difference of two counters.
 */
enum class ChargeBand(
    val fromPercent: Int,
    val toPercent: Int,
    val seconds: (ChargeSessionMetrics) -> Long,
) {
    FROM_0(0, 80, { it.durationMs / 1000L - it.timeAbove80Sec }),
    FROM_80(80, 85, { it.timeAbove80Sec - it.timeAbove85Sec }),
    FROM_85(85, 90, { it.timeAbove85Sec - it.timeAbove90Sec }),
    FROM_90(90, 95, { it.timeAbove90Sec - it.timeAbove95Sec }),
    FROM_95(95, FULL_PERCENT, { it.timeAbove95Sec }),
}

/** What the charge rate of this device depends on. */
data class RateKey(
    val band: ChargeBand,
    val source: ChargingSource,
    val tempBand: TempBand,
)

/**
 * Median percent per minute of finished sessions for each band, charger type and temperature
 * band, so a time estimate can follow this device's own charging curve. A key with too few
 * sessions is absent.
 */
fun buildChargeRates(history: List<ChargeSessionMetrics>): Map<RateKey, Double> {
    val samples = mutableMapOf<RateKey, MutableList<Double>>()
    for (session in history) {
        if (session.status != SessionStatus.COMPLETED) continue
        val tempBand = tempBandFor(session.averageTemperatureC ?: session.maxTemperatureC)
        for (band in ChargeBand.entries) {
            val rate = chargeRateIn(band, session) ?: continue
            samples.getOrPut(RateKey(band, session.chargingSource, tempBand)) { mutableListOf() }.add(rate)
        }
    }
    return samples.filterValues { it.size >= MIN_RATE_SAMPLES }.mapValues { (_, rates) -> rates.quantile(0.5) }
}

/**
 * Percent per minute that [session] gained inside [band], or null when the session tells too
 * little about it.
 */
fun chargeRateIn(band: ChargeBand, session: ChargeSessionMetrics): Double? {
    // A sampled session does not know when the level crossed a band's edge.
    if (!session.isMonitored) return null
    val gainedPercent = minOf(session.currentLevelPercent, band.toPercent) -
        maxOf(session.startLevelPercent, band.fromPercent)
    val seconds = band.seconds(session)
    // A session that reached full keeps waiting on the charger, so its time in the top band
    // is not charging time.
    val waitedAtFull = band.toPercent == FULL_PERCENT && session.currentLevelPercent >= FULL_PERCENT
    if (gainedPercent < MIN_BAND_GAIN_PERCENT || seconds < MIN_BAND_SECONDS || waitedAtFull) return null
    return gainedPercent * 60.0 / seconds
}

/**
 * Adds up the time for each percent still to gain. The rate for a percent comes from the
 * session's own rate in that band, then from [rates], this device's history, then from the
 * session's overall rate. Null when none of them gives a rate, and while no charge flows.
 */
fun minutesToLevel(
    targetPercent: Int,
    snapshot: BatterySnapshot,
    session: ChargeSessionMetrics?,
    rates: Map<RateKey, Double>,
): Int? {
    if (!snapshot.isPluggedIn) return null
    if (snapshot.levelPercent >= targetPercent) return 0
    // A paused charge gains nothing, so no rate tells when it reaches the target.
    if (!snapshot.isCharging) return null

    val overallRate = session
        ?.takeIf { it.gainPercent >= 5 && it.durationMinutes >= 5.0 }
        ?.let { it.gainPercent / it.durationMinutes }
    // The history sorts each session by its average temperature, so that average also finds the
    // like sessions while the phone gives no temperature.
    val tempBand = tempBandFor(snapshot.plausibleTemperatureC ?: session?.averageTemperatureC)

    var minutes = 0.0
    for (levelPercent in snapshot.levelPercent until targetPercent) {
        val band = ChargeBand.entries.last { levelPercent >= it.fromPercent }
        val rate = session?.let { chargeRateIn(band, it) }
            ?: rates[RateKey(band, snapshot.chargingSource, tempBand)]
            ?: overallRate
            ?: return null
        minutes += 1.0 / rate
    }

    return ceil(minutes).toInt().coerceAtLeast(1)
}

private const val MIN_RATE_SAMPLES = 3
private const val MIN_BAND_GAIN_PERCENT = 2
private const val MIN_BAND_SECONDS = 60L
