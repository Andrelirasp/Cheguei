# Architecture Research

**Domain:** Offline-first Android Location Alarm App — Milestone v1.1 (`AUDIO-01`, `SCHED-01`, `UPD-01`, `REL-01`)
**Researched:** 2026-12-29
**Confidence:** MEDIUM

## Standard Architecture

### System Overview

Cheguei v1.1 extends the existing single-module Clean-ish MVVM + Service architecture (`ui/` → `service/` & `data/` → `domain/`) without introducing new third-party runtime dependencies or violating layer isolation (`domain/` stays pure Kotlin; `service/` stays isolated from `ui.debug`).

```
┌───────────────────────────────────────────────────────────────────────────┐
│                                 UI Layer                                  │
├───────────────────────────────────────────────────────────────────────────┤
│  HomeScreen / HomeViewModel          AlarmEditorSheet / EditorViewModel   │
│  ├─ Update banner + manual check     ├─ Headphone-only toggle (AUDIO-01)  │
│  ├─ Schedule badge on alarm cards    ├─ Weekday + time window (SCHED-01)  │
│  └─ FileProvider APK install (UPD-01)└─ Triggers ScheduleCoordinator      │
├───────────────────────────────────────────────────────────────────────────┤
│                           Service & Background                            │
├───────────────────────────────────────────────────────────────────────────┤
│  AlarmAudioController (AUDIO-01)     ScheduleCoordinator + Receiver       │
│  ├─ AudioDeviceCallback              ├─ AlarmManager.setAndAllowWhileIdle │
│  ├─ MediaPlayer.setPreferredDevice   ├─ BOOT_COMPLETED / TIME_CHANGED     │
│  └─ Auto-fallback to speaker         └─ LocationServiceController (API 34+│
│                                         background FGS guard + fallback)  │
├───────────────────────────────────────────────────────────────────────────┤
│                           Data & Update Layer                             │
├───────────────────────────────────────────────────────────────────────────┤
│  ChegueiDatabase (v1 -> v2)          UpdateChecker + ApkDownloader        │
│  ├─ AlarmEntity (+5 columns)         ├─ GitHub releases/latest (URLConn)  │
│  ├─ Explicit Migration(1, 2)         ├─ SHA-256 verification              │
│  └─ PreferencesDataStore (+update)   └─ cacheDir/updates/cheguei.apk      │
├───────────────────────────────────────────────────────────────────────────┤
│                        Domain Layer (Pure Kotlin)                         │
├───────────────────────────────────────────────────────────────────────────┤
│  LocationAlarm (+audio & schedule)   ScheduleEvaluator                    │
│  ├─ headphoneOnly: Boolean           ├─ isWithinWindow(alarm, now)        │
│  └─ Schedule fields / bitmask        └─ nextTransition(alarm, now)        │
└───────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Status | Responsibility | Implementation |
|-----------|--------|----------------|----------------|
| `LocationAlarm` | Modified | Holds `headphoneOnly` flag and schedule fields (`scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`) | Pure Kotlin data class in `domain/model/` |
| `ScheduleEvaluator` | **New** | Pure-Kotlin evaluation of active weekday/time-window (including overnight windows) and next `ARM`/`DISARM` transition timestamp | Pure Kotlin in `domain/schedule/` (JVM-testable) |
| `AlarmEntity` & `ChegueiDatabase` | Modified | Persists new columns in `location_alarms` table; bumps `version = 1` → `2` with exported schema and explicit `Migration(1, 2)` | Room `@Entity`, `DatabaseModule` |
| `PreferencesDataStore` | Modified | Stores `headphoneOnlyDefault`, `lastUpdateCheckEpochMs`, and `dismissedUpdateVersion` | Jetpack DataStore Preferences |
| `AlarmAudioController` | Modified | Routes playback to connected wired/BT/BLE headphones via `AudioDeviceInfo` + `setPreferredDevice()`, monitors `AudioDeviceCallback` for disconnect fallback | `@Singleton` in `service/` |
| `LocationMonitorService` | Modified | Passes `firstTriggered.headphoneOnly` to `alarmAudioController.start(...)` | `ForegroundService` in `service/` |
| `ScheduleCoordinator` | **New** | Computes next transitions via `ScheduleEvaluator` and registers/cancels `AlarmManager` `PendingIntent`s | `@Singleton` in `service/` |
| `AlarmScheduleReceiver` | **New** | Handles `ACTION_SCHEDULE_TRANSITION`, `BOOT_COMPLETED`, `TIME_CHANGED`, `TIMEZONE_CHANGED` via `goAsync()` | `@AndroidEntryPoint BroadcastReceiver` |
| `LocationServiceController` | Modified | Guards `startForegroundService()` against Android 14+ `ForegroundServiceStartNotAllowedException` / `SecurityException` when triggered from background | `@Singleton` in `service/` |
| `MonitoringNotificationHelper` | Modified | Adds fallback notification prompting user to tap and start monitoring if Android 14+ blocks background location FGS start | `@Singleton` in `service/` |
| `UpdateChecker` & `ApkDownloader` | **New** | Queries GitHub `releases/latest` (24h DataStore throttle + manual bypass), downloads APK to `cacheDir/updates/`, validates SHA-256 against `checksum.txt` | `@Singleton` in `data/update/` using `HttpURLConnection` + `org.json` + `MessageDigest` |
| `HomeViewModel` / `HomeScreen` | Modified | Integrates update banner/progress/install (`canRequestPackageInstalls()` + `FileProvider`), manual update button, and schedule badges | Compose + Hilt ViewModel |
| `AlarmEditorViewModel` / `AlarmEditorSheet` | Modified | Integrates `headphoneOnly` toggle and weekday/time-window schedule controls; calls `ScheduleCoordinator` on save/delete | Compose + Hilt ViewModel |
| `app/build.gradle.kts` & `scripts/release.sh` | Modified / **New** | External `keystore.properties` `signingConfig` + local build/checksum/`gh release create` automation | Gradle Kotlin DSL + Bash |

## Recommended Project Structure

Only **new** and **modified** files for v1.1 are shown below:

```
Cheguei/
├── scripts/
│   └── release.sh                              # [NEW] REL-01: assembleRelease + sha256sum + gh release create
├── keystore.properties                         # [NEW, GITIGNORED] REL-01: local signing credentials
├── app/
│   ├── build.gradle.kts                        # [MOD] REL-01: signingConfigs.release (guarded if missing)
│   ├── schemas/.../ChegueiDatabase/
│   │   ├── 1.json                              # Existing v1 schema
│   │   └── 2.json                              # [NEW] SCHED-01 + AUDIO-01 exported Room v2 schema
│   └── src/main/
│       ├── AndroidManifest.xml                 # [MOD] REQUEST_INSTALL_PACKAGES, RECEIVE_BOOT_COMPLETED, FileProvider, AlarmScheduleReceiver
│       ├── res/xml/
│       │   └── file_paths.xml                  # [NEW] UPD-01: <cache-path name="apk_updates" path="updates/" />
│       └── java/dev/carloslira/cheguei/
│           ├── domain/
│           │   ├── model/LocationAlarm.kt      # [MOD] AUDIO-01 + SCHED-01 fields
│           │   └── schedule/
│           │       └── ScheduleEvaluator.kt    # [NEW] SCHED-01 pure-Kotlin window & next-transition math
│           ├── data/
│           │   ├── local/
│           │   │   ├── AlarmEntity.kt          # [MOD] +5 columns
│           │   │   ├── AlarmDao.kt             # [MOD] +getScheduledAlarms()
│           │   │   ├── ChegueiDatabase.kt      # [MOD] version = 2
│           │   │   └── PreferencesDataStore.kt # [MOD] +headphoneOnlyDefault, +lastUpdateCheckEpochMs, +dismissedUpdateVersion
│           │   ├── repository/
│           │   │   └── AlarmRepositoryImpl.kt  # [MOD] map new columns
│           │   └── update/
│           │       ├── UpdateModels.kt         # [NEW] UPD-01 ReleaseInfo, UpdateState
│           │       ├── UpdateChecker.kt        # [NEW] UPD-01 GitHub releases/latest + 24h throttle
│           │       └── ApkDownloader.kt        # [NEW] UPD-01 download to cacheDir + SHA-256 check
│           ├── di/
│           │   └── DatabaseModule.kt           # [MOD] add MIGRATION_1_2
│           ├── service/
│           │   ├── AlarmAudioController.kt     # [MOD] AUDIO-01 headphone routing + AudioDeviceCallback fallback
│           │   ├── LocationMonitorService.kt   # [MOD] pass headphoneOnly to AlarmAudioController
│           │   ├── LocationServiceController.kt# [MOD] Android 14+ background FGS guard + SyncResult
│           │   ├── MonitoringNotificationHelper.kt # [MOD] fallback notification for background schedule arm
│           │   ├── ScheduleCoordinator.kt      # [NEW] SCHED-01 AlarmManager scheduling
│           │   └── AlarmScheduleReceiver.kt    # [NEW] SCHED-01 BroadcastReceiver (transition + boot)
│           └── ui/
│               ├── editor/                     # [MOD] AlarmEditorUiState, ViewModel, Sheet (AUDIO-01 + SCHED-01)
│               └── home/                       # [MOD] HomeUiState, ViewModel, Screen (UPD-01 + SCHED-01 badges)
```

### Structure Rationale

- **Pure Kotlin `domain/schedule/`:** Keeps `ScheduleEvaluator` free of `android.*` imports, matching `PollingPolicy` and `TriggerValidator` so all weekday/overnight-window edge cases run in milliseconds on the JVM (`unitTests.isIncludeAndroidResources = false`).
- **Zero new HTTP/JSON libraries in `data/update/`:** Using `java.net.HttpURLConnection`, `org.json.JSONObject`, and `java.security.MessageDigest` keeps Cheguei's dependency footprint minimal and avoids adding OkHttp/Retrofit solely for a single `releases/latest` endpoint.
- **`service/` vs `ui.debug/` isolation preserved:** All audio routing, scheduling, and receiver logic stays in `service/` and `domain/`; `ui.debug/` remains untouched and isolated.

## Architectural Patterns

### Pattern 1: Headphone Routing with Automatic Speaker Fallback (`AUDIO-01`)

**What:** When `headphoneOnly = true`, `AlarmAudioController` inspects `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` for a wired, Bluetooth A2DP, BLE, or USB headset sink and routes `MediaPlayer` via `setPreferredDevice(device)`. A registered `AudioDeviceCallback` listens for `onAudioDevicesRemoved` during the active alarm session and clears the preferred device (`setPreferredDevice(null)`) if no headphone remains connected, falling back to the device speaker immediately.

**When to use:** Always when `headphoneOnly = true` on `LocationAlarm`.

**Trade-offs:**
- *Pro:* Uses standard Android `AudioRouting` APIs (`minSdk 26` already satisfies `AudioDeviceCallback` API 23+; `setPreferredDevice` is API 28+ on `MediaPlayer`—guard with `Build.VERSION_CODES.P`).
- *Con:* `Ringtone` (the HyperOS/MIUI `SecurityException` fallback in `AlarmAudioController`) does not implement `AudioRouting.setPreferredDevice()`. If `MediaPlayer` fails and `Ringtone` fallback activates, audio plays on the default `USAGE_ALARM` route.

```kotlin
// Inside AlarmAudioController.AndroidAudioPlayer
private fun findConnectedHeadphone(audioManager: AudioManager): AudioDeviceInfo? {
    val headphoneTypes = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
    )
    return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .firstOrNull { it.isSink && it.type in headphoneTypes }
}
```

### Pattern 2: Android 14+ Safe Background Schedule Arming (`SCHED-01`)

**What:** Starting with Android 14 (API 34), a `BroadcastReceiver` triggered in the background by `AlarmManager` **cannot** start a `ForegroundService` with `foregroundServiceType="location"` if the app only holds `ACCESS_FINE_LOCATION` (while-in-use) without `ACCESS_BACKGROUND_LOCATION`—calling `startForegroundService()` throws `ForegroundServiceStartNotAllowedException` / `SecurityException`.

**When to use:** Whenever `AlarmScheduleReceiver` arms an alarm from the background.

**Trade-offs:**
- *Pro:* Preserves Cheguei's locked MVP/v1.1 constraint (**no `ACCESS_BACKGROUND_LOCATION`**) while preventing crashes on Android 14+.
- *Con:* On Android 14+ when the app is killed/backgrounded and lacks battery exemption, arming a scheduled alarm updates Room (`is_enabled = true`) and posts a high-priority *"Horário agendado ativo — Toque para iniciar monitoramento"* notification; one tap opens `MainActivity` (user-visible state), which immediately calls `LocationServiceController.syncMonitoring(true)`. Disarming (`is_enabled = false` + `stopService`) has no background restriction and always succeeds silently.

### Pattern 3: Single Room Migration `MIGRATION_1_2` (`AUDIO-01` + `SCHED-01`)

**What:** Combine the `AUDIO-01` column (`headphone_only`) and `SCHED-01` columns (`schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`) into a single schema bump (`version = 1` → `2`) with `Migration(1, 2)` and exported `2.json` schema.

**When to use:** Whenever both features ship in milestone v1.1.

**Trade-offs:**
- *Pro:* Single `ALTER TABLE` migration path to test and maintain; avoids intermediate `v2` schemas.
- *Con:* If `AUDIO-01` ships to users before `SCHED-01` is merged, split into `MIGRATION_1_2` (`AUDIO-01`) and `MIGRATION_2_3` (`SCHED-01`).

## Data Flow

### 1. Headphone-Only Alarm Trigger Flow (`AUDIO-01`)

```
LocationMonitorService.handleLocation()
    │ (firstTriggered.headphoneOnly == true)
    ▼
