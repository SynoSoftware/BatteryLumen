# Stage 0: gauge test

**Purpose.** Learn what the fuel gauge of the test phone reports, before any health work. The result decides how health is shown on that phone, and which check the app runs by itself on every other phone.

**The test phone** is the owner's Samsung Galaxy S22, the only one. The owner's PC has no `adb` and the phone stays unconnected, so every step works through the phone alone.

## Steps

### 1. Deliver the build to the phone

The owner cannot compile, so GitHub builds the debug app and the phone downloads it.

- The CI workflow keeps the debug APK of each `check.ps1` run where the phone's browser can download it.
- Every build is signed with one fixed key that only the owner's GitHub holds, so a newer build installs over the older one and keeps its data.

The build is the file of the GitHub release `test-build`: <https://github.com/SynoSoftware/BatteryLumen/releases/tag/test-build>. Each successful `check.ps1` run replaces it. The key is the repository secrets `TEST_KEYSTORE` and `TEST_KEYSTORE_PASSWORD`; no other copy exists.

**Done when** the owner installs a second build over the first on the test phone, and a value saved in the first build is still there.

### 2. Build the logger

A logger in the debug build only (`app/src/debug`), so the release app holds none of it.

- It writes one line at every battery broadcast, for a whole charge with the screen off. A foreground service that the person starts with a button is the way Android allows; a debug build needs no store review for it.
- Each line holds: time, level, scale, status, plugged type, charge counter, current now, current average, energy counter, voltage, temperature, system health flag, cycle count, `EXTRA_CHARGING_STATUS`, and the result of `getIntProperty(10)`. A value the phone refuses or does not give is written as empty, never as 0.
- The first line of each file holds the phone's maker, model, Android version, and the capacity that `com.android.internal.os.PowerProfile` returns, or empty when Android refuses it.
- One button hands the file to the system's share dialog, so the owner can send it to the PC.

**Done when** GitHub builds it, and one charge on the test phone, screen off, gives a file whose first and last lines are within one minute of the plug-in and the unplug, and which holds every level between its start and end level.

### 3. Record the charges (the owner)

1. Three charges of 30 percent or more with the wall charger. One of them runs from under 40 percent to 100 and stays plugged in for 30 minutes more.
2. One charge during heavy use, to see a paused or throttled charge.
3. Two reference values: the design capacity from Samsung's data sheet for the exact model, and the battery figures that the phone's own settings or the Samsung Members diagnostics show.

**Done when** the four log files and the two reference values are in the repository's `docs/device-logs` folder, or a note says that the phone gives a value nowhere.

### 4. Analyse the logs

Work out and write down:

| Question | How | Result |
|---|---|---|
| Does the phone report a charge counter? | Present, changing, positive | yes, no, or not plausible |
| Unit of the current | Typical size while charging: hundreds of thousands means microamperes, hundreds to thousands means milliamperes | unit and sign |
| Does the counter count real charge? | Counter change over a charge against current added up over the same time | agreement in percent |
| Gauge capacity by level | Counter ÷ level at each level from 50 percent up | value and spread |
| Gauge capacity by session | Counter change ÷ level change for each charge | value and spread across charges |
| Gauge kind | Compare gauge capacity with the design capacity and the phone's own figures | learning, echo, or cannot tell, with the figures behind it |
| Scale | Gauge capacity ÷ design capacity | a value near 0.5 or 2 means a scale error |
| Broadcast spacing | The longest time between two broadcasts while the level was rising | seconds |
| Top of charge | Time between the first reading at 100 percent and the current falling to near zero | minutes |
| Paused charge | Status values seen while plugged in, and `EXTRA_CHARGING_STATUS` values | list |
| Android health value | `getIntProperty(10)` | value, or not given |
| Design capacity from the phone | The `PowerProfile` value against the data sheet | match, wrong, or refused |

**Done when** `docs/device-compatibility.md` holds the test phone's row with every result filled, each with the numbers that support it.

### 5. Write the self-check for unverified phones

One phone proves one phone. On every other model the app must judge its own gauge. From the logs, write the checks an installed app can run alone, each with the result that fails it:

- gauge capacity that equals the design capacity within 1 percent in every session means "probably does not track wear";
- counter change against current added up over a monitored session shows whether the counter counts real charge;
- a current outside the plausible range for its unit means the unit is the other one;
- gauge capacity near half or double the design capacity means a scale error.

**Done when** each check states its inputs, its pass and fail values, and the sentence the person reads for each result, and the test phone's logs give the expected result for each.

## Gate

The owner reads the row and rules how health is shown:

- **On the test phone,** by its gauge kind: health labelled Estimated for a learning gauge; the capacity figure with "This phone probably does not track battery wear" for an echo gauge.
- **On every other phone,** by the self-check of step 5, with the line "Not verified on this model" until a log of that model is in `docs/device-compatibility.md`.

The gate also closes decision D8 and fixes three numbers that stage 1 needs:

- the largest spread of gauge capacity across the charges of the test phone;
- the counter-against-current agreement that counts as "real charge";
- the broadcast spacing: twice the longest gap seen. A session with no longer gap is monitored.
