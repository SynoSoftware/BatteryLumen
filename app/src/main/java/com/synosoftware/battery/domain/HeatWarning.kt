package com.synosoftware.battery.domain

/** The warnings a person can turn on, from the mildest to the strongest. */
enum class HeatWarning {
    WARM_NEAR_FULL,
    HOT,
    VERY_HOT,
}

/** How long a battery stays warm at 90 percent or more before the app warns. The value is provisional. */
const val WARM_NEAR_FULL_WARNING_SEC = 30 * 60L
