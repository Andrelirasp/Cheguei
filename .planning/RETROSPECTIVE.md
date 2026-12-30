# Project Retrospective

## Milestone: v1.0 — v1.0 MVP

**Shipped:** 2026-12-29
**Phases:** 5 | **Plans:** 15

### What Was Built
- Kotlin/Compose Material 3 Dark Mode app with Hilt 2.61, Room (`location_alarms`), DataStore Preferences, and `MonitorStateHolder` (`StateFlow<MonitorState>`).
- Single `ModalBottomSheet` MapLibre `13.7.1` editor (`textureMode(true)`, OpenFreeMap Dark), tap-to-pin, native `Geocoder` reverse and forward address search, and 64-vertex spherical GeoJSON radius polygon (`200m–5000m`).
- `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) with `FusedLocationProviderClient`, distance-adaptive `PollingPolicy`, 2-hit `TriggerValidator`, persistent notification with *"Parar monitoramento"*, Just-in-Time permissions, and OEM battery banner.
- Lock-screen `AlarmTriggerActivity` via `FullScreenIntent`, `SlideToDismiss` (`>= 85%`), `AlarmAudioController` (`USAGE_ALARM` 6s fade-in + `Ringtone` fallback + `VibratorManager`), and `BuildConfig.DEBUG` `MockRouteSimulator`.

### What Worked
- Separating pure-Kotlin domain logic (`PollingPolicy`, `TriggerValidator`, `GeoUtils`) from Android framework classes enabled fast deterministic JVM unit testing (69 tests across 12 suites).
- On-device UAT caught HyperOS/MIUI `MediaPlayer.setDataSource` `SecurityException` early, leading to the `RingtoneManager.getRingtone` fallback.

### What Was Inefficient
- Post-phase UI/UX iterations (`AlarmStatusDot`, UX microcopy, address search) and `/untangle-codebase` dirtied `VERIFICATION.md` digests and required Phase `04.1` to reconcile traceability and Nyquist `VALIDATION.md` files.

### Patterns Established
- Centralized `AlarmConstraints` and `domain.geo.formatDistance` for cross-layer consistency.
- Strict layer isolation: `service` does not import `ui.debug`, `ui.editor` does not import `ui.home`, and `domain.geo` stays free of MapLibre SDK types.

### Key Lessons
- Keep `SUMMARY.md` `requirements-completed` frontmatter and `VALIDATION.md` status updated at phase close to avoid milestone audit tech debt.

## Milestone: v1.1 — Fone, Auto-Update & Agenda

**Shipped:** 2026-12-29
**Phases:** 4 | **Plans:** 8

### What Was Built
- Release signing foundation (`signingConfigs.release` + gitignored `keystore.properties` + `scripts/release.sh` with `apksigner` & `checksum.txt`).
- Non-destructive Room v1→v2 `MIGRATION_1_2`, headphone-only `USAGE_ALARM` routing (`MediaPlayer.setPreferredDevice()` + `res/raw/alarm_harmonic_loop.wav` fallback), and `AudioDeviceCallback` automatic speaker recovery.
- Recurring commute schedules (`Seg–Dom` + presets + 24h `TimePicker`, overnight windows, `AlarmManager` + `BOOT_COMPLETED`, Android 14+ tap-to-start notification fallback, `armedBySchedule` isolation, and window-end trigger cleanup).
- Zero-dependency GitHub Releases in-app auto-updater (`GitHubReleaseClient`, 24h `PreferencesDataStore` check cooldown, determinate download to `cacheDir/updates/`, mandatory SHA-256 `checksum.txt` validation, Android 8+ `canRequestPackageInstalls()` flow, and `FileProvider` install).

### What Worked
- Sharing a single `MIGRATION_1_2` in Phase 6 for both `headphoneOnly` and schedule columns avoided a second Room schema migration in Phase 7.
- Pure-Kotlin abstractions (`ScheduleWindowCalculator`, `SemVer`, `ChecksumVerifier`, `AudioDeviceMonitor`) kept JVM unit test coverage high (`122/122` tests passing) with zero new Gradle dependencies.

### What Was Inefficient
- Cross-phase edits to shared files (`AlarmEditorSheet.kt`, `HomeScreen.kt`, `AndroidManifest.xml`, `strings.xml`) marked earlier phase `VERIFICATION.md` digests `stale` during `init.manager`, requiring an explicit `override_closeout`.
- Live GitHub Release download (`UPD-02` UAT Test 3) could not be tested on-device until the first public release is pushed to `Andrelirasp/Cheguei`.

### Patterns Established
- Strict HTTPS-only manual redirect loop (`GitHubReleaseClient`) and delete-on-failure SHA-256 verification before exposing downloaded APKs via `FileProvider`.
- Reactive `AlarmTriggerViewModel.observeAlarm()` auto-dismissal so external disarms (such as schedule window `END`) cleanly close `AlarmTriggerActivity`.

### Key Lessons
- Keep `SUMMARY.md` frontmatter values quoted when containing colons or backticks so `gsd-tools summary-extract` parses cleanly.

## Cross-Milestone Trends

| Milestone | Phases | Plans | Shipped |
|-----------|--------|-------|---------|
| v1.0 | 5 | 15 | 2026-12-29 |
| v1.1 | 4 | 8 | 2026-12-29 |
