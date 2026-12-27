# Todo Reminder

A minimalist, offline-first Android reminder and alarm app built with Kotlin, Jetpack Compose, and Material 3. Todo Reminder focuses on reliable exact alarms, flexible repeat schedules, and a clean day-grouped timeline without accounts, ads, or cloud sync.

## Features

- **Flexible Repeat Schedules**: Create one-time reminders, hourly intervals (every 1–168 hours), or daily intervals (every 1–365 days).
- **Active Hours Window**: Restrict hourly reminders to a daytime or overnight window (for example, `08:00–22:00`) so alarms stay quiet while you sleep.
- **Pre-Alerts & Snooze**: Configure default and per-reminder pre-alert notifications (off, 5m, 10m, 15m, or 30m) and quick snooze durations (5m, 10m, 15m, or 30m).
- **Full-Screen Lock-Screen Alarm**: Rings using a dedicated foreground service (`AlarmRingingService`) and lock-screen activity (`AlarmRingingActivity`) with ringtone audio, vibration, Dismiss, and quick Snooze controls.
- **Day-Grouped Timeline**: Organizes active reminders under **Overdue**, **Today**, **Tomorrow**, and upcoming day sections, with a collapsible **Paused** section and swipe-to-delete with undo.
- **Automatic Rescheduling**: Re-registers active alarms automatically after device reboot, system time or timezone changes, app updates, and exact-alarm permission changes (`BootAndTimeChangeReceiver`).
- **Permissions & Setup Sheet**: Check and jump directly to system settings for Notifications, Lock-screen alarm, Exact alarms, and Unrestricted battery optimization, plus trigger a 5-second test alarm to verify delivery.
- **Appearance Customization**: Choose System, Light, or Dark theme, pick from 8 minimalist accent palettes (Indigo, Teal, Sage, Terracotta, Rose, Amber, Lavender, Graphite), or enable Material You dynamic color on Android 12+.
- **Local Offline Storage**: Persists reminders and preferences on-device using Jetpack DataStore and `kotlinx.serialization`.

## Download & Install

1. Download the latest `todo-reminder-<version>.apk` from the [Releases](https://github.com/stesproject/todo-reminder-app/releases) page.
2. Open the APK on your Android device (Android 8.0 / API 26 or newer).
3. Allow installation from your browser or file manager if prompted.
4. Open **Todo Reminder** and review the **Permissions** section in Settings to enable notifications, lock-screen alarms, exact alarms, and unrestricted battery usage.

## Tech Stack & Requirements

- **Language**: Kotlin 2.3
- **UI**: Jetpack Compose & Material 3
- **Navigation**: AndroidX Navigation 3
- **Persistence**: AndroidX DataStore & `kotlinx.serialization` (JSON)
- **Android SDK**: `minSdk = 26` (Android 8.0), `compileSdk = 37`, `targetSdk = 37`
- **Build Environment**: JDK 21 to run Gradle (project compiles with a JDK 17 toolchain)

## Building Locally

Run unit tests:

```bash
./gradlew testDebugUnitTest
```

Build a debug APK:

```bash
./gradlew assembleDebug
```

Build a release APK:

```bash
./gradlew assembleRelease
```

You can also override the version metadata at build time:

```bash
./gradlew assembleRelease -PappVersionName=1.0.0 -PappVersionCode=10000
```

## Automated Releases

Pushing a version tag (matching `v*` or `[0-9]*`) triggers the [Release APK](.github/workflows/release.yml) GitHub Actions workflow. The workflow:

1. Derives `versionName` and `versionCode` from the pushed git tag.
2. Runs `./gradlew testDebugUnitTest assembleRelease`.
3. Packages the APK as `todo-reminder-<tag>.apk`.
4. Creates (or updates) a GitHub Release named `Todo Reminder <tag>` with auto-generated release notes and attaches the downloadable APK.

To publish a new release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

### Optional Release Signing Secrets

If you want consistent update signatures across releases, configure these four repository secrets in **Settings → Secrets and variables → Actions**:

- `RELEASE_KEYSTORE_BASE64`: Base64-encoded contents of your `.jks` or `.keystore` file.
- `RELEASE_KEYSTORE_PASSWORD`: Password for the keystore.
- `RELEASE_KEY_ALIAS`: Alias of the signing key.
- `RELEASE_KEY_PASSWORD`: Password for the signing key.

If these secrets are not configured, release builds fall back to the default debug keystore so the generated APK remains signed and installable. Note that GitHub-hosted runners generate an ephemeral debug key per run, so configuring the release secrets is recommended if users upgrade in place without uninstalling first.
