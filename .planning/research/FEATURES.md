# Feature Research: Cheguei v1.1 (Fones, Agenda, Auto-Update & Release)

**Domain:** Offline-first Android commuter location alarm utility (v1.1 incremental milestone)
**Researched:** 2026-12-29
**Confidence:** MEDIUM (verified against official Android platform docs & FOSS distribution patterns via web search)

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist for `AUDIO-01`, `SCHED-01`, `UPD-01`, and `REL-01`. Missing any of these makes the feature feel broken or unsafe on a daily commute.

| Feature | ID | Why Expected | Complexity | Notes |
|---------|----|--------------|------------|-------|
| **Headphone-only routing toggle per alarm** | `AUDIO-01` | Commuters on quiet trains/buses only want audio in their earbuds; speaker-only users want normal alarms | LOW | Add `headphoneOnly: Boolean` to `LocationAlarm` / `AlarmEntity` + toggle chip in `AlarmEditorSheet`. |
| **Wired + Bluetooth (A2DP / BLE Audio) detection** | `AUDIO-01` | Modern commuters use TWS Bluetooth earbuds, USB-C DACs, or 3.5mm jacks interchangeably | MEDIUM | Query `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` for `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_USB_HEADSET`, `TYPE_BLUETOOTH_A2DP`, `TYPE_BLE_HEADSET`; route via `MediaPlayer.setPreferredDevice()` (API 28+). |
| **Automatic speaker fallback on disconnect** | `AUDIO-01` | Earbuds die or fall out mid-nap; silent failure = missed stop | MEDIUM | Register `AudioDeviceCallback` in `AlarmAudioController` during playback. If all headphone outputs disconnect, call `setPreferredDevice(null)` (and fall back to speaker + vibration) so the user still wakes up. |
| **Weekday & time-window picker** | `SCHED-01` | Commutes happen on predictable days (e.g., Seg–Sex, 07:00–09:00) | MEDIUM | Store `scheduleDaysMask: Int` (bitmask Mon–Sun), `scheduleStartMinutes: Int?`, `scheduleEndMinutes: Int?`, `scheduleEnabled: Boolean` in `AlarmEntity` (Room migration 1→2). Humanized UI in `AlarmEditorSheet` ("Dias e horário"). |
| **Automatic arm & disarm at window boundaries** | `SCHED-01` | Users expect scheduled alarms to start/stop monitoring without opening the app | HIGH | `AlarmManager.setExactAndAllowWhileIdle()` (with `SCHEDULE_EXACT_ALARM` check on API 31+) grants the Android 12–14+ background exemption to call `startForegroundService(LocationMonitorService)`. Disarm boundary stops monitoring if the alarm was armed by schedule. |
| **Reboot schedule restoration** | `SCHED-01` | `AlarmManager` alarms are wiped on device reboot; phone restarts overnight would break morning commutes | LOW | `BOOT_COMPLETED` `BroadcastReceiver` reschedules all enabled `scheduleEnabled` alarms from Room. |
| **24h-throttled GitHub Releases check + manual check** | `UPD-01` | Sideloaded APK users need a way to get fixes without Play Store, without spamming network on every launch | LOW | Query `https://api.github.com/repos/{owner}/{repo}/releases/latest`, compare `tag_name` semver vs `BuildConfig.VERSION_NAME`, persist `lastUpdateCheckMillis` in `PreferencesDataStore` (max 1x/24h automatic), plus manual *"Verificar atualizações"* button. |
| **In-app APK download with progress & SHA-256 verification** | `UPD-01` | Users won't trust or wait blindly for an opaque download; corrupted APKs fail to parse | MEDIUM | Stream `.apk` to `context.cacheDir/updates/`, expose download progress `StateFlow`, verify SHA-256 against release `checksum.txt` asset before prompting install. |
| **Android 8+ install permission & `FileProvider` handoff** | `UPD-01` | Android blocks `ACTION_VIEW` APK installs unless `REQUEST_INSTALL_PACKAGES` + `FileProvider` are handled | MEDIUM | Check `packageManager.canRequestPackageInstalls()`; if false, explain calmly and route to `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`. Launch installer via `FileProvider.getUriForFile()` with `FLAG_GRANT_READ_URI_PERMISSION`. |
| **Fixed release keystore outside Git** | `REL-01` | Android rejects in-place APK updates (`UPD-01`) if the signing certificate changes between builds | LOW | Configure `signingConfigs.release` in `app/build.gradle.kts` reading `keystore.properties` (gitignored) pointing to an external `.jks` file. |
| **Reproducible local release & `checksum.txt` publish script** | `REL-01` | Guarantees every GitHub Release has both the signed APK and matching SHA-256 asset expected by `UPD-01` | LOW | Local shell script running `./gradlew assembleRelease`, `sha256sum`, and `gh release create` with both artifacts attached. |

### Differentiators (Competitive Advantage)

Features that align with Cheguei's calm, humanized commuter design and zero-backend philosophy.