AlarmAudioController.start(gradualVolume, vibrationEnabled, headphoneOnly = true)
    │
    ├─► AudioManager.getDevices(OUTPUTS) ─► Headphone found?
    │       ├─ YES ─► MediaPlayer.setPreferredDevice(headphone) [API 28+]
    │       └─ NO  ─► Default USAGE_ALARM speaker output
    │
    └─► Register AudioDeviceCallback
            └─ onAudioDevicesRemoved (last headphone unplugged)
                    └─► MediaPlayer.setPreferredDevice(null) ─► Speaker fallback
```

### 2. Scheduled Auto-Arm / Disarm Flow (`SCHED-01`)

```
AlarmEditorViewModel.onSave() ──► Room (upsert) ──► ScheduleCoordinator.rescheduleAll()
                                                            │
                                                            ▼ (AlarmManager.setAndAllowWhileIdle)
                                                    AlarmScheduleReceiver.onReceive()
                                                            │ (goAsync + Dispatchers.IO)
                                                            ▼
                                                    alarmRepository.setEnabled(id, arm)
                                                            │
                                                            ▼
                                                    LocationServiceController.syncMonitoring()
                                                            ├─ Allowed ─► LocationMonitorService
                                                            └─ API 34+ Blocked ─► Tap-to-start Notification
