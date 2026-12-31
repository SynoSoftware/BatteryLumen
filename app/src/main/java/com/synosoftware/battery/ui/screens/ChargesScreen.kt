package com.synosoftware.battery.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text as AppText
import com.synosoftware.battery.R
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.domain.ChargingState
import com.synosoftware.battery.domain.HOT_C
import com.synosoftware.battery.domain.SessionAssessment
import com.synosoftware.battery.domain.SessionStatus
import com.synosoftware.battery.domain.plausibleTemperatureC
import com.synosoftware.battery.i18n.Localized
import com.synosoftware.battery.i18n.T
import com.synosoftware.battery.i18n.TimeTexts
import com.synosoftware.battery.i18n.appLocale
import com.synosoftware.battery.i18n.asString
import com.synosoftware.battery.i18n.rememberTimeTexts
import com.synosoftware.battery.i18n.temperatureText
import com.synosoftware.battery.ui.components.AppCard
import com.synosoftware.battery.ui.components.CardTitle
import com.synosoftware.battery.ui.components.ChargeRow
import com.synosoftware.battery.ui.components.DayBar
import com.synosoftware.battery.ui.components.HotDaysGraph
import com.synosoftware.battery.ui.components.LucideIcon
import com.synosoftware.battery.ui.components.NextIcon
import com.synosoftware.battery.ui.components.QuietLine
import com.synosoftware.battery.ui.components.SmallBattery
import com.synosoftware.battery.ui.components.StatusLine
import com.synosoftware.battery.ui.components.StatusTone
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.ChargeDay
import com.synosoftware.battery.ui.model.SessionRow
import com.synosoftware.battery.ui.theme.heatBackdropAt
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

private enum class ChargeFilter {
    HOT,
    USED_FOR_HEALTH;

    fun passes(charge: SessionRow): Boolean = when (this) {
        HOT -> (charge.session.maxTemperatureC ?: 0f) >= HOT_C
        USED_FOR_HEALTH -> charge.assessment is SessionAssessment.Useful
    }
}

