# Review of the whole codebase, 2026-12-30

All 27 items are fixed in the working tree, on 2026-12-31. They compile, and all unit and device tests pass on GitHub. Not verified on a phone: items 1, 3, 5, 6, 10 and 15. The review covered the working tree with its uncommitted changes, on top of commit `7cfc0a0`. Line numbers are from that state. Paths without a folder in front are under `app/src/main/java/com/synosoftware/battery/`.

One reader read the code, the texts, the tests and the documents. A second, independent reviewer then tried to refute each item below and its fix. Nothing was compiled, tested or run on a phone, so each item rests on reading the code.

For every fix: `AGENTS.md` applies. A compile and test run is `pwsh ./check.ps1` on GitHub, and it needs the owner's approval. A new or changed text changes in `values`, `values-de`, `values-fr` and `values-pt` together.

Order by benefit: 1, 2, 3, 4 with 7, 5, 6, 8, 9, 15, 10, 11, 12, 13, 14, then the cleanup and the tests.

## Serious

### 1. A touch on the 14-day heat graph closes the app when the text is large. Fixed

- **Where:** `ui/components/HotDaysGraph.kt` 111-115, `x(index).coerceIn(left + half, size.width - half)`.
- **Cause:** `coerceIn` throws `IllegalArgumentException` when the lower limit is above the upper one. That happens when the name of the touched day is wider than the plot. Widths estimated with Arial on a 360 dp phone: the Portuguese name with a year fails above a text scale of about 1.15, the French one above 1.25, a German one without a year above 1.6. Names carry a year in the first 13 days of January, for days of the old year.
- **Fix:** `x(index).coerceAtLeast(left + half).coerceAtMost(size.width - half).coerceAtLeast(half)`. A name that fits stays right of the plot's left edge, because with large text the lower temperature label reaches down into that row.
- **Conditions:** a name that fits stays centred under its day, or moves only as far as the edge needs. The `coerceIn` calls in `ChargeCurves.kt` hold short figures and stay.

### 2. Time spent hot or near full is counted too short while the app is open. Fixed

- **Where:** `data/session/SessionReadings.kt`, `secondsTo` (190-192), used by `sampledBy` and `exposedFor`.
- **Cause:** each gap between two readings is cut to whole seconds, while `lastSeenAtMs` moves on by the full milliseconds. About half a second is lost at each reading. Simulated loss: 25 % at 2 s between readings, 10 % at 5 s, 2 % at 30 s. The advice, the warm-and-near-full warning, the day summary, the charge page and the charge rates per band read these counters. Lost time cannot be restored later.
- **Fix:** a second function for exposure only, which counts whole seconds since the start of the session: `(next - startedAtMs) / 1000 - (lastSeenAtMs - startedAtMs) / 1000`, at least 0. The parts then add up without loss.
- **Conditions:** `longestGapSec` keeps the true gap from `secondsTo`, in `sampledBy` and `finishedBy`, so a gap just over 120 s does not turn a monitored session into a sampled one. No new column. Add one case to `SessionReadingsTest`: readings 1.5 s apart for one minute give 60 s.

## Medium

### 3. When a reading cannot be stored, the app closes. Fixed

- **Where:** `ui/BatteryViewModel.kt` 134-147.
- **Cause:** nothing catches an exception of `recorder.record`, such as a full disk. The app ends at that reading, and again at the next start. `ChargeRecorder.record` stores before it rings, so the alarm stays silent too. `ChargeRecordWorker` already catches the same failure.
- **Fix:** rethrow `CancellationException`, log the rest, keep the live reading on the screen, and send one new `BatteryEvent` at the first failure after a success. Text: "This charge is not recorded, and the alarm may stay silent. Free some storage."
- **Conditions:** the message comes once, not at every reading, and again only after a success in between. The collection of readings goes on. This does not cover a database that cannot open.

### 4. Health hides a capacity that the app already knows. Fixed

