# Data Schema

`charge_sessions` is the canonical record of charging evidence.

Stored columns:

- Time: `startedAtMs`, `lastSeenAtMs`, `endedAtMs`
- Level: `startLevelPercent`, `currentLevelPercent`, `gainPercent`
- Charge counter: `startChargeCounterUah`, `currentChargeCounterUah`
- Temperature: `startTemperatureC`, `currentTemperatureC`, `maxTemperatureC`, `averageTemperatureC`
- Heat exposure: `timeAbove35Sec`, `timeAbove40Sec`, `timeAbove43Sec`, `timeAbove45Sec`
- Charge exposure: `timeAbove80Sec`, `timeAbove85Sec`, `timeAbove90Sec`, `timeAbove95Sec`
- State: `chargingSource`, `chargingState`, `status`, `sampleCount`, `lastNotifiedTargetPercent`
- Recording: `longestGapSec`, `followsMissedCharge`
- Alarm and warnings: `alarmAtMs`, `alarmRang`, `timeWarmAndAbove90Sec`
- Heat near full: `timeHotAndAbove85Sec`, `timeVeryHotAndAbove90Sec`

`status` uses `ACTIVE`, `COMPLETED`, or `INCOMPLETE`.

`longestGapSec` is the longest time between two readings of the session. A session with a gap above 2 minutes was sampled, and its times are approximate. `followsMissedCharge` is true when the battery was charged between the session before and this one, with no reading. `alarmAtMs` and `alarmRang` say when the alarm was due and whether Android let it ring; both are null for a charge without one.

`charge_samples` keeps the readings of each session for 90 days: `sessionId`, `timeMs`, `levelPercent`, `chargeCounterUah`, `temperatureC`, `currentUa`, `voltageMv`. It holds at most one reading per 30 seconds, and always the first reading at each new level.

The export's column names are the list `SESSION_COLUMNS` in `SessionExport.kt`. `EXPORT_SCHEMA_VERSION` rises when a column changes its name or its meaning. Version 2 changed two columns:

- `quality` is `RUNNING` while the charge runs. Before, a running charge was judged like an ended one.
- `average_temperature_c` is the average over time. Before, it was the average of the readings, and charges recorded then keep that figure.

The session temperatures take only plausible readings. `charge_samples` keeps each reading as the phone gave it.

Domain code derives stress, usefulness and health display values on read.

`DataStore` keeps `target_charge_percent`, `design_capacity_mah`, `temperature_unit`, `theme_mode`, `app_language`, `records_in_background`, `warns_about_heat`, and `recording_note_read`. While `app_language` is not stored, the app takes the phone's language when it starts and when a setting changes, or English when it has no texts in that language.

The cycle count, Android's condition and Android's health percent are shown from the reading now and are not stored.

Health percent is display-only and requires a design-capacity setting.
