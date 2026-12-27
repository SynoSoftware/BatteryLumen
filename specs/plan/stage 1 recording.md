# Stage 1: honest screen and recording

**Purpose.** The person sees at once what the app can know on this phone, and every charge is recorded with the app closed.

**Before you start.** Stage 0's gate has passed: `docs/device-compatibility.md` holds the test phone's row and the self-check for unverified phones, and the owner ruled how health is shown. Decisions D1 to D8 in `../useful app plan.md` are answered.

Build the packages in this order. The first two correct today's rules, and the recorder depends on them.

## 1. "Plugged in" is its own fact

**Built.** The state tile shows "Charging paused"; the reason from the phone is open until the gauge test shows which values the phone gives.

**Today.** `BatteryMonitor.toChargingState` turns Android's "not charging" status into `UNKNOWN`. That status means: on the charger, charging paused by heat or by the phone's own charge limit. `BatterySnapshot.isCharging` is then false, the session ends, and the Now screen says "Not charging" at the moment the battery is hottest.

**Rules.**

1. A reading carries two facts: plugged in (Android reports a power source), and the charging state (charging, paused, full, on battery).
2. A session lasts while the phone is plugged in. A paused charge stays in its session.
3. The heat and level rules of `BatteryDecisionEngine` apply while plugged in. The time to target applies only while charging.
4. A paused charge shows "On the charger, charging paused" with the reason when the phone gives one.

**Done when** a unit test feeds charging, paused, charging readings and gets one session, and the paused reading at 44 °C still gives its heat stress.

## 2. Time counts only between two readings that agree

**Built.** `MONITORED_GAP_SEC` holds 2 minutes until the stage 0 gate fixes the broadcast spacing. The rules are the pure function `applyReading`, with unit tests in `SessionReadingsTest`.

**Today.** `ChargeSessionRepository.exposedFor` gives the whole gap to the state of the earlier reading. With readings minutes apart, one reading at 43 °C and 92% counts as that whole gap, and the rule for 3 minutes "very hot near full" fires from a single reading. The charge rates of `ChargeRateModel` use the same counters, so a band's rate comes out several times too slow.

**Rules.**

1. A gap adds to a time counter when the readings at both its ends meet the counter's condition.
2. Each session stores its longest gap between two readings. A session is **monitored** when that gap is within the broadcast spacing that the stage 0 gate fixed, and **sampled** otherwise.
3. `buildChargeRateBuckets` and `chargeRateAt` use monitored sessions. A sampled session gives the time estimate its overall rate only.
4. The times of a sampled session are shown with "about".

**Data.** One new column for the longest gap, database version 6, with a migration that adds it as 0. Sessions recorded before count as monitored.

**Done when** unit tests show: one hot reading between two cool ones adds no hot time; readings at 78%, 93% and 100% that are 15 minutes apart give no band rate; and `ChargeSessionRepositoryTest` is changed to the new rule.

## 3. The recorder

**Built:** rules 1 to 5 and 7, and rule 8 on Health (`followsMissedCharge`, counted over the last 14 days). `BatteryApp` starts and stops the recorder by the switch. **Built differently:** rule 6. Opening the app ends the restriction, so the app never sees that it was restricted. It shows the missed charges, and sends the person to the battery setting. **Open:** the line of rule 8 in the ledger, which needs a sketch.

**Outcome.** Charges are recorded with the app closed, and the app says so when Android stops it.

**Rules.**

1. A background job takes the first reading when charging starts. Each run takes one reading through `ChargeRecorder.record` and plans the next run. Runs are 15 minutes apart at most while plugged in.
2. One run lands after the unplug, within 15 minutes, and closes the session.
3. A job reading taken while the app's screen is open is one more reading of the same session.
4. A session ends when a reading shows "on battery", or comes more than 45 minutes after the one before. A session that ended by a gap is completed. "Incomplete" is a session with one reading.
5. The job shows no notification. It is on by default (D1), with one line on first start: "Battery Lumen takes a reading every few minutes while the phone charges. Nothing leaves the phone." Settings holds its switch.
6. **Restricted.** The app reads its own standby group at each start and each run. When Android has restricted it, Health and the ledger say: "Android limits this app's background work. Charges since 12 Dec may be missing."
7. **Unrestricted switch** (D4). A Settings row shows whether the app's battery use is unrestricted, and opens the system page where the person changes it.
8. **Missed charge.** When a reading shows a higher level than the last stored reading and no session lies between them, the ledger shows "1 charge was not seen" at that place, and Health counts it: "Based on 5 of 7 charges".

**Platform facts.**

- Read from the Android pages: a manifest receiver gets no broadcast when the charger is connected; a job with the "charging" condition runs; while charging, jobs have no run limit except for a restricted app; a restricted app's jobs run about once per day, also while charging; opening the app or tapping its notification ends the restriction; an app set to unrestricted battery use is exempt.
- To test on the test phone: how many minutes after plug-in the first run starts (Android counts "charging" from the moment the level rises); whether Samsung's "sleeping apps" stops the job earlier than 8 days.

