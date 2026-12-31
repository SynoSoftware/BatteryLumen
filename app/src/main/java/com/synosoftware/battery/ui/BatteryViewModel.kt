package com.synosoftware.battery.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.synosoftware.battery.data.ChargeRecorder
import com.synosoftware.battery.data.battery.BatteryMonitor
import com.synosoftware.battery.data.battery.AppAccess
import com.synosoftware.battery.data.export.DataExporter
import com.synosoftware.battery.data.export.ExportFormat
import com.synosoftware.battery.data.preferences.AppLanguage
import com.synosoftware.battery.data.preferences.SettingsRepository
import com.synosoftware.battery.data.preferences.TemperatureUnit
import com.synosoftware.battery.data.preferences.ThemeMode
import com.synosoftware.battery.data.session.ChargeSessionRepository
import com.synosoftware.battery.domain.BatterySnapshot
import com.synosoftware.battery.domain.CapacityEstimate
import com.synosoftware.battery.domain.CapacityPoint
import com.synosoftware.battery.domain.CapacityTrend
import com.synosoftware.battery.domain.ChargeReading
import com.synosoftware.battery.domain.ChargeSessionMetrics
import com.synosoftware.battery.domain.MISSED_CHARGE_DAYS
import com.synosoftware.battery.domain.RateKey
import com.synosoftware.battery.domain.assess
import com.synosoftware.battery.domain.batteryDecision
import com.synosoftware.battery.domain.batteryHealth
import com.synosoftware.battery.domain.buildCapacityPoints
import com.synosoftware.battery.domain.buildChargeRates
import com.synosoftware.battery.domain.capacityTrend
import com.synosoftware.battery.domain.estimateCapacity
import com.synosoftware.battery.ui.model.BatteryEvent
import com.synosoftware.battery.ui.model.BatteryUiState
import com.synosoftware.battery.ui.model.ChargeDay
import com.synosoftware.battery.ui.model.SessionRow
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BatteryViewModel(
    private val batteryMonitor: BatteryMonitor,
    private val sessionRepository: ChargeSessionRepository,
    private val settingsRepository: SettingsRepository,
    private val recorder: ChargeRecorder,
    private val exporter: DataExporter,
    private val readAccess: () -> AppAccess,
) : ViewModel() {
    private val latestSnapshot = MutableStateFlow<BatterySnapshot?>(null)
    private val access = MutableStateFlow(readAccess())

    // Everything read from finished sessions. It is worked out when a session ends or the
    // design capacity changes, off the main thread, and kept between battery readings.
    private val sessionHistory = combine(
        sessionRepository.observeFinishedSessions(),
        settingsRepository.preferences.map { it.designCapacityMah }.distinctUntilChanged(),
    ) { finished, designCapacityMah -> summarize(finished, designCapacityMah) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, History())

    private val activeSession = sessionRepository.observeActiveSession()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The running charge, or else the last one, with the readings kept for it. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val latestReadings = combine(activeSession, sessionHistory) { active, history ->
        (active ?: history.days.firstOrNull()?.charges?.first()?.session)?.id
    }
        .distinctUntilChanged()
        .flatMapLatest { sessionId -> sessionId?.let(::readings) ?: flowOf(emptyList()) }

    // An event waits here for the interface: the first reading can pass the target before it is drawn.
    // Only one waits, and a later one is dropped meanwhile, so old messages do not queue up.
    private val _events = Channel<BatteryEvent>(capacity = 1, onBufferOverflow = BufferOverflow.DROP_LATEST)
    val events = _events.receiveAsFlow()

    /** Null until the stored settings are read, because nothing can be drawn in the right language and theme before. */
    val uiState: StateFlow<BatteryUiState?> = combine(
        settingsRepository.preferences,
        sessionHistory,
        combine(activeSession, latestReadings, ::Pair),
        latestSnapshot,
        access,
    ) { preferences, history, (active, latestReadings), snapshot, access ->
        val health = batteryHealth(
            snapshot = snapshot,
            estimate = history.capacity,
            trend = history.trend,
            designCapacityMah = preferences.designCapacityMah,
            missedChargeCount = missedChargeCount(history.days, active),
        )
        // The reading now comes last: it is not checked against the design capacity, and a gauge
        // that reports half the capacity would double the charge rate.
        val capacityMah = history.capacity?.capacityMah ?: preferences.designCapacityMah ?: health.capacityMah
        BatteryUiState(
            preferences = preferences,
            currentSnapshot = snapshot,
            decision = snapshot?.let {
                batteryDecision(
                    snapshot = it,
                    session = active,
                    targetPercent = preferences.targetChargePercent,
                    capacityMah = capacityMah?.toDouble(),
                    rates = history.rates,
                )
            },
            activeSession = active?.let { SessionRow(it, assess(it, preferences.designCapacityMah)) },
            finishedDays = history.days,
            latestReadings = latestReadings,
            today = LocalDate.now(),
            health = health,
            healthTrend = history.points,
            access = access,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        null,
    )

    init {
        viewModelScope.launch {
            var lastFailed = false
            batteryMonitor.snapshots().collect { snapshot ->
                latestSnapshot.value = snapshot
                try {
                    // The first reading waits for the stored settings: with the default alarm level it
                    // could pass the person's own level in silence.
                    val preferences = settingsRepository.preferences.first()
                    if (recorder.record(snapshot, preferences)) {
                        _events.trySend(BatteryEvent.TargetReached(preferences.targetChargePercent))
                    }
                    lastFailed = false
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Log.e(TAG, "The reading was not recorded", failure)
                    // A full disk fails every few seconds, and the person hears of it once.
                    if (!lastFailed) _events.trySend(BatteryEvent.RecordingFailed)
                    lastFailed = true
                }
            }
        }
    }

    fun readings(sessionId: Long): Flow<List<ChargeReading>> = sessionRepository.observeReadings(sessionId)

    fun moveTarget(byPercent: Int) {
        viewModelScope.launch {
            settingsRepository.moveTarget(byPercent)
        }
    }

    fun setDesignCapacityMah(capacityMah: Int?) {
        viewModelScope.launch {
            settingsRepository.setDesignCapacityMah(capacityMah)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            settingsRepository.setLanguage(language)
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch {
            settingsRepository.setTemperatureUnit(unit)
        }
    }

    fun setRecordsInBackground(records: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRecordsInBackground(records)
        }
    }

    fun setWarnsAboutHeat(warns: Boolean) {
        viewModelScope.launch {
            settingsRepository.setWarnsAboutHeat(warns)
        }
    }

    fun closeRecordingNote() {
        viewModelScope.launch {
            settingsRepository.setRecordingNoteRead()
        }
    }

    /** Android tells no one when the person changes these settings, so each return to the app reads them. */
    fun refreshAccess() {
        access.value = readAccess()
    }

    fun export(format: ExportFormat, destination: Uri) {
        viewModelScope.launch {
            val saved = try {
                exporter.write(format, destination, settingsRepository.preferences.first())
                true
            } catch (failure: IOException) {
                false
            }
            _events.trySend(BatteryEvent.Exported(saved))
        }
    }

    /** Read from the database, because [uiState] shows no charges until they are loaded. */
    suspend fun countCharges(): Int = sessionRepository.countSessions()

    fun seedDebugSessions() {
        viewModelScope.launch {
            sessionRepository.seedDebugSessions()
        }
    }

    private fun summarize(finished: List<ChargeSessionMetrics>, designCapacityMah: Int?): History {
        val points = buildCapacityPoints(finished, designCapacityMah)
        return History(
            days = finished.map { SessionRow(it, assess(it, designCapacityMah)) }
                .groupBy { it.session.lastSeenAtMs.toLocalDate() }
                .map { (date, charges) -> ChargeDay(date, charges) },
            points = points,
            capacity = estimateCapacity(points),
            trend = capacityTrend(points),
            rates = buildChargeRates(finished),
        )
    }

    /** [finishedDays] is newest first, so the recent charges lead the list. */
    private fun missedChargeCount(finishedDays: List<ChargeDay>, active: ChargeSessionMetrics?): Int {
        val since = LocalDate.now().minusDays(MISSED_CHARGE_DAYS.toLong())
        val finished = finishedDays.takeWhile { it.date >= since }.sumOf { it.missedChargeCount }
        return finished + if (active?.followsMissedCharge == true) 1 else 0
    }

    private fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()

    private data class History(
        val days: List<ChargeDay> = emptyList(),
        val points: List<CapacityPoint> = emptyList(),
        val capacity: CapacityEstimate? = null,
        val trend: CapacityTrend = CapacityTrend.MoreSessionsNeeded,
        val rates: Map<RateKey, Double> = emptyMap(),
    )

    private companion object {
        const val TAG = "BatteryViewModel"
    }
}
