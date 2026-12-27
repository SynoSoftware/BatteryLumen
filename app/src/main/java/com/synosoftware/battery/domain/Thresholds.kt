package com.synosoftware.battery.domain

/**
 * Battery temperature steps in Celsius. The stored counters
 * [ChargeSessionMetrics.timeAbove35Sec] to [ChargeSessionMetrics.timeAbove45Sec] hold time at or
 * above these steps, so a new value here needs a new counter.
 */
const val WARM_C = 35f
const val HOT_C = 40f
const val VERY_HOT_C = 43f
const val TOO_HOT_C = 45f

const val FULL_PERCENT = 100

/**
 * The longest gap between two readings of a monitored session. The value is provisional: the
 * gauge test of `specs/plan/stage 0 gauge test.md` measures how far apart Android's battery
 * broadcasts come on a real phone.
 */
const val MONITORED_GAP_SEC = 120L