| Feature | ID | Value Proposition | Complexity | Notes |
|---------|----|-------------------|------------|-------|
| **Clear "Fones conectados / Fallback no alto-falante" reassurance copy** | `AUDIO-01` | Eliminates social anxiety on public transit ("Will this blast the train?") without technical audio jargon | LOW | In `AlarmEditorSheet`, show live headphone status subtitle when toggling `headphoneOnly` (e.g., *"Tocará só nos fones; se desconectar, usa o alto-falante"*). |
| **Gentle speaker fallback ramp** | `AUDIO-01` | If earbuds disconnect while asleep, preserves Cheguei's 6s fade-in (`AlarmAudioController`) instead of a jarring full-volume blast | LOW | Reuse existing `AlarmAudioController` fade-in curve when `setPreferredDevice(null)` triggers on disconnect. |
| **Humanized schedule presets & inline Home summary** | `SCHED-01` | Avoids robotic cron/table UIs; commuters pick *"Seg a Sex"* or *"Todo dia"* in one tap | LOW | Quick-select chips (*Seg–Sex*, *Fins de semana*) in `AlarmEditorSheet` and compact subtitle on `HomeScreen` (e.g., *"Seg–Sex · 07:00–09:00"*). |
| **Manual override & one-tap skip respect** | `SCHED-01` | If user manually stops monitoring during an active window (*"Parar monitoramento"*), the schedule does not immediately re-arm and fight them | MEDIUM | Track `manuallyDisarmedUntilMillis` or `armedBySchedule` flag so user intent always wins over automation. |
| **Zero-nag calm update banner** | `UPD-01` | Never blocks the user from arming an alarm when they are rushing onto a bus | LOW | Non-blocking card/pill on `HomeScreen` (*"Nova versão v1.1.0 disponível"*) with dismiss/later option; never a forced modal on startup. |

### Anti-Features (Commonly Requested, Often Problematic)

Features that seem appealing on paper but undermine reliability, calm UX, or Cheguei's zero-backend / sideload-first architecture.

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| **Silent-only failure when headphones disconnect** | "I strictly never want speaker noise in public" | If Bluetooth earbuds run out of battery or fall out while sleeping, a silent alarm guarantees a missed stop—violating Cheguei's Core Value | Automatic fallback to speaker (with existing 6s fade-in) + vibration (`AUDIO-01`). |
| **`WorkManager` for scheduled alarm arming** | Avoids `SCHEDULE_EXACT_ALARM` permission | `WorkManager` has a minimum 15-minute periodicity and defers execution during Doze mode; commuters would miss their morning window start | `AlarmManager.setExactAndAllowWhileIdle()` with exact-alarm permission check + `BootReceiver`. |
| **Auto-downloading APKs in background on app launch** | "Feels seamless like Play Store" | Wastes mobile data on a commuter's train ride and fills `cacheDir` without consent | Check lightweight JSON metadata only (max 1x/24h), then download APK only on explicit user tap. |
| **Google Play `REQUEST_INSTALL_PACKAGES` submission** | "Put the self-updater on Play Store too" | Google Play policy strictly prohibits `REQUEST_INSTALL_PACKAGES` for self-updating utility apps and rejects builds | Keep `UPD-01` + `REL-01` scoped to direct GitHub Releases sideload distribution (or separate flavor if Play Store is ever targeted). |
| **Shizuku / Root silent install integration** | Bypasses Android's system package installer confirmation sheet | Adds brittle third-party IPC dependencies and security surface for minimal gain in a personal/portfolio app | Standard `FileProvider` + `Intent.ACTION_VIEW` system installer prompt. |
| **Calendar / holiday API sync for schedules** | "Skip national holidays automatically" | Adds `READ_CALENDAR` permission or external API dependencies, violating offline-first & minimal-permission principles | Simple 1-tap toggle or manual disarm when off work. |
| **Committing `.jks` keystore or passwords to Git** | "Convenient for CI/CD" | Exposes signing identity publicly on GitHub, allowing anyone to sign malicious updates that pass `UPD-01` signature checks | Keep `.jks` and `keystore.properties` strictly outside Git (`REL-01`). |

## Feature Dependencies

```
[REL-01: Fixed Keystore + gh release + checksum.txt]
    └──enables──> [UPD-01: GitHub Releases Auto-Update + SHA-256 + FileProvider]

[AUDIO-01: Headphone Routing + Fallback]
    ├──extends──> [v1.0 AlarmAudioController]
    └──extends──> [v1.0 LocationAlarm / AlarmEntity / AlarmEditorSheet]

[SCHED-01: Recurring Weekday/Time-Window]
    ├──requires──> [Room Migration v1→v2 (AlarmEntity + ChegueiDatabase)]
    ├──extends──> [v1.0 LocationServiceController & LocationMonitorService]
    └──extends──> [v1.0 AlarmEditorSheet & HomeScreen]

[UPD-01: In-App Auto-Update]
    └──extends──> [v1.0 PreferencesDataStore & HomeScreen]
```

### Dependency Notes

