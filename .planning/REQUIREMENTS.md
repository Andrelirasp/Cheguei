# Requirements: Cheguei

**Defined:** 2026-12-29
**Core Value:** Absolute reliability on arrival without battery drain or false triggers — wake the user on time, even on locked screens and in silent/DND mode.

## v1 Requirements

Requirements for initial release. Each maps to roadmap phases.

### Foundation & Persistence

- [x] **FOUND-01**: Android project configured with AGP 9.1.1, Kotlin 2.2.10, KSP 2.3.16, Jetpack Compose (Material 3 Dark Mode), and Hilt 2.61.
- [x] **FOUND-02**: User's location alarms are persisted locally in Room (`location_alarms` table) with label, address, coordinates, radius in meters, trigger type (`ENTER`/`EXIT`), enabled state, gradual volume, vibration, and created timestamp.
- [x] **FOUND-03**: Monitoring state (`MonitorStateHolder` via `StateFlow<MonitorState>`) and simple preferences (DataStore) survive service restarts without using deprecated `LocalBroadcastManager`.

### Home Screen

- [x] **HOME-01**: User sees a calm inline pulsing `AlarmStatusDot` next to active alarm titles on Home while live remaining distance is shown in the persistent monitoring notification (replacing the redundant Home highlight card in commit `3c365d6`, with no raw `±4 m` GPS clutter).
- [x] **HOME-02**: User sees saved alarms sorted with active ones first, displaying nickname prominently, street address as subtle subtitle, and a quick enable/disable toggle.
- [x] **HOME-03**: User can tap any saved alarm card to edit it or tap the single `+` FAB to create a new alarm.
- [x] **HOME-04**: User sees a discreet warning only when GPS signal is weak or lost for >30s, keeping the interface calm during normal tracking.

### Modal Map Editor

- [x] **EDIT-01**: User creates or edits an alarm inside a single `ModalBottomSheet` over Home hosting MapLibre `13.7.1` (`MapView` with `textureMode(true)`, OpenFreeMap Dark style, zero API key) without vertical pan gesture conflicts.
- [x] **EDIT-02**: User taps the map to place a pin and sees the street address auto-filled via native Android `Geocoder` (with non-blocking timeout and offline fallback).
- [x] **EDIT-03**: User adjusts trigger radius (200m–5000m) via slider and sees the geographic meter-accurate perimeter update at 60fps using `GeoJsonSource` + 64-vertex spherical `Polygon` (`FillLayer` + `LineLayer`).
- [x] **EDIT-04**: User enters a short nickname (e.g., "Casa", "Trabalho"), chooses *"Avise ao chegar"* (`ENTER`) or *"Avise ao sair"* (`EXIT`), and toggles *Som gradual* and *Vibração* in the same sheet.
- [x] **EDIT-05**: User can save or delete the alarm directly from the modal editor.

### Adaptive Background Location Engine

- [x] **LOC-01**: Enabling an alarm starts `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) using `FusedLocationProviderClient` (never `GeofencingClient` or `ACCESS_BACKGROUND_LOCATION`).
- [x] **LOC-02**: Service applies adaptive `PollingPolicy` based on distance to the perimeter edge (>5 km: `BALANCED_POWER_ACCURACY` 30–60s; 1–5 km: `HIGH_ACCURACY` 10–15s; <1 km: `HIGH_ACCURACY` 2–3s).
- [x] **LOC-03**: `TriggerValidator` filters invalid fixes (age >15s via `elapsedRealtimeNanos`, `accuracy > 100f` or `> radiusMeters / 2`, impossible speed) and requires 2 consecutive valid hits before triggering.
- [x] **LOC-04**: User sees a reassuring persistent notification (*"Monitorando • Faltam X km para [Destino]"*) with a quick action to stop monitoring.
- [x] **LOC-05**: User is guided through runtime permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`) and receives friendly OEM battery optimization guidance when `PowerManager.isIgnoringBatteryOptimizations()` is `false`.

