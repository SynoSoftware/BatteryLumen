# Battery Lumen

The app reads the phone's battery, records each charge, and tells the person whether the battery is still good and what to do now. These are its words, for the code, the documents and the screens.

## Language

### Recording

**Reading**:
One set of battery values at one moment.
_Avoid_: telemetry, measurement

**Charge**:
One time on the charger, from its first reading to its last. The code calls it a session, because "charge" is also the energy in the battery.
_Avoid_: ledger entry, cycle, "session" on a screen

**Sampled session**:
A session read every few minutes in the background. Its times near full and hot are known only roughly, so they show with "about".
_Avoid_: estimated session

**Monitored session**:
A session read every few seconds, because the app was open.
_Avoid_: live session

**Missed charge**:
A charge that no reading saw. The app knows of it only because the level rose between two readings.
_Avoid_: lost session, gap

### Health

**Fuel gauge**:
The chip in the phone that estimates the charge in the battery. The app reads the gauge and never measures the cell.
_Avoid_: sensor

**Charge counter**:
The charge that the fuel gauge believes is left in the battery.
_Avoid_: remaining capacity

**Gauge capacity**:
The full capacity that the fuel gauge reports, worked out from the charge counter and the level.
_Avoid_: real capacity, measured capacity

**Capacity when new**:
The capacity of the battery when it was new, as the person entered it. The code calls it the design capacity.
_Avoid_: reference capacity, nominal capacity, "design capacity" on a screen

**Health**:
Gauge capacity as a percent of the capacity when new.
_Avoid_: wear, state of health

**Trend**:
How the gauge capacity changed over months, compared only between like sessions.
_Avoid_: decline, degradation

**Like sessions**:
Sessions with a similar level window and a similar temperature. A gauge reports less in the cold, so summer and winter do not compare.
_Avoid_: valid sessions

### Judging a session

**Used for health**:
Said of a charge that gives a gauge capacity the app trusts. Only these charges feed health and trend. The code calls such a session useful.
_Avoid_: good charge, valid charge, "useful" on a screen

**Weak session**:
A session that is stored and gives no gauge capacity.
_Avoid_: bad session, invalid session

**Flaw**:
The one reason why a session is weak, such as a small gain or a wireless charger.
_Avoid_: error, failure

**Incomplete session**:
A session with a single reading, which tells nothing about the charge.
_Avoid_: weak session

### Advice

**Stress**:
How hard the present temperature, level and time are on the battery. It is a judgment of the app and not a measurement.
_Avoid_: risk, damage, harm

**Alarm**:
The sound at the level where the person wants to unplug. It rings when the level passes that level, so an alarm set at or below the present level stays silent. The app cannot stop the charge. The code calls the level the target.
_Avoid_: limit, charge cap, "target" on a screen

**Heat warning**:
A notification about a hot battery on the charger, or one that stays warm near full. The person turns the warnings on, and each comes at most once in a charge.
_Avoid_: alert

**Charging issue**:
What was hardest on the battery in one charge or one day of charging, or none.
_Avoid_: score, rating

### Phone

**Restricted**:
Android's state for an app that the person has not opened for days. Android then runs its background work about once a day.
_Avoid_: blocked, killed
