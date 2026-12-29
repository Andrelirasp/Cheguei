# Roadmap: Cheguei

## Overview

Cheguei delivers an offline-first, zero-billing Android commuter alarm in four vertical MVP slices: starting with the Hilt/Room/Compose foundation and calm reactive Home screen, adding the single-sheet MapLibre editor and spherical geo math, powering it with an adaptive `ForegroundService` location engine, and completing the end-to-end experience with lock-screen `FullScreenIntent` triggers, gradual `USAGE_ALARM` audio, and a debug route simulator.

## Phases

**Phase Numbering:**
- Integer phases (1, 2, 3): Planned milestone work
- Decimal phases (2.1, 2.2): Urgent insertions (marked with INSERTED)

Decimal phases appear between their surrounding integers in numeric order.

- [x] **Phase 1: Foundation, Persistence & Reactive Home** - Project setup (AGP 9.1.1, Kotlin 2.2.10, Hilt, Room, DataStore) and calm state-driven Home screen (completed 2026-12-29)
- [x] **Phase 2: Modal Map Editor & Geo Math** - Single `ModalBottomSheet` MapLibre editor, native `Geocoder`, and 64-vertex spherical radius polygon (completed 2026-12-29)
- [x] **Phase 3: Adaptive Background Location Engine** - `LocationMonitorService` (`FusedLocationProviderClient`), distance-adaptive `PollingPolicy`, `TriggerValidator`, and OEM battery/permission guidance (completed 2026-12-29)
- [x] **Phase 4: Lock-Screen Trigger, Audio & Debug Simulator** - `FullScreenIntent` `AlarmTriggerActivity`, `SlideToDismiss`, gradual `USAGE_ALARM` audio/vibration, and `MockRouteSimulator` (completed 2026-12-29)
- [x] **Phase 04.1: Address tech debt: audit & nyquist** (completed 2026-12-29)

## Phase Details

### Phase 1: Foundation, Persistence & Reactive Home
**Goal:** Users can open a dark-mode Cheguei app with persisted location alarms, reactive monitoring state, and a calm Home screen.
**Mode:** mvp
**Depends on:** Nothing (first phase)
**Requirements:** FOUND-01, FOUND-02, FOUND-03, HOME-01, HOME-02, HOME-03, HOME-04
**Success Criteria** (what must be TRUE):
  1. App builds and launches into a Material 3 Dark Mode Home screen backed by Hilt, Room (`location_alarms`), DataStore, and `MonitorStateHolder` (`StateFlow<MonitorState>`).
  2. Saved alarms persist across app restarts and display on Home sorted with active alarms first, showing nickname prominently, street address as subtitle, and a working enable/disable toggle.
  3. When an alarm is active, Home displays a calm monitoring highlight card with an animated radar pulse, destination nickname, and live remaining distance without raw GPS telemetry clutter.
  4. User can tap any saved alarm card or the single `+` FAB to initiate editing/creation, and sees a discreet GPS warning only when signal is weak or lost for more than 30 seconds.
**Plans:** 5/5 plans complete

Plans:
**Wave 1**
- [x] 01-01-PLAN.md — Gradle 9.3.1 / AGP 9.1.1 scaffold, `libs.versions.toml`, and `AndroidManifest.xml`

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 01-02-PLAN.md — Walking skeleton: `ChegueiApp` (Hilt + MapLibre), fixed Dark Mode theme, and thin `HomeScreen` slice

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 01-03-PLAN.md — Domain models and Room `location_alarms` schema, DAO, and Hilt `DatabaseModule`

**Wave 4** *(blocked on Wave 3 completion)*
- [x] 01-04-PLAN.md — Sanitized `AlarmRepositoryImpl`, `PreferencesDataStore`, and `@Singleton MonitorStateHolder`

**Wave 5** *(blocked on Wave 4 completion)*
- [x] 01-05-PLAN.md — Reactive `HomeViewModel`, `ActiveMonitorCard` radar pulse, and calm `HomeScreen` UI
**UI hint**: yes

### Phase 2: Modal Map Editor & Geo Math
**Goal:** Users can create, configure, and delete location alarms in a single map-enabled modal sheet with accurate geographic radius visualization.
**Mode:** mvp
**Depends on:** Phase 1
**Requirements:** EDIT-01, EDIT-02, EDIT-03, EDIT-04, EDIT-05
**Success Criteria** (what must be TRUE):
  1. User can open a single `ModalBottomSheet` over Home hosting an interactive MapLibre OpenFreeMap Dark map (`textureMode(true)`) and pan/zoom the map freely without vertical sheet-gesture conflicts.
  2. User can tap the map to place a pin and see the street address auto-filled via native `Geocoder`, falling back gracefully when offline or timed out.
  3. User can drag the radius slider (200m–5000m) and see a geographic meter-accurate 64-vertex spherical polygon perimeter update smoothly in real time.
  4. User can set a short nickname, choose *"Avise ao chegar"* (`ENTER`) or *"Avise ao sair"* (`EXIT`), toggle *Som gradual* and *Vibração*, and save or delete the alarm directly from the sheet.
**Plans:** 3/3 plans complete
- [x] 02-01-PLAN.md
- [x] 02-02-PLAN.md
- [x] 02-03-PLAN.md
**UI hint**: yes

