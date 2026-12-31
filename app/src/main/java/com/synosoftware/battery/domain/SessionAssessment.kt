package com.synosoftware.battery.domain

/** What a session is worth to the health estimate. */
sealed interface SessionAssessment {
    /** [capacityMah] is the full capacity the phone's fuel gauge reports, not a measurement of the cell. */
    data class Useful(val capacityMah: Double) : SessionAssessment

    data class Weak(val flaw: SessionFlaw) : SessionAssessment

    /** The charge has not ended, so its gain and its temperature can still change. */
    data object Running : SessionAssessment

    /** One reading, which tells nothing about a charge. */
    data object Incomplete : SessionAssessment
}

/** Why a session gives no capacity figure. A session with several flaws has the first of them. */
enum class SessionFlaw {
    NO_COUNTER,
    SMALL_GAIN,
    SHORT,
    WIRELESS,
    TOO_HOT,
    IMPLAUSIBLE,
}

const val MIN_USEFUL_GAIN_PERCENT = 30
const val MIN_USEFUL_MINUTES = 10

/**
 * The one rule for whether a session can feed the health estimate. The session list, the
 * capacity estimate and the export all read it, so a session labelled useful is one that is
 * counted. An unknown temperature is no flaw.
 */
fun assess(session: ChargeSessionMetrics, designCapacityMah: Int?): SessionAssessment {
    when (session.status) {
        SessionStatus.ACTIVE -> return SessionAssessment.Running
        SessionStatus.INCOMPLETE -> return SessionAssessment.Incomplete
        SessionStatus.COMPLETED -> Unit
    }

    val startUah = session.startChargeCounterUah
    val endUah = session.currentChargeCounterUah
    if (startUah == null || endUah == null) return SessionAssessment.Weak(SessionFlaw.NO_COUNTER)

    val tooHot = session.maxTemperatureC?.let { it >= TOO_HOT_C } == true ||
        session.averageTemperatureC?.let { it >= VERY_HOT_C } == true
    val flaw = when {
        session.gainPercent < MIN_USEFUL_GAIN_PERCENT -> SessionFlaw.SMALL_GAIN
        session.durationMinutes < MIN_USEFUL_MINUTES -> SessionFlaw.SHORT
        session.chargingSource == ChargingSource.WIRELESS -> SessionFlaw.WIRELESS
        tooHot -> SessionFlaw.TOO_HOT
        else -> null
    }
    if (flaw != null) return SessionAssessment.Weak(flaw)

    val capacityMah = (endUah - startUah) / (session.gainPercent / 100.0) / 1000.0
    val plausible = capacityMah in PLAUSIBLE_CAPACITY_MAH &&
        (designCapacityMah == null || capacityMah in designCapacityMah * 0.4..designCapacityMah * 1.2)
    return if (plausible) SessionAssessment.Useful(capacityMah) else SessionAssessment.Weak(SessionFlaw.IMPLAUSIBLE)
}

val PLAUSIBLE_CAPACITY_MAH = 1_000.0..20_000.0