- **`UPD-01` depends on `REL-01`:** Android's package installer refuses to update an installed APK if the new APK's signing certificate differs from the installed one, and `UPD-01`'s SHA-256 check depends on `REL-01` uploading a matching `checksum.txt` asset alongside the release `.apk`.
- **`AUDIO-01` and `SCHED-01` share a Room schema migration:** Both add fields to `AlarmEntity` (`headphoneOnly`, `scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`). Combining them into a single clean Room `Migration(1, 2)` avoids redundant database version bumps.
- **`SCHED-01` relies on v1.0 `LocationServiceController`:** Rather than duplicating `LocationMonitorService` start/stop logic, the `BroadcastReceiver` triggered by `AlarmManager` delegates to `LocationServiceController` (preserving the single `StateFlow` `MonitorStateHolder` truth).
- **Android 12–14+ `SCHEDULE_EXACT_ALARM` constraint:** `SCHED-01` requires `AlarmManager.canScheduleExactAlarms()` verification + Just-in-Time `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` prompt when the user enables a schedule, otherwise `startForegroundService()` from the background will throw `ForegroundServiceStartNotAllowedException`.

## Milestone v1.1 Definition

### Include in v1.1

- [x] **`AUDIO-01`:** Per-alarm `headphoneOnly` toggle, `AudioManager.getDevices()` + `MediaPlayer.setPreferredDevice()` (API 28+), and `AudioDeviceCallback` automatic speaker fallback.
- [x] **`SCHED-01`:** Weekday bitmask + start/end time window in `AlarmEditorSheet`, `AlarmManager.setExactAndAllowWhileIdle()` arm/disarm scheduling, `BOOT_COMPLETED` restoration, and manual-override respect.
- [x] **`UPD-01`:** GitHub `releases/latest` check (24h `PreferencesDataStore` throttle + manual button), streaming download to `cacheDir`, SHA-256 verification, `canRequestPackageInstalls()` flow, and `FileProvider` install.
- [x] **`REL-01`:** External `.jks` signing config (`keystore.properties` gitignored) + local publish script (`./gradlew assembleRelease` + `sha256sum` + `gh release create`).

### Defer to v2+

- **Dead-reckoning / tunnel trajectory estimation (`LOC-V2-01`):** Already deferred in `PROJECT.md`; requires inertial sensor calibration.
- **Multi-stop / chained transfer alarms:** High UI & state-machine complexity; single-destination alarms cover primary commute use cases.
- **Time failsafe backup timer:** Useful edge case, but adds extra configuration clutter to `AlarmEditorSheet` — evaluate after v1.1 daily commute feedback.

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| `REL-01` Fixed keystore + publish script | HIGH (enables safe upgrades) | LOW | P1 |
| `AUDIO-01` Headphone-only routing + fallback | HIGH (core commuter pain point) | MEDIUM | P1 |
| `SCHED-01` Weekday/time-window auto-arm/disarm | HIGH (eliminates daily manual arming) | HIGH | P1 |
| `UPD-01` GitHub Releases in-app updater | MEDIUM (convenience for sideloaders) | MEDIUM | P1 |

## Competitor Feature Analysis

| Feature | Generic Geofence Apps (e.g., *DestMate*, *LocReminder*) | FOSS Sideload Updaters (e.g., *Obtainium*) | Cheguei v1.1 Approach |
|---------|---------------------------------------------------------|--------------------------------------------|-----------------------|
| **Headphone Audio Routing** | Rare; most blast speaker or rely on system media volume | N/A | Explicit per-alarm `headphoneOnly` toggle + `setPreferredDevice()` + `AudioDeviceCallback` speaker fallback with 6s fade-in. |
| **Commute Scheduling** | Often absent or buried in complex rule builders | N/A | Simple weekday chips + start/end time window in `AlarmEditorSheet`, backed by exact `AlarmManager` + `BOOT_COMPLETED`. |
| **Self-Updating** | Play Store only (ads/IAPs) | Full external meta-manager with regex asset rules & optional Shizuku | Lightweight built-in GitHub `releases/latest` check (24h throttle), SHA-256 verification, and calm non-blocking Home banner. |

## Sources

- Android Developers: `AudioManager.getDevices()`, `AudioDeviceCallback`, `MediaPlayer.setPreferredDevice()` (API 28+ routing) — verified via WebSearch (MEDIUM confidence)
- Android Developers: Background Foreground Service start restrictions & `SCHEDULE_EXACT_ALARM` exemption on Android 12–14+ — verified via WebSearch (MEDIUM confidence)
- Android Developers & FOSS Sideloading Patterns: `FileProvider`, `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()`, SHA-256 verification, and GitHub Releases updater UX — verified via WebSearch (MEDIUM confidence)
- Commuter location-alarm UX patterns (*Don't Miss the Stop*, *DestMate*, *LocReminder*) — verified via WebSearch (MEDIUM confidence)

---
*Feature research for: Cheguei v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)*
*Researched: 2026-12-29*
