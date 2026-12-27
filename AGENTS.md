# Battery Lumen

Battery Lumen is an Android app in Kotlin, Compose and Room. It records each
charge and tells the person whether the battery is still good and what to do
now. Each rule below gives its reason. When the reason does not hold in the case
in front of you, say so in your report.

## What the product promises

People use the app only while they can believe it, so every change keeps these
promises.

- **The app reads the phone's fuel gauge and never measures the battery cell.**
  A capacity or health figure is what the gauge reports, and its text and its
  label (Measured, Estimated, Inferred) say so. Before you write or change a
  figure, an advice, a warning or another claim about the battery, read
  `docs/unsupported-claims.md` and the table "What each figure is" in
  `specs/useful app plan.md`.
- **Everything stays on the phone.** The app has no account, no telemetry and no
  network access, as `docs/privacy-policy.md` tells the person. A permission or
  a library that would change this is the owner's decision.

## Read for the change

- `GLOSSARY.md` gives each concept its one word, and says where the screen and
  the code differ: a "charge" on a screen is a session in the code. Read it
  before you name a type or write a text or a document.
- `docs/model-documentation.md` holds the rules for stress, sessions, capacity,
  health and trend. Read it before you change a rule or a limit, and change it in
  the same change.
- `docs/data-schema.md` holds the stored columns, the settings and the export.
  Read it, and "Stored data" below, before you change any of them.
- `docs/known-limitations.md`, `docs/device-compatibility.md` and
  `docs/privacy-policy.md` tell the person what the app cannot do, what phones
  report and what is stored. Update the one your change makes untrue.
- `specs/sketches/` holds the drawings the owner approved. Before you change a
  screen, read its drawing, then its section in `specs/ui-ux specs.md`. The
  drawing wins where they differ.
- `specs/useful app plan.md` says which work is open and which decisions are
  settled. Read it before planned work, then only the file in `specs/plan/` of
  the stage in work. Its section "Where the documents disagree" settles conflicts
  with the older specs. `docs/backlog/` still lists features that are built, so
  take no open work from it.

## Where the code goes

The app's code is in `app/src/main/java/com/synosoftware/battery/`. Each rule and
each stored fact has one owner, because the screens, the notifications and the
export must give the same answer.

- **`domain/` holds the rules, in pure Kotlin.** It imports nothing from Android
  or from the other packages, so each rule runs in a unit test without a phone.
  Before you write a condition about temperature, level, time or the use of a
  session, find its owner here. `Thresholds.kt` holds the temperature steps that
  the advice, the colours and the graphs share, and `assess` decides whether a
  session counts for health.
- **`data/` reads the phone, stores and notifies.** It imports nothing from
  `ui/`. Every reading enters through `ChargeRecorder.record`, from the open app
  and from the background job alike, because a second path would store a charge
  without its alarm or ring twice. `applyReading` in
  `data/session/SessionReadings.kt` decides what a reading does to a session.
- **`i18n/` turns values into text,** for the screens and the notifications.
- **`ui/` draws.** `BatteryViewModel` joins the data and the rules into
  `BatteryUiState`. A screen shows that state and passes what the person wants to
  one view model function, so a condition that judges the battery belongs in
  `domain/`.
- **`AppContainer.kt` creates the shared objects** and passes each its
  dependencies through the constructor.

**Phones report wrong and missing values.** `BatteryMonitor` turns a value the
phone does not give into `null`, never 0, and `DeviceSignals.kt` decides whether
a given value is plausible. Use both for a new signal, so that a bad value never
shows as a fact about the battery.

**A reading arrives every few seconds while the app is open.** Work over all
charges belongs in `sessionHistory` of `BatteryViewModel`, which runs off the
main thread and only when a session ends or the design capacity changes.

**A failure reaches the person or the caller.** A `catch` that does neither says
why in a comment, because a lost reading or export otherwise goes unnoticed.

**A new library needs a strong reason.** Use Kotlin, AndroidX and the libraries
in `gradle/libs.versions.toml` first, and name in your report what they cannot do.

## Stored data

An app update must open the charges that an earlier build saved: months of them
are the evidence for health and trend, and nobody can record them again.

- **Store readings and derive judgments.** Stress, usefulness and health are
  worked out on read, so a changed rule also corrects the old charges.
- **A changed table takes a new database version.** A version that a check has
  published may already be on the owner's phone, so never change it afterwards.
  1. Raise the version in `BatteryDatabase.kt`, and add the migration to
     `MIGRATIONS` in `BatteryDatabaseMigrations.kt`.
  2. After the check, download the artifact `room-schema` of its CI run and copy
     the new version's file into
     `app/schemas/com.synosoftware.battery.data.session.BatteryDatabase/`. The
     check stays green when this file is missing, so look for it yourself.