### Phase 3: Adaptive Background Location Engine
**Goal:** Users' active alarms are reliably monitored in the background with battery-adaptive polling, false-trigger protection, and OEM-aware permission guidance.
**Mode:** mvp
**Depends on:** Phase 2
**Requirements:** LOC-01, LOC-02, LOC-03, LOC-04, LOC-05
**Success Criteria** (what must be TRUE):
  1. Enabling an alarm starts `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) using `FusedLocationProviderClient` and displays a persistent notification (*"Monitorando • Faltam X km para [Destino]"*) with a quick stop action.
  2. Service dynamically scales polling intervals and accuracy via `PollingPolicy` based on distance to the perimeter edge (>5 km, 1–5 km, <1 km).
  3. `TriggerValidator` rejects stale, inaccurate, or impossible-speed fixes and requires 2 consecutive valid hits before confirming arrival or exit.
  4. User is guided through runtime location/notification permissions and sees friendly OEM battery-optimization guidance whenever `PowerManager.isIgnoringBatteryOptimizations()` is `false`.
**Plans:** 3/3 plans complete

Plans:
- [x] 03-01-PLAN.md — Play Services Location dependencies, `AlarmRepository.disableAll()`, `PollingPolicy`, and `TriggerValidator`
- [x] 03-02-PLAN.md — `LocationMonitorService`, `LocationServiceController`, persistent notification with *"Parar"*, and Phase 3 trigger bridge
- [x] 03-03-PLAN.md — Just-in-Time runtime permissions, ViewModel service sync, and discreet OEM battery banner

### Phase 4: Lock-Screen Trigger, Audio & Debug Simulator
**Goal:** Users are reliably woken on locked or silenced devices with gradual alarm audio, sleepy-safe dismissal, and an end-to-end debug route simulator.
**Mode:** mvp
**Depends on:** Phase 3
**Requirements:** TRIG-01, TRIG-02, TRIG-03, TRIG-04, TRIG-05
**Success Criteria** (what must be TRUE):
  1. Confirmed arrival/exit posts an `IMPORTANCE_HIGH` notification (silent channel) with `FullScreenIntent` that launches `AlarmTriggerActivity` even over a locked screen (`showWhenLocked`, `turnScreenOn`, `FLAG_KEEP_SCREEN_ON`).
  2. Trigger screen displays an animated pulse, large destination nickname, and a `SlideToDismiss` gesture while `AlarmAudioController` plays `USAGE_ALARM` audio (5–8s gradual fade-in) and rhythmic vibration, bypassing Silent/DND mode.
  3. Completing `SlideToDismiss` immediately stops audio and vibration, disables the triggered alarm in Room, and stops `LocationMonitorService` when no other alarms remain active.
  4. In `BuildConfig.DEBUG` builds, `MockRouteSimulator` lets the developer inject simulated route coordinates to verify the complete tracking-to-lock-screen-trigger flow without riding transit.
**Plans:** 3/3 plans complete

Plans:
**Wave 1**
- [x] 04-01-PLAN.md — `AlarmAudioController` (`USAGE_ALARM` 6s fade-in + `VibratorManager`), silent `arrival_alarm_channel` + `setFullScreenIntent`, and `LocationMonitorService` trigger bridge

**Wave 2** *(blocked on Wave 1 completion)*
- [x] 04-02-PLAN.md — `AlarmTriggerActivity` lock-screen UI, `SlideToDismiss` (`>= 85%`) + `BackHandler`, `AlarmTriggerViewModel` cleanup, and Android 14+ `canUseFullScreenIntent()` Home banner

**Wave 3** *(blocked on Wave 2 completion)*
- [x] 04-03-PLAN.md — `BuildConfig.DEBUG` `MockRouteSimulator`, `ACTION_INJECT_MOCK_LOCATION` in `LocationMonitorService`, and `DebugSimulatorSheet`
**UI hint**: yes

## Progress

**Execution Order:**
Phases execute in numeric order: 1 → 2 → 3 → 4 → 4.1

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 1. Foundation, Persistence & Reactive Home | 5/5 | Complete    | 2026-12-29 |
| 2. Modal Map Editor & Geo Math | 3/3 | Complete    | 2026-12-29 |
| 3. Adaptive Background Location Engine | 3/3 | Complete    | 2026-12-29 |
| 4. Lock-Screen Trigger, Audio & Debug Simulator | 3/3 | Complete    | 2026-12-29 |
| 4.1. Address tech debt: audit & nyquist | 1/1 | Complete    | 2026-12-29 |

### Phase 04.1: Address tech debt: audit & nyquist (INSERTED)

**Goal:** Resolve all 8 tech debt items from `v1.0-MILESTONE-AUDIT.md` (3-source requirement traceability, Kotlin 2.2 `@param:ApplicationContext` warning, Phase 1-2 audit/UAT reconciliation, and Nyquist `VALIDATION.md` validation).
**Requirements**: HOME-01, LOC-01, LOC-02, LOC-03, LOC-04, LOC-05
**Depends on:** Phase 4
**Plans:** 1/1 plans complete

Plans:
- [x] 04.1-01-PLAN.md — Fix `@param:ApplicationContext` warning, add Phase 3 `requirements-completed` frontmatter, reconcile Phase 1-2 `REQUIREMENTS.md`/`UAT`/`VERIFICATION`, and validate `01..04-VALIDATION.md`
