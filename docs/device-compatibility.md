# Device Compatibility

Battery Lumen reads Android battery broadcasts and `BatteryManager` properties.

Battery level, charging state, plug type, and timestamps are available on most devices. Temperature, voltage, current, and charge counter depend on the device.

If a device hides current or charge counter, the app still works with level and temperature. The card "What this phone reports" on the Info screen names each value the phone gives, and what the app cannot do without the others.