- **Saved names stay.** Enum constants, setting keys and columns are stored by
  name, and an unknown enum name is read as its fallback value, so a rename loses
  data without an error. A renamed export column raises `EXPORT_SCHEMA_VERSION`.

## Texts, colours and icons

The task `enforcePolicies` in `app/build.gradle.kts` fails every build that
breaks its rules on text, icons and images. Read its `run` function before you
add one of these, because the failure otherwise costs a whole check.

- **Texts** are string resources, read as `docs/i18n-policy.md` says. Change
  `values`, `values-de`, `values-fr` and `values-pt` under `app/src/main/res/`
  together: no check notices a missing translation, and the person then reads
  English. Outside Compose, use `Context.T`. A count that changes the wording is
  a `<plurals>`. A value or a limit goes in as a numbered placeholder (`%1$s`)
  filled from its constant, so the text follows the rule.
- **Colours** come from the Material theme and `ui/theme/`, where each has a light
  and a dark value. A temperature takes its colour from `ui/theme/Heat.kt`.
  Colour never tells a state alone: a word, a figure or an icon says it too.
- **Icons** are Lucide drawings, as `docs/icon-policy.md` says. Add the name to
  `tools/lucide-icons.txt` and run `tools/sync-lucide-icons.ps1`, which writes the
  drawable.
- **Shared parts** are in `ui/components/`: cards, buttons and evidence labels in
  `SharedComponents.kt`, the parts that all graphs draw in `Graphs.kt`. Look there
  before you draw a new one. A `Canvas` needs a `contentDescription` with the
  graph's answer, because a screen reader finds nothing else in it.

## Naming

Use the shortest name that is clear where it is read, in the words of
`GLOSSARY.md`.

- Take one or two words. Three is a sign to look again, and four needs a
  distinction that no shorter name keeps.
- Leave out what the type, the package or the access path already says:
  `recorder.record(snapshot)`, not `recorder.recordBatterySnapshot(snapshot)`.
- Name what a thing is for, not how it works, where it is stored or which screen
  shows it. `Helper`, `Manager` and `Util` rarely say that.
- A Boolean reads as a fact: `isPluggedIn`, `followsMissedCharge`.
- A number ends with its unit: `gapSec`, `capacityMah`, `currentUa`. Phones mix
  units, and a wrong one is off by a thousand.

Before you finish, judge every name your diff adds or touches by these rules and
fix the ones that fail, except saved names.

## Tests

Add or change a test only when it proves something that reading the code cannot,
and at least one of these holds:

- a rule that several screens share broke, or would break without a sign;
- the defect came back, or the first fix failed;
- the owner can hardly see the behavior on the phone, such as the moment an alarm
  is due or a migration that must keep the saved charges;
- an existing test file covers the behavior with one small case;
- the owner asks for it.

Keep the test narrow and in the pattern of the tests beside it. When it needs new
infrastructure or more work than the change itself, leave it out and report the
behavior as not verified, because a test that costs more than the fix delays the
product.

## Checks

Compile and test on GitHub, never on this PC. The header of `check.ps1` explains
how it works.

| Command | Answers | Takes |
|---|---|---|
| `pwsh ./check.ps1` | Does it compile, do the unit tests pass, did a table change without a new version? | about 4 minutes |
| `pwsh ./check.ps1 -Pictures` | Do the device tests pass (database, migrations, screens), and how does each screen look? | about 9 minutes |

- **A check needs the owner's approval,** although this PC stays free, because it
  takes minutes and pushes to a public repository. Finish the change first, so that
  one check answers every open question. When both commands are needed, start them
  together.
- **Everything a check sends is public,** its logs and pictures included. It sends
  every changed tracked file, other sessions' work too, and leaves untracked files
  out: name each new file of yours with `-Add`, after you made sure that it holds
  no secret and no personal data.
- **Look at the pictures of the screens you changed.** They are in the run's
  artifacts `pictures-<part>`, side by side in the folder `sheets`. A new screen
  state needs its entry in `StatePicturesTest.kt`, or no picture shows it.
- **The phone is the owner's.** A successful `pwsh ./check.ps1` publishes the build
  that the owner installs on a Samsung Galaxy S22, which is never connected to this
  PC. Name in your report what to check on the phone, and call it not verified
  until the owner gives the result.

## Commits

**Owner ruling: every commit is something important that a human reviewer can
read.** One commit holds one feature or one fix, with its texts, documents and
tests. Join small related changes, because a row of tiny commits annoys the
reviewer. Separate unrelated changes, because nobody can review everything at
once.
