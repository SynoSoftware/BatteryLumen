# Stage 2: alarm and evidence

**Purpose.** The alarm arrives on time, and a person can inspect why the app trusts a session or not.

**Before you start.** Stage 1's gate has passed. `docs/device-compatibility.md` holds the test phone's alarm delay and recorded-charge counts.

## 1. The live monitor, where the predicted alarm is late

Build this package when, on the test phone in stage 1, the predicted alarm arrived with the level 3 percent or more past the target. Otherwise mark it "not needed" in `../useful app plan.md` and go to package 2.

**Rules.**

1. A foreground service takes a reading at each battery broadcast while the phone is plugged in, and stops at the unplug. Its sessions are monitored.
2. It shows one quiet ongoing notification: "Charging · 62% · alarm at 85% · about 18 min".
3. It starts from the button "Set alarm for 85%" on the Now screen. On a phone where the person set battery use to unrestricted, the recorder job of stage 1 also starts it at plug-in.
4. The recorder job stays the fallback: when Android stops the service, the next job run continues the same session.

**Platform facts, read from the Android pages:** an app in the background starts a foreground service only after a user action on its screen or notification, or when the person turned battery optimization off for it; from API 34 the service declares a type, and `specialUse` is the type for this work, with a manifest property and a Google Play review (D9).

**Sketch:** the target card with the alarm button and its armed state.

**Done when** on the test phone, phone locked, the notification arrives before the level is 3 percent past the target.

## 2. Targets and warnings

**Built.** `ChargeRecorder` owns what follows from a reading: it stores it, rings, warns, and keeps what became of the alarm.

1. A target from 50 to 100 in steps of 5, set on the Now screen. An alarm set at or below the present level stays silent.
2. Sound and vibration belong to the notification channel. Settings links to the channel's system page.
3. The warnings of `ui-ux specs.md` section 9 (hot while charging, warm and near full for a long time, severe heat) are sent at most once per session each, after the person turned them on.

**Done when** a unit test shows each warning fires once in a session that meets its condition three times.

## 3. Readings kept for each session

**Built,** in database version 6 together with the stage 1 columns.

**Rules.** Store the readings of a session in `charge_samples`: time, level, charge counter, temperature, current, voltage. At most one per 30 seconds, and always the first reading at each new level. Readings older than 90 days are deleted; sessions stay.

**Data.** A new table and a migration that only adds it. Only a build writes the schema file of a new version: download it from the CI run's `room-schema` artifact into `app/schemas`.

**Done when** the migration test opens a database of the version before and finds every session unchanged.

## 4. Session detail

**Outcome.** A tap on a charge shows what happened.

**Built.**

**Rules.**

1. The list holds every session, grouped by day, in a lazy list.
2. A session opens a detail view: level and temperature over time, the charger type, the times near full and hot, how it was recorded (monitored or sampled), and its gauge capacity.
3. The page says how far apart the readings lie, in place of a second drawing style for a sampled session.
4. A weak session names the condition it failed, with its limit: "Not used, gain below 30%". `assess` returns the flaw, and the screen adds no rule.

**Sketch:** the list and the detail view, in `../sketches/stage-2-3-screens.html`, approved on 2026-12-26.

**Done when** a screen test shows a distinct reason line for each `SessionFlaw`.

## 5. Widget, when D4 says so

A small home-screen widget with level, stress word and health. Android exempts an app with an active widget from the restricted group, and a tap on it counts as use.

**Sketch:** the widget.

## Gate

On the test phone the alarm arrives before the level is 3 percent past the target, by package 1 or by the predicted alarm of stage 1.