- **Where:** `domain/BatteryAnalytics.kt` 38-49, `domain/BatteryHealth.kt` 61, `ui/screens/HealthScreen.kt` 79 and 205-213.
- **Cause:** with 1 or 2 useful charges and a level under 50 %, Health says "Needs a level of 50% or more" and hides the trend card with its points. The page of the charge shows that charge's capacity at the same time. The figure comes and goes as the level passes 50 %.
- **Fix:** `estimateCapacity` returns null only for an empty list. `CapacityEstimate.rangeMah` becomes null below 3 charges, and `CapacityEstimate` gets `sessionCount`. `BatteryHealth` carries that count in place of `usefulSessionCount`, and `batteryHealth` loses that parameter. `HealthScreen` 207 then no longer works the count out again, and `NEWEST_CAPACITY_SESSION_COUNT` becomes private.
- **Conditions:** no range and no verdict below 3 charges. "Based on" shows the plural `charge_count` when the estimate exists, else "The reading now". "Range: After 3 charges" stays. `BatteryHealth` line 61 stays as it is.
- **Also change:** the constructor calls in `BatteryHealthTest`, `BatteryScreensTest` and `StatePicturesTest`; one unit case for two charges and one picture state; `docs/model-documentation.md` line 53, `docs/known-limitations.md`, `specs/ui-ux specs.md` 10.1 and D3 in `specs/useful app plan.md`.
- **Known limit:** one charge with a gain of 30 % can be about 3 % off by level rounding. With two charges the figure is the higher one, as for every even count.
- **When decision B is no:** do only the part about `sessionCount`, and keep the limit of 3.

### 5. The status bar can be unreadable when the app's theme differs from the phone's. Fixed

- **Where:** `MainActivity.kt` 22.
- **Cause:** `enableEdgeToEdge()` takes the icon colour from the phone's dark mode, not from the theme chosen in the app. Dark chosen on a light phone gives dark icons on a dark page, and the reverse.
- **Fix:** one `SystemBarStyle` for both calls, in `onCreate` and in `LaunchedEffect(darkTheme)`. It reads the theme on the screen from a field of the activity. Version 1.13.0 applies the style of the first call again when the window changes, so a second style would be lost.
- **Conditions:** do not set `WindowInsetsController` directly, because the library may apply its style again. Compare the three-button navigation bar in both themes.

### 6. In dark mode the app starts with a white flash. Fixed

