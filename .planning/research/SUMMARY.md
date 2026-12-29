# Project Research Summary

**Project:** Cheguei (Milestone v1.1 — Fones, Agenda, Auto-Update & Release)
**Domain:** Offline-first Android Kotlin/Compose Location Alarm App (`AUDIO-01`, `SCHED-01`, `UPD-01`, `REL-01`)
**Researched:** 2026-12-29
**Confidence:** MEDIUM

## Executive Summary

Cheguei v1.1 extends the v1.0 offline-first commuter location alarm with four cohesive capabilities: headphone-only alarm routing with speaker fallback (`AUDIO-01`), recurring weekday/time-window auto-arming (`SCHED-01`), lightweight GitHub Releases in-app self-updating (`UPD-01`), and a fixed-keystore local release publishing pipeline (`REL-01`). Crucially, **zero new third-party Gradle dependencies** are required—every capability is satisfied by standard Android SDK APIs (API 26–36), existing AndroidX libraries (Room `2.8.5`, DataStore `1.3.0`, `core-ktx` `FileProvider`), AGP `9.1.1`, and the `gh` CLI.

The recommended approach preserves Cheguei's strict layer boundaries (`domain/` pure Kotlin, `service/` isolated from `ui.debug/`) and zero-backend philosophy. Audio routing uses `AudioManager.getDevices()`, `MediaPlayer.setPreferredDevice()`, and `AudioDeviceCallback`; scheduling uses pure-Kotlin `ScheduleEvaluator` + `AlarmManager` + `BOOT_COMPLETED` backed by a single non-destructive Room `Migration(1, 2)`; self-updating uses `HttpURLConnection`, `org.json`, `MessageDigest` (SHA-256), and `FileProvider` with a 24-hour DataStore throttle; and release signing uses a gitignored `keystore.properties` + external `.jks` paired with a local `scripts/release.sh` that generates `checksum.txt` and publishes via `gh release create`.

Two critical platform risks must be designed around upfront: (1) On **Android 14–16 (API 34–36)**, because Cheguei intentionally omits `ACCESS_BACKGROUND_LOCATION`, starting a `foregroundServiceType="location"` service from a background `BroadcastReceiver` throws `ForegroundServiceStartNotAllowedException` / `SecurityException`—requiring a `try/catch` guard in `LocationServiceController` that falls back to a high-priority tap-to-start notification; and (2) `AlarmAudioController`'s v1.0 `Ringtone` fallback (for HyperOS/MIUI) does not implement `AudioRouting.setPreferredDevice()`, so headphone-only mode must fall back to a bundled `res/raw/` tone played via `MediaPlayer` to prevent speaker leaks on public transit.

## Key Findings

### Recommended Stack

Milestone v1.1 requires **no additions to `gradle/libs.versions.toml`**—only `AndroidManifest.xml`, `res/xml/file_paths.xml`, `app/build.gradle.kts` (`signingConfigs.release`), and `scripts/release.sh` configuration updates. See [STACK.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/STACK.md).

**Core platform & existing technologies:**
- **`AudioManager` + `AudioDeviceCallback` + `MediaPlayer.setPreferredDevice()` (API 24/28+):** Enumerates wired, USB-C, Bluetooth A2DP, and BLE Audio (`API 31+`) sinks and clears routing (`null`) immediately on disconnect.
- **`AlarmManager` + `RECEIVE_BOOT_COMPLETED` + `java.time` (API 26+):** Schedules exact/windowed commute boundaries and restores them after reboot; `WorkManager` is avoided due to its 15-minute minimum period and Doze deferral.
- **Room `2.8.5` (`Migration(1, 2)`):** Single schema bump (`version = 1 → 2`) persisting `headphone_only` and schedule columns while preserving existing v1.0 user alarms.
- **`HttpURLConnection` + `org.json` + `MessageDigest` (`SHA-256`) + `FileProvider`:** Zero-dependency GitHub `releases/latest` check (throttled via existing `PreferencesDataStore`), streaming APK download to `cacheDir/updates/`, checksum validation, and Android 8+ `canRequestPackageInstalls()` handoff.
- **AGP `9.1.1` `signingConfigs` + `sha256sum` + `gh` CLI:** Fixed external `.jks` signing identity and reproducible local release script (`scripts/release.sh`).

### Expected Features

See [FEATURES.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/FEATURES.md) for full prioritization and anti-feature analysis.

