package com.synosoftware.battery.i18n

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.synosoftware.battery.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun durationText(seconds: Long): UiText {
    val totalMinutes = (seconds / 60L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours == 0L -> TR(R.string.value_duration_minutes, minutes)
        minutes == 0L -> TR(R.string.value_duration_hours, hours)
        else -> TR(R.string.value_duration_hours_minutes, hours, minutes)
    }
}

/** A time near full or hot. It says "about" when a sampled session is part of it. */
fun exposureText(seconds: Long, isApproximate: Boolean): UiText {
    val duration = durationText(seconds)
    return if (isApproximate) TR(R.string.value_about, duration) else duration
}

/** The days and times of the interface, in the language and the time zone they are shown in. */
class TimeTexts(private val context: Context, private val today: LocalDate) {
    private val locale = context.appLocale
    private val zone = ZoneId.systemDefault()
    private val clock = DateTimeFormatter.ofPattern("HH:mm", locale)
    private val weekday = DateTimeFormatter.ofPattern("EEE", locale)
    private val dayOfThisYear = formatter("EEEdMMM")
    private val dayOfOtherYear = formatter("EEEdMMMy")
    private val dayAlone = formatter("dMMM")

    private fun formatter(skeleton: String): DateTimeFormatter {
        return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
    }

    private fun at(timeMs: Long) = Instant.ofEpochMilli(timeMs).atZone(zone)

    fun time(timeMs: Long): String = clock.format(at(timeMs))

    fun date(timeMs: Long): LocalDate = at(timeMs).toLocalDate()

    /** "Today", "Yesterday" or the date, with its year when that is not this year. */
    fun day(date: LocalDate): String = when {
        date == today -> context.T(R.string.day_today)
        date == today.minusDays(1) -> context.T(R.string.day_yesterday)
        date.year == today.year -> dayOfThisYear.format(date)
        else -> dayOfOtherYear.format(date)
    }

    /** A date below a graph, such as "22 Dec". */
    fun shortDay(timeMs: Long): String = dayAlone.format(at(timeMs))

    /** "07:10–08:25", with the weekday in front when the start lies on an earlier day. */
    fun range(startMs: Long, endMs: Long): String {
        val start = if (date(startMs) == date(endMs)) time(startMs) else "${weekday.format(at(startMs))} ${time(startMs)}"
        return "$start–${time(endMs)}"
    }
}

@Composable
fun rememberTimeTexts(today: LocalDate): TimeTexts {
    val context = LocalContext.current
    return remember(context, today) { TimeTexts(context, today) }
}
