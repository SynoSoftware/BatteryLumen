package com.synosoftware.battery.domain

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

data class SocBand(
    val fromInclusive: Int,
    val toExclusive: Int,
)

data class ChargeRateBucket(
    val band: SocBand,
    val plugType: ChargingSource,
    val tempBand: TempBand,
    val medianPctPerMinute: Double,
    val sampleCount: Int,
)

const val MIN_BUCKET_SAMPLE_COUNT = 3

private class BandClock(
    val band: SocBand,
    val seconds: (ChargeSessionMetrics) -> Long,
)

/**
 * The charge bands, each with the time a session spent in it. Above 80%, where charging slows
 * down, the bands follow the stored exposure counters: the time in a band is the difference of
 * two counters.
 */
private val BAND_CLOCKS = listOf(
    BandClock(SocBand(0, 80)) { it.durationMs / 1000L - it.timeAbove80Sec },
    BandClock(SocBand(80, 85)) { it.timeAbove80Sec - it.timeAbove85Sec },
    BandClock(SocBand(85, 90)) { it.timeAbove85Sec - it.timeAbove90Sec },
    BandClock(SocBand(90, 95)) { it.timeAbove90Sec - it.timeAbove95Sec },
    BandClock(SocBand(95, FULL_PERCENT)) { it.timeAbove95Sec },
)

/**
 * Percent per minute that [session] gained inside the band that holds [levelPercent], or null
 * when the session tells too little about that band.
 */
fun chargeRateAt(session: ChargeSessionMetrics, levelPercent: Int): Double? {
    val clock = BAND_CLOCKS.firstOrNull { levelPercent in it.band } ?: return null
    return bandRate(session, clock)
}

fun List<ChargeRateBucket>.rateAt(levelPercent: Int, plugType: ChargingSource, tempBand: TempBand): Double? {
    return firstOrNull { levelPercent in it.band && it.plugType == plugType && it.tempBand == tempBand }
        ?.medianPctPerMinute
}

/**
 * Median charge rate of finished sessions for each band, charger type and temperature band, so
 * a time estimate can follow this device's own charging curve.
 */
fun buildChargeRateBuckets(history: List<ChargeSessionMetrics>): List<ChargeRateBucket> {
    val rates = mutableMapOf<BucketKey, MutableList<Double>>()
    for (session in history) {
        if (session.status != SessionStatus.COMPLETED) continue
        val tempBand = tempBandFor(session.averageTemperatureC ?: session.maxTemperatureC)
        for (clock in BAND_CLOCKS) {
            val rate = bandRate(session, clock) ?: continue
            rates.getOrPut(BucketKey(clock.band, session.chargingSource, tempBand)) { mutableListOf() }.add(rate)
        }
    }

    return rates.mapNotNull { (key, samples) ->
        if (samples.size < MIN_BUCKET_SAMPLE_COUNT) return@mapNotNull null
        ChargeRateBucket(
            band = key.band,
            plugType = key.plugType,
            tempBand = key.tempBand,
            medianPctPerMinute = samples.sorted()[samples.size / 2],
            sampleCount = samples.size,
        )
    }
}

private data class BucketKey(
    val band: SocBand,
    val plugType: ChargingSource,
    val tempBand: TempBand,
)

private operator fun SocBand.contains(levelPercent: Int): Boolean {
    return levelPercent in fromInclusive until toExclusive
}

private fun bandRate(session: ChargeSessionMetrics, clock: BandClock): Double? {
    // A sampled session does not know when the level crossed a band's edge.
    if (!session.isMonitored) return null
    val band = clock.band
    val gainedPercent = minOf(session.currentLevelPercent, band.toExclusive) -
        maxOf(session.startLevelPercent, band.fromInclusive)
    val seconds = clock.seconds(session)
    // A session that reached full keeps waiting on the charger, so its time in the top band
    // is not charging time.
    val waitedAtFull = band.toExclusive == FULL_PERCENT && session.currentLevelPercent >= FULL_PERCENT
    if (gainedPercent < MIN_BAND_GAIN_PERCENT || seconds < MIN_BAND_SECONDS || waitedAtFull) return null
    return gainedPercent * 60.0 / seconds
}

private const val MIN_BAND_GAIN_PERCENT = 2
private const val MIN_BAND_SECONDS = 60L