**Done when** the phone check passes on the test phone: app closed, charge 60 minutes from under 50 percent, unplug, open two hours later. The ledger shows one completed session whose end level is within 2 percent of the level at the unplug. And a unit test of the session rules covers each case of rules 2, 4 and 8.

## 4. The predicted alarm

**Built.** The notification needs Android's notification permission. The card that asks for it never showed before 2026-12-26, because the localized context hid the activity from it; `BatteryAppRoot` now hands the activity on.

**Outcome.** The target notification arrives a few minutes late at most, with no running service.

**Rules.**

1. While the level is under the target, each run plans the next run for the moment that `estimateMinutes` predicts for the target, at least 1 minute and at most 15 minutes ahead.
2. The reading that first shows the target or more sends one notification per session: "85% reached. Unplug now to reduce time near full." When the level is 3 percent or more past the target, the text says what was found: "Target 85% passed. Battery is at 91%."
3. `recordSnapshot` keeps the one decision "target first reached". The component that took the reading sends the notification.

**To test on the test phone:** the real times of runs planned 2 minutes apart, with the screen off.

**Done when** on the test phone, app closed, the notification for a target 15 percent above the start level arrives. Write the delay and the level at which the notification arrived into `docs/device-compatibility.md`; stage 2 reads it.

## 5. What this phone reports

**Built** (`DeviceSignals.kt`), with the short texts of the approved sketch. **Open:** rule 5, until the gauge test shows the unit of the test phone's current. Until then a current that looks like milliamperes is "Not plausible", and no rule reads it.

**Outcome.** In the first minute the person knows what the app can and cannot do here.

**Rules.**

1. The device table on the Info screen shows observed states: reported, not reported, or reported but not plausible. It covers temperature, voltage, current, charge counter, cycle count, the system health flag and the Android health value.
2. Each state other than "reported" shows its consequence once. For the charge counter: "This phone does not report its charge counter. The app cannot show capacity here. Charging advice, the alarm and the ledger work fully."
3. Health shows that sentence in place of the session count on such a phone.
4. Health shows the cycle count, the Android health value as "Reported by Android", and the system health flag when it is not "good".
5. A current that the gauge test showed to be in milliamperes is converted before any rule reads it.

**Sketch:** the Info device table and the Health card for a phone without a charge counter.

**Done when** each of the seven readings shows each of its states correctly in a screen test with supplied states, and a build with the charge counter removed shows the consequence sentence on Info and on Health.

## 6. Gauge capacity on the first day

**Built** (`BatteryHealth.kt`), with the short texts of the approved sketch and provisional limits for rules 3 and 5. **Open:** the limits that the stage 0 gate fixes, and the phone's own design capacity (D8).

**Outcome.** The first open at 50 percent or more shows a capacity figure with its true name.

**Rules.**

1. Gauge capacity = charge counter ÷ (level ÷ 100), taken at a level of 50 percent or more.
2. It is shown as "About 4,100 mAh, reported by the phone's fuel gauge", labelled Estimated. The session-based figure, when it exists, is the same quantity with less error; it replaces the first figure and adds no confidence.
3. The checks that the stage 0 gate fixed decide what the phone gets: health, the sentence "This phone probably does not track battery wear", or the capacity figure alone.
4. Health percent appears after the person confirmed a design capacity. The field shows the phone's model name, and offers the phone's own value when D8 allows it.
5. A health verdict (D7) appears only when the whole range lies on one side of a line. When the first figures are under 60 percent and the cycle count is low or unknown, the screen asks in place of a verdict: "Does this phone have a two-cell battery? Then enter half of the printed capacity."

**Sketch:** the Health card in its four states: no counter, figure only, health with range, health with verdict.

**Done when** unit tests cover each of the four states and each result of the stage 0 self-check, and the test phone shows the state that its row in `docs/device-compatibility.md` predicts.

## 7. The stress card, when D5 and D6 say so

**Built.**

- **D5:** the level alone gives "normal" at most. 60 minutes at 90 percent or more give "high stress", counted by the two-readings rule of package 2.
- **D6:** the stress card's "Confidence" becomes "Data available".

**Done when** the unit tests of `BatteryDecisionEngineTest` state the new rule, and `docs/model-documentation.md` matches it.

## Gate

The test phone, 14 days of normal use, the app opened on day 1 and day 14 only. The owner notes each charge. Write into `docs/device-compatibility.md`:

- charges made, charges recorded, charges the app itself reported as not seen;
- the day on which Android restricted the app, if it did;
- the spread of gauge capacity across the recorded sessions.

The stage passes when the app recorded or reported every charge, and the spread is within the number the stage 0 gate fixed.