**Must have (table stakes):**
- **`AUDIO-01`:** Per-alarm `headphoneOnly` toggle in `AlarmEditorSheet`, wired + Bluetooth (A2DP / BLE / USB-C) detection, and automatic speaker fallback via `AudioDeviceCallback` if headphones disconnect mid-alarm.
- **`SCHED-01`:** Weekday bitmask + start/end time-window picker, automatic arm/disarm at window boundaries, and `BOOT_COMPLETED` schedule restoration.
- **`UPD-01`:** 24h-throttled GitHub `releases/latest` check + manual check button, streaming download progress, mandatory SHA-256 verification against `checksum.txt`, and `canRequestPackageInstalls()` + `FileProvider` install flow.
- **`REL-01`:** Fixed external `.jks` keystore (`keystore.properties` gitignored) and local `scripts/release.sh` producing signed `.apk` + `checksum.txt` via `gh release create`.

**Should have (differentiators):**
- Reassurance copy in `AlarmEditorSheet` (*"Tocará só nos fones; se desconectar, usa o alto-falante"*) and gentle 6s fade-in preserved on speaker fallback.
- Humanized schedule presets (*Seg–Sex*, *Fins de semana*), compact `HomeScreen` schedule badges, and manual-override respect so stopping an alarm mid-window does not immediately re-arm.
- Non-blocking, dismissible `HomeScreen` update banner (never a startup modal).

**Defer (v2+):**
- Dead-reckoning / tunnel trajectory estimation (`LOC-V2-01`).
- Multi-stop / chained transfer alarms and time-based failsafe backup timers.

### Architecture Approach

The v1.1 architecture extends Cheguei's existing `ui/` → `service/` & `data/` → `domain/` layering without introducing new modules or breaking `service/` vs `ui.debug/` isolation. See [ARCHITECTURE.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/ARCHITECTURE.md).

**Major components:**
1. **`LocationAlarm` & `ScheduleEvaluator` (`domain/`):** Pure-Kotlin model extensions (`headphoneOnly`, schedule bitmask/minutes) and JVM-testable window/next-transition math.
2. **`ChegueiDatabase` (`version = 2`) & `PreferencesDataStore` (`data/local/`):** Explicit `MIGRATION_1_2` (`2.json` exported) plus DataStore keys for `headphoneOnlyDefault`, `lastUpdateCheckEpochMs`, and `dismissedUpdateVersion`.
3. **`AlarmAudioController` (`service/`):** Manages `MediaPlayer.setPreferredDevice()` (API 28+ guarded) and `AudioDeviceCallback` lifecycle (`register` on start, `unregister` on stop).
4. **`ScheduleCoordinator` & `AlarmScheduleReceiver` (`service/`):** Registers `AlarmManager` transitions, handles `BOOT_COMPLETED` / `TIME_CHANGED` via `goAsync()`, and delegates to `LocationServiceController` with Android 14+ background FGS protection.
5. **`UpdateChecker` & `ApkDownloader` (`data/update/`):** Queries GitHub `releases/latest`, streams APK to `cacheDir/updates/`, and verifies SHA-256 before `HomeScreen` launches `FileProvider` install.

### Critical Pitfalls

See [PITFALLS.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/PITFALLS.md) for the complete checklist and phase mapping.

