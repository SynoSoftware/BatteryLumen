# Battery Lumen plan: from charging adviser to battery evaluation

**Goal.** A person gets a trustworthy answer to "is my battery still good", and the app records every charge with its screen closed.

**State on 2026-12-26.** Built and compiled on GitHub, and not yet run on a phone:

- stage 0, steps 1 and 2: the test-build delivery and the gauge logger;
- stage 1, every package, with provisional limits where the gauge test has to fix them. The screens copy the approved sketch `sketches/stage-1-health.html`, and `pwsh ./check.ps1 -Pictures` takes pictures of them on an emulator;
- stage 2, packages 2, 3 and 4: the alarm from 50 to 100 percent with its result, the heat warnings, the readings of each charge and the page of a charge;
- stage 3, every package.

The screens of stages 2 and 3 copy the approved sketch `sketches/stage-2-3-screens.html`.

Each stage file marks its packages **Built** or **Open**. The open work waits for the owner's charges with the logger (stage 0, step 3): they decide the provisional limits, the live monitor and the widget.

Work one stage at a time, in the order of "Stages". Open only the file of the stage in work: each gate changes the stages after it.

## What each figure is

Every stage builds on this table. Use these names and labels in code, strings and documents.

| Figure | What it is | Label |
|---|---|---|
| Battery level | The fuel gauge's own estimate, in whole percent | Measured |
| Charge counter | The charge the gauge believes is left, or the level multiplied by a stored capacity | Measured |
| **Gauge capacity** | Charge counter ÷ level, or counter change ÷ level change. Both give the gauge's stored full capacity, so they are one piece of evidence | Estimated, "reported by the phone's fuel gauge" |
| Health percent | Gauge capacity ÷ the design capacity the person confirmed | Estimated |
| Trend | How the gauge's belief changes over months | Estimated |
| Cycle count | The gauge's count of full charge cycles, API 34 and later | Measured |
| Android health value | Android's own health percent, on phones that give it | Reported by Android |
| Stress level | A policy judgment from temperature, level and time | Inferred |
| Time to target | The level's speed, extended forward | Estimated |

The fuel gauge is the chip that estimates the charge in the battery. The app cannot measure the cell; it reads the gauge. A gauge is one of two kinds:

- **Learning gauge:** it corrects its stored capacity as the battery ages. Gauge capacity then follows the real battery, with a delay.
- **Echo gauge:** it returns the level multiplied by a fixed stored capacity. Gauge capacity then echoes that number, and a worn battery shows about 100% health.

## Terms

The words of the product are in `../GLOSSARY.md`. These are the words of the plan:

- **Partial answer:** show the part that is known and name what is missing, in place of "unknown" or an empty state.
- **Gate:** the measured result that ends a stage and decides the next one.
- **Test phone:** the owner's Samsung Galaxy S22, the only phone the plan is tested on. It is never connected to the PC.
- **Unverified phone:** every other model. The app judges its gauge with the self-check of stage 0 and says "Not verified on this model".

## Stages

| Stage | File | The person gets | Gate |
|---|---|---|---|
| 0. Gauge test | [plan/stage 0 gauge test.md](plan/stage%200%20gauge%20test.md) | Nothing yet. The owner learns what the test phone's gauge reports | The test phone's results row, the self-check for unverified phones, and the owner's ruling on how health is shown |
| 1. Honest screen and recording | [plan/stage 1 recording.md](plan/stage%201%20recording.md) | What this phone reports, a first capacity figure, every charge recorded, an alarm a few minutes late at most | 14 days of normal use on the test phone: charges recorded against charges made, and the spread of gauge capacity |
| 2. Alarm and evidence | [plan/stage 2 alarm and evidence.md](plan/stage%202%20alarm%20and%20evidence.md) | An alarm on time, a session detail view, a reason for each weak session | On the test phone the alarm arrives before the level is 3 percent past the target |
| 3. Conclusions | [plan/stage 3 conclusions.md](plan/stage%203%20conclusions.md) | A trend in words, export, a useful screen off the charger | Each package's own check |

