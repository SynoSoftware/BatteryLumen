package com.synosoftware.battery.domain

import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** How the gauge capacity changed over the useful sessions. */
sealed interface CapacityTrend {
    data object MoreSessionsNeeded : CapacityTrend

    /** There are enough sessions, and too few of them ran under like conditions. */
    data object TooFewAlike : CapacityTrend

    /** [sessionCount] is the number of like sessions, here and below. */
    data class Noisy(val sessionCount: Int) : CapacityTrend

    data class Stable(val days: Int, val sessionCount: Int) : CapacityTrend

    /** The fall between the oldest and the newest like sessions, which lie [days] apart. */
    data class Lower(
        val percent: Int,
        val percentRange: IntRange,
        val days: Int,
        val sessionCount: Int,
    ) : CapacityTrend
}

/**
 * Compares the oldest sessions with the newest. Two halves would show only half of a steady
 * fall, because their middles lie half the time apart. Only sessions like the recent ones
 * count, because a gauge reports less capacity in the cold: summer against winter would show
 * a fall that is none. [points] must be oldest first.
 */
fun capacityTrend(points: List<CapacityPoint>): CapacityTrend {
    if (!points.canShowTrend()) return CapacityTrend.MoreSessionsNeeded

    val recent = points.takeLast(points.size / 2)
    val recentTemperatureC = recent.mapNotNull { it.averageTemperatureC }.takeIf { it.isNotEmpty() }?.quantile(0.5)
    val recentLevelPercent = recent.map { it.middleLevelPercent }.quantile(0.5)
    val alike = points.filter { it.isAlike(recentTemperatureC, recentLevelPercent) }
    if (!alike.canShowTrend()) return CapacityTrend.TooFewAlike

    val endSize = maxOf(MIN_END_SESSIONS, alike.size / 10).coerceAtMost(alike.size / 2)
    val oldest = alike.take(endSize)
    val newest = alike.takeLast(endSize)
    val older = oldest.map { it.estimatedFullCapacityMah }
    val newer = newest.map { it.estimatedFullCapacityMah }
    if (maxOf(older.spreadRatio(), newer.spreadRatio()) > MAX_SPREAD_RATIO) return CapacityTrend.Noisy(alike.size)

    // One figure for the fall and its range: how far each quartile and the median moved.
    val falls = listOf(0.25, 0.5, 0.75).map { part -> 100 * (1 - newer.quantile(part) / older.quantile(part)) }
    val fallPercent = falls[1]
    return if (fallPercent >= MIN_FALL_PERCENT && falls.all { it > 0 }) {
        CapacityTrend.Lower(
            percent = fallPercent.roundToInt(),
            percentRange = falls.min().roundToInt()..falls.max().roundToInt(),
            days = daysBetween(oldest.middleTimeMs(), newest.middleTimeMs()),
            sessionCount = alike.size,
        )
    } else {
        CapacityTrend.Stable(alike.days(), alike.size)
    }
}

/** The capacity at each session as the median of it and up to four before it, which leaves out single jumps. */
fun smoothedCapacityMah(points: List<CapacityPoint>): List<Double> = points.indices.map { index ->
    points.subList((index - 4).coerceAtLeast(0), index + 1).map { it.estimatedFullCapacityMah }.quantile(0.5)
}

private fun CapacityPoint.isAlike(temperatureC: Float?, levelPercent: Int): Boolean {
    // A session without a temperature compares only with others that have none.
    val temperatureFits = when {
        temperatureC == null || averageTemperatureC == null -> temperatureC == averageTemperatureC
        else -> abs(averageTemperatureC - temperatureC) <= ALIKE_C
    }
    return temperatureFits && abs(middleLevelPercent - levelPercent) <= ALIKE_LEVEL_PERCENT
}

private fun List<CapacityPoint>.canShowTrend(): Boolean = size >= MIN_TREND_SESSIONS && days() >= MIN_TREND_DAYS

private fun List<CapacityPoint>.days(): Int {
    return daysBetween(first().timestampMs, last().timestampMs)
}

private fun daysBetween(fromMs: Long, toMs: Long): Int = TimeUnit.MILLISECONDS.toDays(toMs - fromMs).toInt()

private fun List<CapacityPoint>.middleTimeMs(): Long = (first().timestampMs + last().timestampMs) / 2

private fun List<Double>.spreadRatio(): Double = (quantile(0.75) - quantile(0.25)) / quantile(0.5)

/** The value below which [part] of the list lies. The list must not be empty. */
internal fun <T : Comparable<T>> List<T>.quantile(part: Double): T {
    return sorted()[(size * part).toInt().coerceAtMost(lastIndex)]
}

const val MIN_TREND_SESSIONS = 6
const val MIN_TREND_DAYS = 60
private const val MIN_END_SESSIONS = 5
private const val MIN_FALL_PERCENT = 4
private const val MAX_SPREAD_RATIO = 0.10
private const val ALIKE_C = 5f
private const val ALIKE_LEVEL_PERCENT = 15
