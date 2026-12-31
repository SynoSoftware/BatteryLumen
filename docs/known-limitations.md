# Known Limitations

With the app closed, a background job reads the battery every few minutes while the phone charges. The switch "Record charges" in Settings turns it off; no alarm then comes while the app is closed. Android stops the job for an app that is not opened for 8 days, and charges are then missed. The battery use "Unrestricted" in Android's settings for the app prevents that. The app sees a missed charge only by the higher level afterwards, and cannot see whether Android stopped the job.

Target alerts with the app closed come from that job, so they can be minutes late.

Device support varies for current, charge counter, voltage, and temperature.

The capacity figure is the one the phone's fuel gauge reports. It is not a measurement of the battery cell, and a gauge that does not track wear shows a worn battery as new.

Health shows a capacity from the first useful session on, and before it the capacity of the reading now, at a level of 50 percent or more. A range and a verdict need 3 useful sessions, and a trend needs 6 like ones over 60 days. The limits that put a figure in doubt are provisional until the gauge test. Battery Lumen cannot stop charging unless the device or platform supports it.

The charges are on this phone only. They are gone when the phone is lost or reset, or the app is uninstalled, and the app cannot read an exported file back. Android copies them only when the person moves directly from the old phone to a new one, and not on Android 8.

The background recording, the alarm and the heat warnings with the app closed, and the export are compiled and unit-tested. They are not yet run on a phone.