```

### 3. In-App Update Flow (`UPD-01`)

```
HomeViewModel.init / Manual "Check" button
    │
    ▼ (if manual OR >24h since PreferencesDataStore.lastUpdateCheckEpochMs)
UpdateChecker.checkLatestRelease() ──► GitHub API (/releases/latest)
    │ (remoteSemver > BuildConfig.VERSION_NAME && != dismissedVersion)
    ▼
HomeScreen Update Banner ──► User taps "Atualizar"
    │
    ▼
ApkDownloader.downloadAndVerify() ──► cacheDir/updates/cheguei.apk + SHA-256 == checksum.txt
    │
    ▼
HomeScreen Install Trigger:
    ├─ !packageManager.canRequestPackageInstalls() ─► Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES
    └─ granted ─► FileProvider.getUriForFile(...) ─► Intent(ACTION_VIEW, apkMimeType)
```

## Integration Points

### External Services & Platform APIs

| Integration | Pattern | Notes |
|-------------|---------|-------|
| **GitHub Releases API** (`UPD-01`) | `GET https://api.github.com/repos/<owner>/<repo>/releases/latest` via `HttpURLConnection` | Public endpoint, no auth token needed; `INTERNET` permission already declared in `AndroidManifest.xml`; 60 req/hr IP rate limit mitigated by 24h `DataStore` throttle |
| **Android `AudioManager` / `AudioRouting`** (`AUDIO-01`) | `AudioDeviceCallback` + `MediaPlayer.setPreferredDevice()` | `setPreferredDevice` requires API 28+ (`Build.VERSION_CODES.P`); `minSdk` is 26 so guard with version check |
| **Android `AlarmManager`** (`SCHED-01`) | `setAndAllowWhileIdle()` + `BOOT_COMPLETED` | Avoids `SCHEDULE_EXACT_ALARM` special permission UX friction; accurate within ~1–5 min for commute windows |
| **Android `FileProvider` & Package Installer** (`UPD-01`) | `${applicationId}.fileprovider` + `REQUEST_INSTALL_PACKAGES` | Note: `REQUEST_INSTALL_PACKAGES` is restricted on Google Play Store; appropriate for direct GitHub Releases APK distribution |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `ui/home` ↔ `data/update` | `HomeViewModel` collects `Flow<UpdateDownloadState>` from `ApkDownloader` and calls suspend `UpdateChecker` | Keep `Intent(ACTION_VIEW)` / `Settings` navigation in `HomeScreen` (Compose `LocalContext`), not in `HomeViewModel` |
| `ui/editor` ↔ `service/ScheduleCoordinator` | `AlarmEditorViewModel` calls `scheduleCoordinator.rescheduleAll()` after `alarmRepository.upsert()` / `deleteById()` | Mirror how `AlarmEditorViewModel` already coordinates `locationServiceController.syncMonitoring()` |
| `service/AlarmScheduleReceiver` ↔ `data/repository` | Hilt `@AndroidEntryPoint` receiver uses `goAsync()` + coroutine to mutate `AlarmRepository` and sync `LocationServiceController` | Never block `onReceive()` main thread |
| `domain/schedule` ↔ `service` | `ScheduleCoordinator` & `AlarmScheduleReceiver` call pure-Kotlin `ScheduleEvaluator` | `ScheduleEvaluator` accepts `java.time.LocalDateTime` (available natively on `minSdk 26`) with zero `android.*` imports |