- **Where:** `app/src/main/res/values-night/themes.xml`.
- **Cause:** the night theme has the light parent `Theme.Material.Light.NoActionBar`, so the window is near white (#FAFAFA) until the settings are read.
- **Fix:** the parent `Theme.Material.NoActionBar`, and `android:windowBackground` with the colour of `DarkBackground` (#070D1B). The light file stays.
- **Known limit:** the dark theme chosen on a light phone still starts light, and the light theme chosen on a dark phone now starts dark. The start window can only follow the phone.

## Small

### 7. The "too noisy" answer names the wrong number of charges. Fixed

- **Where:** `domain/CapacityTrend.kt` 14 and 48, `ui/screens/HealthScreen.kt` 237-240.
- **Cause:** the card says "From N charges" with all useful charges, although only the like ones were compared.
- **Fix:** `data class Noisy(val sessionCount: Int)` with `alike.size`, shown as in `Stable`. `CapacityTrendTest` line 45 then expects 8.

### 8. A charge counter of zero counts as a real value below 50 %. Fixed

- **Where:** `domain/DeviceSignals.kt` 28-30.
- **Cause:** below 50 % any counter is plausible, also 0 or a negative one. Info shows "0 mAh" with a check mark, and Health asks for a level that will never help.
- **Fix:** the counter must be above 0 at every level.
- **Also change:** `docs/model-documentation.md`, the line on implausible signals, and one case in `DeviceSignalsTest`.

### 9. New users get no advice about fast charging. Fixed

- **Where:** `ui/BatteryViewModel.kt` 105-125.
- **Cause:** without a design capacity and without a capacity from charges, the four fast-charge rules never apply, although Health shows a capacity from the reading now.
- **Fix:** work out `health` before `decision`, and pass `history.capacity?.capacityMah ?: preferences.designCapacityMah ?: health.capacityMah`.
- **Conditions:** the design capacity stays before the reading now, because a gauge with a scale error would double the rate and warn falsely.

### 10. A screen reader does not say which language or theme is chosen. Fixed

- **Where:** `ui/Sheets.kt` 76-94.
- **Cause:** the choice is marked only by an icon without a description and by a bolder text.
- **Fix:** `Modifier.selectable(selected, role = Role.RadioButton)` on each option, and `selectableGroup()` on their column.

### 11. "Export all data" leaves three stored times out. Fixed

- **Where:** `data/export/SessionExport.kt` 35-76 and the comment at 86.
- **Cause:** `timeHotAndAbove85Sec`, `timeVeryHotAndAbove90Sec` and `timeWarmAndAbove90Sec` are stored and not exported.
- **Fix:** three more columns. `timeWarmAndAbove90Sec` also needs a field in `ChargeSessionMetrics` and a line in the mapper. Correct the comment "Everything the app holds", because the theme, unit, language and switches are not exported.
- **Conditions:** `EXPORT_SCHEMA_VERSION` stays: it rises only when a column changes its name or meaning.

### 12. The month button opens an empty sheet when a filter hides every charge. Fixed

- **Where:** `ui/screens/ChargesScreen.kt` 301-308.
- **Fix:** disable the button while `shownDays` is empty. The line below it already says that there is no such charge.

### 13. The small battery on the Now screen draws outside its outline above 100 %. Fixed

- **Where:** `ui/screens/NowScreen.kt` 324, `ui/components/LightBattery.kt` 228-234, `ui/screens/HealthScreen.kt` 128-129.
- **Fix:** cap at `FULL_PERCENT` inside `LightBattery` and `SmallBattery`, and remove the cap from `HealthScreen`. Its reason, a new battery can hold a little more than its data sheet says, moves with it.
- **Conditions:** the written figure stays uncapped.

### 14. The icon tool removes round corners. Fixed

- **Where:** `tools/sync-lucide-icons.ps1` 48-79 and 134.
- **Cause:** an SVG rectangle with `rx` and no `ry` gets a vertical radius of 0. Each run then damages the icons battery-full, calendar and pause.
- **Fix:** a missing radius takes the value of the other, as SVG defines it.
- **Conditions:** a run changes no icon that is correct now, except in how its numbers are written.

### 15. The first start is in English on every phone. Fixed

- **Where:** `data/preferences/SettingsRepository.kt` 44 and `toUserPreferences`.
- **Fix:** without a stored language, take the phone's language when it is one of the four, else English.
- **Conditions:** a stored choice always wins. A person who never chose a language gets their phone's language after the update. The tests that expect English set it.

## Cleanup

### 16. The frame of a bottom sheet is written three times. Fixed

`ui/Sheets.kt` 40 and 103, `ui/screens/ChargesScreen.kt` 362. One `AppSheet(onDismiss) { content }` owns `ModalBottomSheet` and `Localized`, which is a trap that each caller must know today. The padding stays with each caller, because the month sheet gives it to its list.

### 17. The filter chip with a check mark is written twice. Fixed

`ui/components/SharedComponents.kt` 192-207 and `ui/screens/ChargesScreen.kt` 262-279. One `CheckChip` in `SharedComponents.kt`.

### 18. "Is this charge still running" is asked in four ways. Fixed

`ChargeScreen.kt` 57, `ChargesScreen.kt` 316, `NowScreen.kt` 302 and a private `isActive` in `ChargeRow.kt` 39. Move `isActive` beside `isMonitored` in `domain/DomainModels.kt`, and use it in all four.

### 19. The scale of the heat graphs stands in one graph and serves two. Fixed

`HotDaysGraph.kt` 25-29: move `GRAPH_BOTTOM_C`, `GRAPH_TOP_C` and `partOfHeat` to `ui/components/Graphs.kt`. A pure move.

### 20. The charge page works the duration out again. Fixed

`ChargeScreen.kt` 78: use `session.durationMs / 1000`, which also handles a clock that went back.

### 21. A failed export is reported through two kinds of exception. Fixed

`data/export/DataExporter.kt`: replace `checkNotNull(opened)` with `?: throw IOException(...)`. `ui/BatteryViewModel.kt` 206-214: delete the `IllegalStateException` catch. Do not catch `Exception`.

### 22. Three text styles are never used. Fixed

`ui/theme/Type.kt`: remove `displayLarge`, `displayMedium` and `headlineLarge`.

### 23. Two libraries are listed and never used. Fixed

`app/build.gradle.kts`: `lifecycle-viewmodel-compose` and `kotlin("test")`. Remove the first from `gradle/libs.versions.toml` too. `espresso-core` stays, because it fixes the version that the screen tests use. Only a compile proves that the view model classes still arrive through the other libraries.

### 24. A full class name stands in place of an import. Fixed

`MainActivity.kt` 16.

## Tests and documents

### 25. Three emulator tests repeat unit tests. Fixed

`ChargeSessionRepositoryTest`: remove `unpluggingKeepsTheChargerOfTheSession`, `activeSessionCountsTimeBetweenReadingsThatAgree` and `activeSessionAccumulatesVeryHotNearFullExposure`. First move the last case into `SessionReadingsTest` (two readings at 44 °C, at 91 and 92 %), because it is the only one where that time rises above 0. Then drop the parameters of `seedActiveSession` that nothing uses.

### 26. Three documents contradict or copy the model document. Fixed

- `docs/research-notes.md`: replace the copied rule for useful charges with a pointer to `docs/model-documentation.md`.
- `docs/backlog/advanced-raw-metrics.md`: remove only what the Info screen already shows. The average current and the plug source are still open.
- `specs/ui-ux specs.md` section 8: warm and 100 % as high stress contradict the model document. Replace the section with a pointer.

### 27. No check notices a missing translation. Fixed

`enforcePolicies` in `app/build.gradle.kts` compares the text names of the four languages, and fails with the missing names. Then correct the sentence "no check notices a missing translation" in `AGENTS.md`. The four languages hold the same 287 names today, so nothing is missing now.

## Decisions for the owner

| | Question | Recommended answer | Owner's answer |
|---|---|---|---|
| A | Start in the phone's language when it is one of the four? | Yes, item 15 | Yes |
| B | Show the capacity from the first useful charge on? The range and the verdict still wait for 3. This narrows decision D3 of the plan | Yes, item 4 | Yes |
| C | Let the build fail when a translation is missing? It changes the build setup | Yes, item 27 | Yes |

## Uncertain

- **How much time item 2 really loses on the Galaxy S22.** The time between two readings with the app open is not measured. The gauge log of stage 0 settles it.
- **How much work each reading causes in the database.** Each reading changes the running session, so Room reads all finished sessions again (`ChargeSessionRepository.kt` 31). `distinctUntilChanged` stops the work after that. A measurement on the phone with a year of charges settles whether it matters.
- **Item 5 on a phone.** The fix rests on reading the library's source. A look at the phone with a theme that differs settles it.

## Dropped

By the independent review:

1. The 43 °C warning says "Unplug it now", while the Now screen says "Cool the phone or unplug it" below 90 %. Kept as it is: unplugging satisfies both texts, no warning follows at 45 °C, and a milder text would leave no strong one.
2. One file for the three functions that open Android's settings: two are private and stand beside their only caller.
3. One shared constant for sixty seconds: it is not a rule that can change.
4. The first stress rule (45 °C) as redundant: without it, one case names a worse reason.
5. An export refused by Android closes the app: `DataExporter` already handles it. The rest is item 21.
6. Colours with equal values as duplicates: two roles that match today are not one fact.
7. A charge that changes from wireless to cable without a reading between: rare, and the capacity stays right.

By the first reader:

8. The demo year in the main source set: `BuildConfig.DEBUG` guards it.
9. The upper value of an even count as the median: smaller than the noise of the gauge.
10. Tooltips on icon buttons: the owner's rule names web and desktop applications.
11. The clock always in 24 hours: the approved drawing shows it so.
12. Language only in the More menu: the approved drawing shows it so.
13. "Lower in 0 months": cannot happen, because the two ends always lie at least 30 days apart.
14. A duplicate row that the first database migration may leave: harmless, and a published migration must not change.
15. Stored columns that nothing reads back: a saved format, with no gain from removing them.
16. The moment in which the background job can be cancelled twice: too short to matter.
17. Evidence labels only on Info: Health names its figure "Estimated by the phone", as the approved drawing does.
18. White text on the dark theme's error colour: no screen uses that colour.