### Lock-Screen Trigger, Audio & Debug Simulator

- [x] **TRIG-01**: When `TriggerValidator` confirms arrival/exit, the service posts an `IMPORTANCE_HIGH` notification (with `setSound(null, null)` on the channel) and `setFullScreenIntent` launching `AlarmTriggerActivity` even on locked screens (`setShowWhenLocked`, `setTurnScreenOn`, `FLAG_KEEP_SCREEN_ON`).
- [x] **TRIG-02**: User sees a clean trigger screen with animated pulse, large destination nickname, and a `SlideToDismiss` gesture to prevent accidental groggy-tap dismissal.
- [x] **TRIG-03**: `AlarmAudioController` plays audio on `AudioAttributes.USAGE_ALARM` (bypassing Silent/DND) with a 5–8s gradual fade-in (`0.1f` to target) and rhythmic `VibratorManager` waveform.
- [x] **TRIG-04**: Completing `SlideToDismiss` stops audio/vibration immediately, disables the alarm in Room, and stops `LocationMonitorService` if no other alarms remain active.
- [x] **TRIG-05**: In `BuildConfig.DEBUG` builds, a `MockRouteSimulator` allows injecting mock coordinates to test the full end-to-end trigger flow without riding transit.

## v2 Requirements

Deferred to future releases. Tracked but not in current roadmap.

### Audio & Search Enhancements

- **AUDIO-01**: Headphone-only audio routing mode with automatic speaker fallback if Bluetooth/wired headphones disconnect.
- **SRCH-01**: Offline/native `Geocoder.getFromLocationName()` text search bar inside the modal map editor.

### Scheduling & Underground Resilience

- **SCHED-01**: Recurring weekday/time schedules to auto-arm commute alarms.
- **LOC-V2-01**: Tunnel/subway dead-reckoning using last known speed and heading.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Paid tiers, ads, or subscriptions | Core constraint: 100% free and ad-free |
| Google Maps / Places API | Avoids billing accounts and per-request fees; MapLibre + OpenFreeMap + native `Geocoder` is zero-cost |
| `ACCESS_BACKGROUND_LOCATION` in MVP | Unnecessary with explicit foreground-started `ForegroundService` (`foregroundServiceType="location"`) |
| `GeofencingClient` / `LocalBroadcastManager` | 2–5 min Doze delays and deprecated broadcast pattern |
| `CircleLayer` for alarm perimeter | Renders in screen pixels instead of geographic meters |
| Raw GPS telemetry badges on Home (`±4 m`) | Creates visual clutter and commuter anxiety |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| FOUND-01 | Phase 1 | Complete |
| FOUND-02 | Phase 1 | Complete |
| FOUND-03 | Phase 1 | Complete |
| HOME-01 | Phase 1 | Complete |
| HOME-02 | Phase 1 | Complete |
| HOME-03 | Phase 1 | Complete |
| HOME-04 | Phase 1 | Complete |
| EDIT-01 | Phase 2 | Complete |
| EDIT-02 | Phase 2 | Complete |
| EDIT-03 | Phase 2 | Complete |
| EDIT-04 | Phase 2 | Complete |
| EDIT-05 | Phase 2 | Complete |
| LOC-01 | Phase 3 | Complete |
| LOC-02 | Phase 3 | Complete |
| LOC-03 | Phase 3 | Complete |
| LOC-04 | Phase 3 | Complete |
| LOC-05 | Phase 3 | Complete |
| TRIG-01 | Phase 4 | Complete |
| TRIG-02 | Phase 4 | Complete |
| TRIG-03 | Phase 4 | Complete |
| TRIG-04 | Phase 4 | Complete |
| TRIG-05 | Phase 4 | Complete |

**Coverage:**
- v1 requirements: 22 total
- Mapped to phases: 22
- Unmapped: 0

---
*Requirements defined: 2026-12-29*
*Last updated: 2026-12-29 after initial definition*
