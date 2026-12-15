# Game Turbo

Android gaming hub, real-time hardware telemetry cockpit, per-game focus & audio profile launcher, and reflex/touch sampling lab built with Kotlin, Jetpack Compose, Material 3, and DataStore.

## Core Features

- **Turbo Game Dock (`Space`)**: Scans launchable apps via `<queries>` (Play-policy compliant), lets users pin games/apps, configure per-game Focus DND and media audio profiles, and launch with one tap.
- **Hardware Telemetry (`Telemetry`)**: Live Android RAM (`ActivityManager`), battery & thermal status (`BatteryManager`, `PowerManager`), storage (`StatFs`), display refresh rate & live `Choreographer` FPS, network capabilities, and on-demand TCP RTT ping probe.
- **Profiles & Controls (`Tuning`)**: Real Do Not Disturb access/toggle (`NotificationManager`), system media volume control (`AudioManager`), screen keep-awake & brightness override, and global performance presets.
- **Reflex & Touch Arena (`Arena`)**: Precision nanosecond reaction timer and multi-touch sampling rate visualizer.