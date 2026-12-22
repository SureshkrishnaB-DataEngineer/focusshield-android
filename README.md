# FocusShield

An offline-first Android focus app built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **Room**. When a scheduled task enters its focus window (default: 15 minutes before start until completion or end time), FocusShield monitors the foreground app and presents a full-screen Focus Shield whenever you open a blocked distracting app.

## Features

- **Tasks tab**: Create, edit, complete, delete (with Undo), and clear completed tasks. Tasks show live focus status badges and countdown banners.
- **Focus Apps tab**: Lists installed launcher apps with real icons, category tags, search, blocked-only filter, per-app toggles, and one-tap **Block all popular**.
- **Focus Shield screen**: Full-screen distraction blocker with live focus countdown, **Return to Focus**, **Mark task done**, and a **10-second hold Emergency Unlock** that pauses blocking for 5 minutes and automatically resumes.
- **Background Blocking Engine**:
  - `FocusScheduleCoordinator` schedules wake-ups using `AlarmManager.setAndAllowWhileIdle(...)` so monitoring only runs during active focus windows.
  - `FocusMonitorService` (`FOREGROUND_SERVICE_SPECIAL_USE`) shows a calm ongoing notification and polls `UsageStatsManager` once per second.
  - `FocusBlockerActivity` reuses `FocusShieldScreen` and persists Emergency Pause and completion directly to Room / `SharedPreferences`.
  - `FocusBootReceiver` automatically re-arms schedules after reboot, time/timezone changes, and app updates.
- **Settings tab**: Live permission checks and shortcuts for **Usage Access**, **Display Over Other Apps**, **Protection Notifications** (Android 13+), and **Battery Optimization**, an in-app Android 13+ *"Allow restricted settings"* sideload guide, offline JSON **Backup & restore** (via Storage Access Framework), focus defaults, daily blocked counter, theme switcher (System / Light / Dark), and Focus Shield preview mode.
- **100% Offline**: All tasks, blocked apps, settings, and counters stay strictly on device. Supports Android 13+ Material You monochrome themed launcher icons.

## First-Time Android Setup (Sideloaded APK)

1. Install `app-debug.apk` (or signed `app-release.apk`).
2. Open **Settings** inside FocusShield and grant:
   - **Usage Access**
   - **Display Over Other Apps**
   - **Protection Notifications** (Android 13+)
   - *(Recommended)* Set **Battery Optimization** to **Unrestricted** so alarms and blocking stay reliable.
3. On Android 13+, if Usage Access is greyed out with *"Restricted setting"*: open Android **Settings -> Apps -> FocusShield -> ⋮ (top right) -> Allow restricted settings**, then return and enable Usage Access.

## Development & CI

Requires **JDK 17+** (CI uses JDK 17; OpenJDK 21 also works), **Gradle 8.11.1**, and **Android SDK 35** (see `.agents/environment.json`).

```bash
# Run unit tests, Room DAO tests, coordinator tests & generate Roborazzi screenshots
gradle recordRoborazziDebug --no-daemon --stacktrace

# Build debug APK
gradle assembleDebug --no-daemon --stacktrace
```

Release APK signing in `.github/workflows/android-ci.yml` uses optional GitHub Secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD`.