1. **`USAGE_ALARM` Speaker Override & `Ringtone` Fallback (`AUDIO-01`):** `Ringtone` has no `setPreferredDevice()` API. Never use `Ringtone` fallback when `headphoneOnly = true`; fall back to a bundled `res/raw/` alarm tone via `MediaPlayer` and unregister `AudioDeviceCallback` in `stop()`.
2. **`ForegroundServiceStartNotAllowedException` on API 34–36 (`SCHED-01`):** Without `ACCESS_BACKGROUND_LOCATION`, starting `foregroundServiceType="location"` from a background `BroadcastReceiver` throws `ForegroundServiceStartNotAllowedException` / `SecurityException`. Catch in `LocationServiceController` and post a high-priority tap-to-start notification via `MonitoringNotificationHelper`.
3. **`SCHEDULE_EXACT_ALARM` Denied by Default on API 33–36 (`SCHED-01`):** Always guard `setExactAndAllowWhileIdle()` with `canScheduleExactAlarms()` (or use `setAndAllowWhileIdle()` / Just-in-Time `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` prompt) to avoid `SecurityException`.
4. **Destructive Room Migration (`SCHED-01`):** Never use `fallbackToDestructiveMigration()`; write explicit `MIGRATION_1_2` and verify existing v1.0 alarms survive upgrade.
5. **Keystore Mismatch & Unverified Update APKs (`REL-01` + `UPD-01`):** Changing signing keys causes `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Lock a single external `.jks` early, verify SHA-256 against `checksum.txt` before `FileProvider` handoff, and handle `canRequestPackageInstalls()` `ON_RESUME` return.

## Implications for Roadmap

Based on dependencies across the four research tracks, a **4-phase structure** is recommended:

### Phase 1: Release Signing & Publish Foundation (`REL-01`)
**Rationale:** `UPD-01` cannot be tested end-to-end without two APKs signed by the same fixed release keystore and a matching `checksum.txt` asset. Establishing `signingConfigs.release` and `scripts/release.sh` first also ensures R8/ProGuard behavior is validated throughout v1.1.
**Delivers:** External `.jks` setup, gitignored `keystore.properties`, guarded `signingConfigs.release` in `app/build.gradle.kts`, and `scripts/release.sh` (`./gradlew assembleRelease`, `apksigner` check, `sha256sum`, `gh release create`).
**Addresses:** `REL-01` (fixed keystore + reproducible local publish script).
**Avoids:** Keystore signing mismatch (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) and accidental `.jks` commits.

### Phase 2: Schema Migration v1→v2 & Headphone Audio Routing (`AUDIO-01` + `SCHED-01` Schema)
**Rationale:** Both `AUDIO-01` and `SCHED-01` extend `LocationAlarm` and `AlarmEntity`. Combining them into a single Room `MIGRATION_1_2` avoids redundant schema bumps, while `AUDIO-01` is self-contained in `AlarmAudioController` and `AlarmEditorSheet`.
**Delivers:** `LocationAlarm` / `AlarmEntity` updates, `ChegueiDatabase` `version = 2` + `MIGRATION_1_2` + `2.json` schema + migration test, `AlarmAudioController` headphone routing (`AudioDeviceInfo` + `setPreferredDevice` + `AudioDeviceCallback` fallback + bundled `res/raw/` fallback), and `AlarmEditorSheet` `headphoneOnly` toggle.
**Uses:** `AudioManager`, `AudioDeviceCallback`, `MediaPlayer.setPreferredDevice()` (API 28+), Room `2.8.5`.
**Avoids:** `Ringtone` speaker leak in headphone-only mode and destructive Room migration.

### Phase 3: Recurring Commute Schedules (`SCHED-01`)
**Rationale:** Depends on Phase 2's Room v2 schema and extends v1.0's `LocationServiceController` and `AlarmEditorSheet`. Separating the pure-Kotlin `ScheduleEvaluator` from Android `AlarmManager` / `BroadcastReceiver` mechanics keeps business logic fast to test.
**Delivers:** Pure-Kotlin `ScheduleEvaluator` + JVM unit tests, `ScheduleCoordinator`, `AlarmScheduleReceiver` (`TRANSITION`, `BOOT_COMPLETED`, `TIME_CHANGED`), Android 14+ `LocationServiceController` / `MonitoringNotificationHelper` tap-to-start fallback, manual-override respect, and `AlarmEditorSheet` / `HomeScreen` schedule UI.
**Uses:** `AlarmManager`, `java.time`, `RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM` guard.
**Avoids:** `ForegroundServiceStartNotAllowedException` on API 34–36 and `SCHEDULE_EXACT_ALARM` `SecurityException`.

### Phase 4: GitHub Releases In-App Auto-Update (`UPD-01`)
**Rationale:** Depends on Phase 1 (`REL-01` fixed keystore + `checksum.txt` release artifacts) and touches `HomeViewModel` / `HomeScreen` after Phase 3's schedule badges are in place.
**Delivers:** `UpdateChecker` (24h `PreferencesDataStore` throttle + manual check), `ApkDownloader` (`cacheDir/updates/` + SHA-256 verification + startup cleanup), `FileProvider` (`file_paths.xml`, `REQUEST_INSTALL_PACKAGES`), `HomeScreen` non-blocking update banner/progress/install flow, and end-to-end signed upgrade verification.
**Uses:** `HttpURLConnection`, `org.json`, `MessageDigest`, `FileProvider`, `PreferencesDataStore`.
**Avoids:** `FileUriExposedException`, GitHub 60 req/hr rate-limit exhaustion, and unverified/corrupted APK installs.

### Phase Ordering Rationale

- **`REL-01` first** unblocks real signed-APK upgrade testing for `UPD-01` and catches R8/signing issues early.
- **Unified Room `MIGRATION_1_2` in Phase 2** prevents maintaining an intermediate v2 schema solely for `headphone_only`.
- **`SCHED-01` before `UPD-01`** completes all `AlarmEntity` and `HomeScreen` alarm-card changes before adding the `HomeScreen` update banner and cutting the v1.1 release.

### Research Flags

Phases likely needing deeper research/device validation during planning:
- **Phase 2 (`AUDIO-01`):** Physical device verification on HyperOS/MIUI/One UI for whether `USAGE_ALARM + MediaPlayer.setPreferredDevice(headphone)` strictly suppresses speaker dual-output, and selecting/bundling a clean `res/raw/` fallback tone.
- **Phase 3 (`SCHED-01`):** Exact UX and permission contract for `AlarmManager` (`setAndAllowWhileIdle` vs `setExactAndAllowWhileIdle` + `canScheduleExactAlarms()`) and Android 14+ background FGS notification fallback.

Phases with standard patterns (skip `research-phase`):
- **Phase 1 (`REL-01`):** Standard AGP `signingConfigs` Kotlin DSL + `sha256sum` + `gh release create`.
- **Phase 4 (`UPD-01`):** Well-documented `HttpURLConnection`, `MessageDigest`, `FileProvider`, and `canRequestPackageInstalls()` patterns.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | Verified against existing `app/build.gradle.kts`, Room `2.8.5` Context7 docs, and Android SDK API 26–36 docs; zero new dependencies. |
| Features | MEDIUM | Scoped cleanly to `AUDIO-01`, `SCHED-01`, `UPD-01`, `REL-01` with clear anti-features and v2+ deferrals. |
| Architecture | MEDIUM | Directly grounded in Cheguei's existing `domain/` / `data/` / `service/` / `ui/` classes (`AlarmAudioController`, `ChegueiDatabase`, `LocationServiceController`). |
| Pitfalls | MEDIUM | Critical Android 14–16 `location` FGS, `SCHEDULE_EXACT_ALARM`, `Ringtone` `AudioRouting`, and signing-key traps identified with concrete mitigations. |

**Overall confidence:** MEDIUM

### Gaps to Address

- **OEM Dual-Output Behavior (`AUDIO-01`):** Some OEMs (HyperOS/MIUI/One UI) may still route `USAGE_ALARM` to the speaker alongside headphones even with `setPreferredDevice()`. Validate on the target physical device during Phase 2; if dual-routing occurs, evaluate `USAGE_MEDIA` with explicit alarm-stream volume handling for `headphoneOnly = true`.
- **Exact vs. Inexact `AlarmManager` Policy (`SCHED-01`):** Decide during Phase 3 planning whether to use `setAndAllowWhileIdle()` (zero extra permission, ~1–5 min window variance) or `setExactAndAllowWhileIdle()` with a Just-in-Time `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` prompt.
- **GitHub Repository Slug (`UPD-01`):** Confirm the exact `owner/repo` string in `BuildConfig` / `UpdateChecker` before cutting the first `REL-01` release.

## Sources

### Primary (HIGH confidence)
- Existing Cheguei codebase (`app/build.gradle.kts`, `AndroidManifest.xml`, `AlarmAudioController.kt`, `ChegueiDatabase.kt`, `LocationServiceController.kt`, `LocationMonitorService.kt`, `HomeViewModel.kt`, `AlarmEditorViewModel.kt`)
- Context7 `/websites/developer_android_training_data-storage_room` — `@AutoMigration`, `Migration(1, 2)`, `exportSchema = true`

### Secondary (MEDIUM confidence)
- Android Developers (`developer.android.com`) — `AudioManager.getDevices`, `AudioDeviceCallback`, `MediaPlayer.setPreferredDevice`, `AudioDeviceInfo` API levels
- Android Developers (`developer.android.com`) — Android 14–16 background `location` `ForegroundService` restrictions, `SCHEDULE_EXACT_ALARM`, `ACTION_BOOT_COMPLETED`
- Android Developers (`developer.android.com`) — `FileProvider`, `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()`, `Intent.ACTION_VIEW`, AGP `signingConfigs`, `INSTALL_FAILED_UPDATE_INCOMPATIBLE`

---
*Research completed: 2026-12-29*
*Ready for roadmap: yes*