## Suggested Build Order Across Phases

1. **Phase 1 — Release Signing & Build Foundation (`REL-01`):**
   - Configure `keystore.properties` (outside Git), `.gitignore`, `signingConfigs.release` in `app/build.gradle.kts`, and `scripts/release.sh` first. Verifying signed release builds early ensures ProGuard/R8 rules (`proguard-rules.pro`) are tested throughout v1.1.
2. **Phase 2 — Domain, Room Migration & Headphone Audio (`AUDIO-01` + `SCHED-01` Schema):**
   - Update `LocationAlarm`, `AlarmEntity`, `ChegueiDatabase` (`version = 2` + `MIGRATION_1_2` + `2.json`), `PreferencesDataStore`, and `AlarmRepositoryImpl`.
   - Implement `AlarmAudioController` headphone routing + `AudioDeviceCallback` fallback and wire `LocationMonitorService` + `AlarmEditorSheet` toggle.
3. **Phase 3 — Recurring Commute Schedules (`SCHED-01` Engine & UI):**
   - Build pure-Kotlin `ScheduleEvaluator` + unit tests.
   - Implement `ScheduleCoordinator`, `AlarmScheduleReceiver`, Android 14+ `LocationServiceController` / `MonitoringNotificationHelper` guard, and `AlarmEditorSheet` / `HomeScreen` schedule UI.