The stage 1 gate is the test of the product. When it fails, the kill criteria of `battery srs.md` section 32 apply, and stages 2 and 3 are planned again.

## Rules for every stage

- **One recorder.** Every reading enters through `ChargeRecorder.record`, whichever component took it.
- **Partial answer** on every screen and in every notification.
- **Claims.** `docs/unsupported-claims.md` and `battery srs.md` section 7 own what the app may claim and how each figure is labelled.
- **Sketch.** A package marked "Sketch" gets a sketch that the owner approves before its code.
- **Verification.** `pwsh ./check.ps1` has GitHub compile and run the unit tests. A check that names a phone is run by the owner on that phone, and stays "not verified" until then.
- **Platform facts** stand beside the package that depends on them, each marked "read from the Android pages" or "to test on a phone". The pages, read on 2026-12-26: [implicit broadcast exceptions](https://developer.android.com/guide/components/broadcast-exceptions), [BatteryManager](https://developer.android.com/reference/android/os/BatteryManager), [App Standby Buckets](https://developer.android.com/topic/performance/appstandby), [power management limits](https://developer.android.com/topic/performance/power/power-details), [foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types), [background start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start).

## Decisions for the owner

On 2026-12-26 the owner said to build all stages without stopping. D1, D2, D3, D5 and D6 were built as recommended, and the owner can still reverse each. D7 and the Settings row of D4 are built as the owner approved them in the sketch. The widget of D4, D8 and D9 are open.

| # | Decision | Recommendation | Blocks |
|---|---|---|---|
| D1 | Background recording on by default. `docs/known-limitations.md` says opt-in | On, with one line on first start and one switch | Stage 1 |
| D2 | Bring WorkManager back | Yes. The "device is charging" job condition has no other API | Stage 1 |
| D3 | Sessions needed before health from sessions is shown: 3 or 5 | 3. The day-one figure of stage 1 covers the first days | Stage 1 |
| D4 | Ways to keep recording alive for a person who rarely opens the app: a switch to "unrestricted" battery use, a home-screen widget, or both | The switch in stage 1. The widget only when the stage 1 gate shows lost charges | Stage 1 |
| D5 | "High stress" at 90% while charging, as `battery algorithm.md` says, or "normal" until time at that level passes | Time-based. Aging at high charge depends on hours, and every full charge passes 90% | Stage 1 |
| D6 | The word "Confidence" on the stress card. It counts which inputs exist; it reads as "the risk is certain" | Rename to "Data available" | Stage 1 |
| D7 | Verdict words for health: "holds its charge well" from 80%, "worn" from 70%, "consider a replacement" below | Show them. A range that crosses a line gets the milder word, as the approved sketch says | Stage 1 |
| D8 | Offer a design capacity read from a non-public Android class | Try it in stage 0. Keep it when it returns the data-sheet value on the test phone | Stage 1 |
| D9 | Distribution: Google Play, F-Droid or both | Matters only when stage 2 builds the live monitor, which needs a Play review | Stage 2 |

## Parked

- **Slope method for capacity** (least squares over the readings at each level change). It removes the whole-percent rounding error, which the median over sessions already averages. Take it up when stage 0 shows that this error is the larger part of the spread.
- **Discharge side** (sessions on battery, time remaining). Its capacity points come from the same gauge, so they add points and no independent evidence. On battery, Android delays the job most.
- **Plug-in reminder notification.** Replaced by the predicted alarm of stage 1.
- **Experimental metrics switch.** Removed on 2026-12-26. It returns with the first experimental metric.

## Where the documents disagree

- **Sessions needed.** `battery algorithm.md` and the code say 3. `ui-ux specs.md` and `docs/backlog` say 5. D3 settles it.
- **Background work.** `battery srs.md` says the MVP "must not depend on always-on background monitoring". The job of stage 1 is one short run every few minutes while charging. Without it the MVP items for data collection, alarm, capacity and health do not work in real use.
- **`docs/backlog/README.md`** lists the health estimate, the confidence rules, the capacity trend and the daily summary as "not shipped". They are shipped.
- **Level stress.** `battery algorithm.md` gives "high stress" at 90% while charging with no time condition. D5 settles it.