private fun ChargeDay.shownBy(filter: ChargeFilter?): ChargeDay {
    return if (filter == null) this else copy(charges = charges.filter(filter::passes))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChargesScreen(
    state: BatteryUiState,
    onOpenCharge: (sessionId: Long) -> Unit,
    onOpenRecordingSettings: () -> Unit,
    contentPadding: PaddingValues,
) {
    val times = rememberTimeTexts(state.today)
    val unit = state.preferences.temperatureUnit
    var filter by rememberSaveable { mutableStateOf<ChargeFilter?>(null) }
    var picksMonth by rememberSaveable { mutableStateOf(false) }
    val days = remember(state.finishedDays, state.activeSession, state.today) { state.chargeDays }
    val shownDays = remember(days, filter) { days.map { it.shownBy(filter) }.filter { it.charges.isNotEmpty() } }
    val listState = rememberLazyListState()
    val filtersStick by remember { derivedStateOf { listState.firstVisibleItemIndex >= FILTERS_INDEX } }
    val filtersHeightPx = with(LocalDensity.current) { FILTERS_HEIGHT.roundToPx() }

    /**
     * Goes to [date], or to the next older day in [shown]. The list moves when it next draws, so
     * a filter changed in the same step is already applied.
     */
    fun goTo(date: LocalDate, shown: List<ChargeDay>) {
        val index = shown.indexOfFirst { it.date <= date }.takeIf { it >= 0 } ?: shown.lastIndex
        if (index >= 0) listState.requestScrollToItem(FILTERS_INDEX + 1 + index, -filtersHeightPx)
    }

    /** The first day that shows below the filters, or null while the graph above them is in view. */
    fun seenDay(): LocalDate? {
        if (!filtersStick) return null
        val item = listState.layoutInfo.visibleItemsInfo
            .firstOrNull { it.index > FILTERS_INDEX && it.offset + it.size > filtersHeightPx }
        return item?.let { shownDays.getOrNull(it.index - FILTERS_INDEX - 1)?.date }
    }

    /** A new filter keeps the day the person looks at. */
    fun change(newFilter: ChargeFilter?) {
        val seen = seenDay()
        filter = newFilter
        if (seen != null) {
            val shown = days.map { it.shownBy(newFilter) }.filter { it.charges.isNotEmpty() }
            goTo(seen, shown)
        }
    }

    fun open(date: LocalDate) {
        // A day that the filter hides opens without the filter.
        val shown = if (shownDays.any { it.date == date }) shownDays else days
        if (shown === days) filter = null
        if (shown.any { it.date == date }) goTo(date, shown)
    }

    if (days.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(contentPadding).padding(horizontal = 16.dp)) { NoCharges() }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(contentPadding),
        state = listState,
        contentPadding = PaddingValues(bottom = 20.dp),
    ) {
        item(key = "days") {
            HotDaysCard(days, state.today, filter, times, unit, onPicked = ::open)
        }
        stickyHeader(key = "filters") {
            Filters(
                filter = filter,
                modifier = if (filtersStick) {
                    Modifier.heatBackdropAt(
                        contentPadding.calculateTopPadding(),
                        state.currentSnapshot?.plausibleTemperatureC,
                    )
                } else {
                    Modifier
                },
                onFilter = ::change,
                onPickMonth = { picksMonth = true },
            )
        }
        items(shownDays, key = { it.date.toString() }) { day ->
            DayCharges(
                day = day,
                times = times,
                chargingState = state.currentSnapshot?.chargingState,
                unit = unit,
                showsMissed = filter == null,
                onOpenCharge = onOpenCharge,
                onOpenRecordingSettings = onOpenRecordingSettings,
            )
        }
        if (shownDays.isEmpty()) {
            item(key = "none") {
                Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    QuietLine(T(if (filter == ChargeFilter.HOT) R.string.charges_none_hot else R.string.charges_none_used))
                }
            }
        }
    }

    if (picksMonth) {
        MonthSheet(
            days = shownDays,
            onPicked = { month ->
                picksMonth = false
                goTo(month.atEndOfMonth(), shownDays)
            },
            onDismiss = { picksMonth = false },
        )
    }
}

private const val FILTERS_INDEX = 1
private val FILTERS_HEIGHT = 56.dp

@Composable
private fun NoCharges() {
    AppCard {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallBattery(percent = null, color = Color.Unspecified, height = 72.dp)
            Column {
                CardTitle(T(R.string.charges_empty_title))
                QuietLine(T(R.string.charges_empty_hint))
            }
        }
    }
}

@Composable
private fun HotDaysCard(
    days: List<ChargeDay>,
    today: LocalDate,
    filter: ChargeFilter?,
    times: TimeTexts,
    unit: TemperatureUnit,
    onPicked: (LocalDate) -> Unit,
) {
    val locale = LocalContext.current.appLocale
    val dates = remember(today) { (DAY_COUNT - 1 downTo 0).map { today.minusDays(it.toLong()) } }
    val recent = remember(days, today) { days.takeWhile { it.date >= dates.first() }.associateBy { it.date } }
    val hotDays = recent.values.count { (it.maxTemperatureC ?: 0f) >= HOT_C }
    val hottest = recent.values.filter { it.maxTemperatureC != null }.maxByOrNull { it.maxTemperatureC ?: 0f }
    var touchedIndex by remember { mutableStateOf<Int?>(null) }

    val bars = dates.map { date ->
        val day = recent[date]
        val heat = when {
            day == null -> T(R.string.day_no_charge)
            else -> temperatureText(day.maxTemperatureC, unit).asString()
        }
        DayBar(
            letter = date.dayOfWeek.getDisplayName(TextStyle.NARROW, locale),
            name = T(R.string.value_pair, times.day(date), heat),
            maxTemperatureC = day?.maxTemperatureC,
            isFaint = filter != null && day != null && day.charges.none(filter::passes),
        )
    }
    AppCard(Modifier.padding(horizontal = 16.dp), spacing = 0.dp) {
        QuietLine(T(R.string.days_title, DAY_COUNT))
        CardTitle(
            if (hotDays == 0) T(R.string.days_none_hot) else pluralStringResource(R.plurals.days_hot, hotDays, hotDays),
        )
        QuietLine(T(R.string.days_subtitle))
        Spacer(Modifier.height(8.dp))
        HotDaysGraph(
            days = bars,
            unit = unit,
            description = bars.getOrNull(dates.indexOf(hottest?.date))?.name ?: T(R.string.day_no_charge),
            touchedIndex = touchedIndex,
            onTouched = { touchedIndex = it },
            onPicked = { touchedIndex?.let { onPicked(dates[it]) } },
            onLeft = { touchedIndex = null },
        )
    }
}