4. **Phase 4 — In-App Auto-Update (`UPD-01`):**
   - Implement `UpdateChecker`, `ApkDownloader` (SHA-256 verification), `FileProvider` (`file_paths.xml`, `REQUEST_INSTALL_PACKAGES`), and `HomeViewModel` / `HomeScreen` update UI.
   - Cut first signed v1.1 release via `scripts/release.sh` and verify end-to-end self-update from an older signed build.

## Anti-Patterns to Avoid

### Anti-Pattern 1: Starting `foregroundServiceType="location"` Blindly from `BroadcastReceiver` on API 34+
- **What people do:** Call `ContextCompat.startForegroundService()` directly inside `AlarmScheduleReceiver.onReceive()` without catching `ForegroundServiceStartNotAllowedException` / `SecurityException`.
- **Why it's wrong:** Crashes the app on Android 14+ whenever `ACCESS_BACKGROUND_LOCATION` is not granted (which Cheguei intentionally omits).
- **Do this instead:** Catch the exception in `LocationServiceController` and post a tap-to-start notification via `MonitoringNotificationHelper` that brings `MainActivity` to the foreground.

### Anti-Pattern 2: Destructive Room Migration (`fallbackToDestructiveMigration`)
- **What people do:** Bump `ChegueiDatabase` to `version = 2` with `fallbackToDestructiveMigration(true)`.
- **Why it's wrong:** Wipes all existing commuters' saved alarms when updating from v1.0 to v1.1 via `UPD-01`.
- **Do this instead:** Write explicit `MIGRATION_1_2` with `ALTER TABLE location_alarms ADD COLUMN ... DEFAULT ...` and commit `app/schemas/.../2.json`.

### Anti-Pattern 3: Installing Downloaded APKs Without SHA-256 Verification or `FileProvider`
- **What people do:** Download APK to external storage or skip checksum validation and pass `Uri.fromFile(...)` to `ACTION_VIEW`.
- **Why it's wrong:** `Uri.fromFile` throws `FileUriExposedException` on Android 7+; unverified APKs risk corrupted or tampered installs.
- **Do this instead:** Download to `cacheDir/updates/`, verify SHA-256 against `checksum.txt` from the GitHub Release, and share via `FileProvider`.

## Sources

- Existing Cheguei codebase (`AlarmAudioController.kt`, `ChegueiDatabase.kt`, `LocationServiceController.kt`, `LocationMonitorService.kt`, `HomeViewModel.kt`, `AlarmEditorViewModel.kt`, `app/build.gradle.kts`, `AndroidManifest.xml`) — HIGH confidence
- Android Developers (`AudioDeviceCallback`, `AudioRouting.setPreferredDevice`, `AudioDeviceInfo`) via WebSearch — MEDIUM confidence
- Android Developers (Android 14 foreground service `location` background start restrictions & `BroadcastReceiver` behavior) via WebSearch — MEDIUM confidence
- Android Developers (`FileProvider`, `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()`) via WebSearch — MEDIUM confidence

---
*Architecture research for: Cheguei v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)*
*Researched: 2026-12-29*
