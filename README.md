# FocusGuard — App Usage Tracker & Blocker

A private, offline-first Android digital wellbeing app built with **Kotlin**, **Jetpack Compose**, **Material 3 / Material You**, and **Room** (targeting Android 16 / API 36).

## Features
- **Usage Tracking Dashboard:** Daily screen time ring vs. goal, app opens, distractions blocked counter, 7-day trend bar chart, and top used apps breakdown (using accurate `UsageEvents` foreground tracking).
- **Daily App Limits:** Searchable list of all installed apps with real icons, custom daily caps (0 = always blocked, or 5m–4h), live progress bars, and **5-minute warning notifications** before a limit kicks in.
- **Time-Based Schedules:** Block selected apps automatically by time of day & weekdays (including **overnight ranges** like `10:30 PM – 7:00 AM`). Comes with *Work Hours* and *Bedtime Wind-Down* presets.
- **Focus Timer (Quick Block):** Instant 15 / 25 / 45 / 60 / 90-minute focus sprints blocking distracting apps, with completion notifications and session history.
- **Friction & Self-Control:** Calm full-screen block screen with optional **breathing countdown pause** before granting a +5m snooze, **Strict Mode** (no early unlock during scheduled blocks), and **Settings PIN protection**.
- **Essential App Safety:** Phone, Messages, Clock, Settings, and default Launcher are automatically protected so you can never lock yourself out.
- **Permission Health Checklist:** One-tap setup guide for Usage Access, Display over other apps, Notifications, and Battery Optimization.

## Build & Test
```bash
./gradlew testDebugUnitTest
./gradlew assembleRelease
./gradlew bundleRelease
```
