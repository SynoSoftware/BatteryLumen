# Battery Lumen

Battery Lumen stores battery readings and charging sessions on device.

The app has four screens: Now, Health, Charges, and Info.

- Now shows how hard charging is on the battery, what to do, and when the alarm rings.
- Health shows an estimated capacity range after 3 charges that count for health.
- Charges lists every charge. Each opens a page with its level and temperature over time.
- Info explains the evidence labels and model thresholds.
- Values are labeled measured, estimated, inferred, or experimental.
- No account, cloud sync, ads, telemetry, or root.

Built with Kotlin, Jetpack Compose, Room, DataStore, WorkManager, and Material 3.

GitHub compiles and tests the working tree, and publishes the test build:

```powershell
pwsh ./check.ps1
```

Docs:

- [Product requirements](specs/battery%20srs.md)
- [UI requirements](specs/ui-ux%20specs.md)
- [Model notes](docs/model-documentation.md)
- [Stored data](docs/data-schema.md)
- [Backlog](docs/backlog/README.md)
