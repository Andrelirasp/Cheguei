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

## Cross-Milestone Trends

| Milestone | Phases | Plans | Shipped |
|-----------|--------|-------|---------|
| v1.0 | 5 | 15 | 2026-12-29 |