private const val DAY_COUNT = 14

@Composable
private fun Filters(
    filter: ChargeFilter?,
    onFilter: (ChargeFilter?) -> Unit,
    onPickMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FILTERS_HEIGHT)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChargeFilter.entries.forEach { choice ->
            val isOn = choice == filter
            FilterChip(
                selected = isOn,
                onClick = { onFilter(choice.takeUnless { isOn }) },
                label = {
                    AppText(
                        text = when (choice) {
                            ChargeFilter.HOT -> T(R.string.filter_hot)
                            ChargeFilter.USED_FOR_HEALTH -> T(R.string.filter_used)
                        },
                        maxLines = 1,
                    )
                },
                leadingIcon = if (isOn) {
                    { LucideIcon(R.drawable.lucide_check, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onPickMonth) {
            LucideIcon(R.drawable.lucide_calendar, contentDescription = T(R.string.month_title), Modifier.size(24.dp))
        }
    }
}

@Composable
private fun DayCharges(
    day: ChargeDay,
    times: TimeTexts,
    chargingState: ChargingState?,
    unit: TemperatureUnit,
    showsMissed: Boolean,
    onOpenCharge: (sessionId: Long) -> Unit,
    onOpenRecordingSettings: () -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        AppText(
            text = times.day(day.date),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column {
                day.charges.forEachIndexed { index, charge ->
                    val session = charge.session
                    if (index > 0) RowDivider()
                    ChargeRow(
                        session = session,
                        time = if (session.status == SessionStatus.ACTIVE) {
                            T(R.string.charge_since, times.time(session.startedAtMs))
                        } else {
                            times.range(session.startedAtMs, session.lastSeenAtMs)
                        },
                        chargingState = chargingState,
                        unit = unit,
                        onClick = { onOpenCharge(session.id) },
                    )
                }
                if (showsMissed && day.missedChargeCount > 0) {
                    RowDivider()
                    MissedRow(day.missedChargeCount, onOpenRecordingSettings)
                }
            }
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun MissedRow(count: Int, onClick: () -> Unit) {
    StatusLine(
        text = pluralStringResource(R.plurals.health_charges_missed, count, count),
        tone = StatusTone.CAUTION,
        modifier = Modifier
            .clickable(onClickLabel = T(R.string.action_open_recording_settings), onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp),
    ) { NextIcon() }
}

/** The months with charges, newest first, for a list that is years long. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthSheet(days: List<ChargeDay>, onPicked: (YearMonth) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val years = remember(days) {
        days.groupBy({ YearMonth.from(it.date) }, { it.charges.size })
            .map { (month, counts) -> month to counts.sum() }
            .groupBy { (month, _) -> month.year }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Localized(context) {
            LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
                item { CardTitle(T(R.string.month_title), Modifier.padding(bottom = 8.dp)) }
                years.forEach { (year, months) ->
                    item { QuietLine(year.toString()) }
                    items(months) { (month, count) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onPicked(month) }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppText(
                                text = month.month.getDisplayName(TextStyle.FULL_STANDALONE, context.appLocale)
                                    .replaceFirstChar { it.titlecase(context.appLocale) },
                                modifier = Modifier.weight(1f),
                            )
                            QuietLine(pluralStringResource(R.plurals.charge_count, count, count))
                        }
                    }
                }
            }
        }
    }
}
