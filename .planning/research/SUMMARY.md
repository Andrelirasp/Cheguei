# Project Research Summary

**Project:** Cheguei
**Domain:** Offline-First Android Location-Based Commuter Alarm (Kotlin, Jetpack Compose, MapLibre, ForegroundService)
**Researched:** 2026-12-29
**Confidence:** MEDIUM

## Executive Summary

Cheguei is an offline-first, 100% free, ad-free Android commuter alarm built in Kotlin and Jetpack Compose. Unlike legacy GPS alarm apps that rely on Google Maps billing, noisy telemetry dashboards, or Android's `GeofencingClient` (which suffers 2–5 minute Doze and OEM batching delays), experts build reliable transit alarms around an explicit `ForegroundService` (`foregroundServiceType="location"`) driving `FusedLocationProviderClient` with distance-adaptive polling, paired with a zero-billing MapLibre vector map and native `Geocoder`.

The recommended approach centers on a clean single-module (`:app`) architecture with pure Kotlin domain engines (`GeoRadiusCalculator`, `PollingPolicy`, `TriggerValidator`), a `@Singleton MonitorStateHolder` (`StateFlow<MonitorState>`) bridging the background service to `HomeViewModel`, Room + DataStore persistence, and a dedicated lock-screen `AlarmTriggerActivity` launched via `IMPORTANCE_HIGH` `FullScreenIntent` with gradual `USAGE_ALARM` audio fade-in and a sleepy-safe `SlideToDismiss` gesture. All UI copy and visual hierarchy stay calm and commuter-first, hiding raw GPS jitter and surfacing signal warnings only after prolonged loss (>30s).

The primary risks are platform-specific: (1) MapLibre `MapView` lifecycle leaks, `SurfaceView` z-order glitches, and gesture conflicts inside Compose's `ModalBottomSheet`; (2) Android 14/15 `ForegroundServiceStartNotAllowedException` and `USE_FULL_SCREEN_INTENT` permission revocation; (3) GPS multipath/tunnel spikes causing premature wake-ups; and (4) aggressive OEM task killers (Xiaomi HyperOS/MIUI, Samsung One UI). These are mitigated by forcing `textureMode(true)` and `requestDisallowInterceptTouchEvent`, enforcing foreground-only service starts, gating triggers on monotonic freshness (`elapsedRealtimeNanos`), accuracy thresholds, and 2 consecutive hits, and guiding users through Play-Store-safe battery and full-screen intent settings.

## Key Findings

### Recommended Stack

The stack is anchored on modern Android tooling (AGP `9.1.1` with built-in Kotlin `2.2.10` and KSP `2.3.16` — omitting `kapt` and `org.jetbrains.kotlin.android`), Jetpack Compose Material 3 Dark Mode, Hilt `2.61` for DI across `Application`, `ViewModel`, and `Service`, Room `2.8.5` + DataStore `1.3.0` for local persistence, and MapLibre Native `13.7.1` + Play Services Location `21.4.0` for zero-cost mapping and adaptive GPS polling. See [STACK.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/STACK.md) for full `libs.versions.toml` and compatibility details.

**Core technologies:**
- **AGP `9.1.1` + Built-in Kotlin `2.2.10` + KSP `2.3.16`:** Modern Android build toolchain (requires Gradle `9.3.1+`, JDK `17+`); replaces incompatible `kapt` for Hilt and Room.
- **Jetpack Compose BOM `2026.12.00` + Hilt `2.61`:** Declarative Material 3 Dark Mode UI and compile-time DI across `HomeViewModel`, `LocationMonitorService`, and `AlarmTriggerActivity`.
- **Room `2.8.5` + DataStore `1.3.0`:** Offline-first SQLite persistence (`location_alarms`) with reactive `Flow` and non-blocking preference storage.
- **MapLibre Native `13.7.1` + OpenFreeMap Dark + Native `Geocoder`:** 100% free, zero-API-key vector map rendering true geographic meter circles via `GeoJsonSource` + 64-vertex `Polygon`.
- **Play Services Location `21.4.0`:** `FusedLocationProviderClient` with `LocationRequest.Builder` inside a `ForegroundService` for deterministic commuter polling.

### Expected Features

Users expect reliable background tracking, map pin placement with readable addresses, adjustable radius, `ENTER`/`EXIT` modes, quick toggles for saved stops, lock-screen wake-up over Silent/DND, and OEM battery guidance. Cheguei differentiates through humanized copy, a calm monitoring card, a single-modal map editor, adaptive battery-saving polling, anti-false-trigger hysteresis, sleepy-safe `SlideToDismiss`, and gradual audio fade-in. See [FEATURES.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/FEATURES.md) for the full matrix.

**Must have (table stakes):**
- Map pin placement with native `Geocoder` reverse geocoding (with offline fallback) and adjustable geographic radius (200m–5000m).
- Saved alarms list with one-tap toggle, `ENTER` (*"Avise ao chegar"*) / `EXIT` (*"Avise ao sair"*) modes, and persistent monitoring notification.
- Reliable `ForegroundService` background tracking, lock-screen `AlarmTriggerActivity` (`FullScreenIntent`), `USAGE_ALARM` DND/silent override + vibration, and OEM battery optimization guidance.

**Should have (competitive differentiators):**
- Humanized nickname-first hierarchy, calm active monitoring card (hiding raw telemetry), and single `ModalBottomSheet` map editor.
- Adaptive distance-based `PollingPolicy` (>5km, 1–5km, <1km) and `TriggerValidator` (accuracy gate + 2 consecutive hits).
- Sleepy-safe `SlideToDismiss`, 5–8s gradual audio fade-in, 100% free/zero-API-key stack, and `BuildConfig.DEBUG` route simulator.

**Defer (v1.x / v2+):**
- Headphone-only routing with speaker fallback and native `Geocoder` text search (v1.x).
- Recurring weekday/time schedules, subway tunnel dead-reckoning, and custom ringtone picker (v2+).
- *Explicit anti-features:* `GeofencingClient`, `ACCESS_BACKGROUND_LOCATION` in MVP, Google Maps/Places API, user accounts, ads.

### Architecture Approach

A single `:app` Gradle module organized by feature and layer (`di/`, `data/`, `domain/`, `service/`, `alarm/`, `ui/`) keeps build times fast while isolating pure Kotlin geo/polling logic from Android framework classes for 100% JVM unit testability. See [ARCHITECTURE.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/ARCHITECTURE.md) for component diagrams and data flows.

**Major components:**
1. **`AlarmRepository` (Room + DataStore):** Single source of truth for saved alarms and active alarm ID, surviving process death.
2. **`MonitorStateHolder` (`@Singleton StateFlow<MonitorState>`):** Unidirectional reactive bridge between `LocationMonitorService` and `HomeViewModel` (replaces deprecated `LocalBroadcastManager` and `IBinder` boilerplate).
3. **`LocationMonitorService` + `PollingPolicy` + `TriggerValidator` + `GeoRadiusCalculator`:** `START_STICKY` `ForegroundService` (`foregroundServiceType="location"`) that computes Haversine distance, scales `LocationRequest` priority/intervals, validates fixes, and fires `FullScreenIntent` notifications.
4. **`AlarmEditorSheet` + `MapLibreEditorView`:** `ModalBottomSheet` hosting `MapView` with lifecycle forwarding, touch interception, and 64-vertex GeoJSON polygon updates.
5. **`AlarmTriggerActivity` + `AlarmAudioController` + `SlideToDismiss`:** Dedicated lock-screen activity with `USAGE_ALARM` volume ramp and rhythmic `VibratorManager` waveform.

### Critical Pitfalls

See [PITFALLS.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/PITFALLS.md) for the complete 9-pitfall catalog, verification checklist, and recovery costs.

1. **MapLibre `MapView` Lifecycle Leak, `SurfaceView` Glitch & Gesture Conflict in `ModalBottomSheet`:** Always initialize `MapLibre.getInstance(this)` in `Application.onCreate()`, set `.textureMode(true)` on `MapLibreMapOptions`, tear down `MapView` in `DisposableEffect.onDispose`, and attach an `OnTouchListener` calling `requestDisallowInterceptTouchEvent(true)` (with `sheetGesturesEnabled = false`).
2. **`CircleLayer` Screen-Pixel Trap & `Geocoder` Offline Hang:** Never use `CircleLayer` for alarm radius; update an existing `GeoJsonSource` with a 64-vertex spherical `Polygon`. Wrap `Geocoder` in `Dispatchers.IO` + `withTimeoutOrNull(3_000L)` and fall back gracefully offline.
3. **Android 14/15 `ForegroundServiceStartNotAllowedException`:** Start `LocationMonitorService` only from foreground UI actions after verifying `ACCESS_FINE_LOCATION`, call `startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` immediately in `onStartCommand()`, and catch `ForegroundServiceStartNotAllowedException` cleanly.
4. **GPS Jumps, Stale Fixes & Tunnel False Triggers:** Reject fixes using monotonic `elapsedRealtimeNanos` (>15s), enforce `accuracy <= 100f && accuracy <= radiusMeters / 2f`, require 2 consecutive hits, and sanity-check impossible speeds (>70 m/s).
5. **Android 14/15 `USE_FULL_SCREEN_INTENT` Revocation, Audio Trap & OEM Killers:** Check `NotificationManager.canUseFullScreenIntent()` and link to `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`; call `setSound(null, null)` on the alarm `NotificationChannel` so `AlarmAudioController` (`USAGE_ALARM` + `AUDIOFOCUS_GAIN_TRANSIENT`) controls fade-in without double-chime; use Play-safe `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` with OEM-specific guidance.

## Implications for Roadmap

Based on the bottom-up dependency chain in [ARCHITECTURE.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/ARCHITECTURE.md) and the pitfall-to-phase mapping in [PITFALLS.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/PITFALLS.md), a **4-phase roadmap** is recommended:

### Phase 1: Foundation, Persistence & Reactive Home
**Rationale:** Every upper layer (`AlarmEditorSheet`, `LocationMonitorService`, `AlarmTriggerActivity`) reads/writes `LocationAlarm` via `AlarmRepository` and observes `MonitorStateHolder`. Establishing AGP 9.1.1 + KSP + Hilt + Room + Material 3 Dark Mode first prevents throwaway wiring.
**Delivers:** `ChegueiApp` (`MapLibre.getInstance(this)`), Gradle version catalog (`libs.versions.toml`), Room (`AlarmEntity`, `AlarmDao`), DataStore, `AlarmRepository`, `MonitorStateHolder`, `HomeViewModel`, and `HomeScreen` (calm active card, saved alarms list with toggles, `+` FAB).
**Addresses:** Saved alarms list with quick toggle, humanized nickname-first hierarchy, calm active monitoring card.
**Avoids:** `kapt` / `kotlin-android` AGP 9 plugin conflicts; `LocalBroadcastManager` / `IBinder` coupling.

### Phase 2: Modal Map Editor & Geo Math
**Rationale:** Depends only on Phase 1's `AlarmRepository` and `LocationAlarm` model, and produces `GeoRadiusCalculator` which is directly reused by Phase 3's `LocationMonitorService`.
**Delivers:** Pure Kotlin `GeoRadiusCalculator` (Haversine + 64-vertex spherical GeoJSON `Polygon`), `MapLibreEditorView` (`textureMode(true)`, `LifecycleEventObserver` + `DisposableEffect`, `requestDisallowInterceptTouchEvent`), `GeocoderHelper` (API 33+ async + timeout fallback), and `AlarmEditorSheet` (`ModalBottomSheet` with radius slider 200m–5000m, `Ao chegar`/`Ao sair` chips, gradual sound/vibration toggles).
**Uses:** MapLibre Native `13.7.1`, OpenFreeMap Dark style, native `Geocoder`.
**Implements:** `domain/geo/` and `ui/editor/`.
**Avoids:** `MapView` GL leaks and `SurfaceView` clipping; `ModalBottomSheet` stealing vertical map pans; `CircleLayer` pixel-radius bug; offline `Geocoder` hangs.

### Phase 3: Adaptive Background Location Engine
**Rationale:** Plugs directly into Phase 1's `MonitorStateHolder` and `AlarmRepository`, and reuses Phase 2's `GeoRadiusCalculator.distanceMeters()`.
**Delivers:** Pure Kotlin `PollingPolicy` and `TriggerValidator` (with full JVM unit tests), `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`), `MonitorNotificationFactory` (persistent monitoring notification), runtime permission flow (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`), and `BatteryOptimizationCard` (OEM-aware guidance).
**Addresses:** Reliable background monitoring, adaptive distance-based polling, anti-false-trigger validation, persistent notification, OEM battery optimization guidance.
**Avoids:** `GeofencingClient` Doze delays; `ForegroundServiceStartNotAllowedException`; stale `location.time` / multipath GPS false triggers; Play Store `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` rejection.

### Phase 4: Lock-Screen Trigger, Audio & Debug Simulator
**Rationale:** Completes the end-to-end trigger sink from Phase 3's `TriggerValidator` and enables deterministic full-route verification without riding transit.
**Delivers:** `AlarmTriggerActivity` (`showWhenLocked`, `turnScreenOn`, `FLAG_KEEP_SCREEN_ON`), `SlideToDismiss` gesture, `AlarmAudioController` (`USAGE_ALARM`, `AUDIOFOCUS_GAIN_TRANSIENT`, 5–8s `0.1f -> 1.0f` fade-in, `VibratorManager` waveform), `IMPORTANCE_HIGH` `FullScreenIntent` (`MODE_BACKGROUND_ACTIVITY_START_ALLOWED`, `setSound(null, null)` channel) + `canUseFullScreenIntent()` check, and `BuildConfig.DEBUG` `MockRouteSimulator`.
**Addresses:** Lock-screen full-screen alarm, silent/DND audio override + vibration, sleepy-safe `SlideToDismiss`, gradual fade-in, debug route simulator.
**Avoids:** Android 14/15 `FullScreenIntent` silent degradation; double-chime notification channel conflict; accidental groggy-tap dismissal; exported component / debug-leak security mistakes.

### Phase Ordering Rationale

- **Bottom-up dependency flow:** Persistence & state bridge (Phase 1) → Geo math & alarm creation (Phase 2) → Background tracking & validation (Phase 3) → Lock-screen alarm output & simulation (Phase 4).
- **Zero wasted code:** `GeoRadiusCalculator` built in Phase 2 is immediately consumed by Phase 3; `MonitorStateHolder` built in Phase 1 is populated by Phase 3 and transitioned to `Triggered` in Phase 4.
- **Testability early:** Pure Kotlin `GeoRadiusCalculator`, `PollingPolicy`, and `TriggerValidator` can be unit-tested on the JVM with JUnit/MockK/Turbine before physical device testing.

### Research Flags

Phases likely needing deeper research/verification during planning:
- **Phase 2 (Modal Map Editor & Geo Math):** Complex Compose-to-View interop (`MapView` `textureMode(true)` inside Material 3 `ModalBottomSheet` with `sheetGesturesEnabled = false`) and API 33+ `GeocodeListener` behavior.
- **Phase 3 (Adaptive Background Location Engine):** Android 14/15 `FOREGROUND_SERVICE_LOCATION` runtime permission/start constraints and exact OEM battery-settings intents.
- **Phase 4 (Lock-Screen Trigger, Audio & Debug Simulator):** Android 14/15 `canUseFullScreenIntent()` + `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED` flags and OEM `USAGE_ALARM` audio focus/routing quirks.

Phases with standard patterns (skip `research-phase`):
- **Phase 1 (Foundation, Persistence & Reactive Home):** Well-documented standard Hilt, Room, DataStore, and Material 3 Compose patterns.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | External library versions (AGP `9.1.1`, Hilt `2.61`, Room `2.8.5`, MapLibre `13.7.1`) verified via Context7 & official Android/Maven docs; AGP 9.x + KSP 2.3.x compatibility should be verified on first Gradle sync. |
| Features | MEDIUM | Competitor landscape and OEM battery pain points verified via web search; product scope and UX tone locked in `PROJECT.md`. |
| Architecture | MEDIUM | Verified against Context7 MapLibre Native & Hilt docs plus Android 14/15 FGS/FSI guidelines. |
| Pitfalls | HIGH | Specific failure modes (`SurfaceView` in `ModalBottomSheet`, `CircleLayer` vs GeoJSON, `ForegroundServiceStartNotAllowedException`, `USE_FULL_SCREEN_INTENT`, `elapsedRealtimeNanos`) are well-documented Android/MapLibre behaviors. |

**Overall confidence:** MEDIUM

### Gaps to Address

- **AGP `9.1.1` + Hilt `2.61` + KSP `2.3.16` Gradle Sync:** Verify exact plugin/dependency resolution in the local Android Studio/Gradle environment during Phase 1 setup.
- **Physical OEM Device Validation:** Emulators do not reproduce Xiaomi HyperOS/MIUI or Samsung One UI background killing, nor `USE_FULL_SCREEN_INTENT` revocation on Play-installed builds; validate Phases 3 & 4 on physical hardware.
- **MapLibre `textureMode(true)` Performance in `ModalBottomSheet`:** Confirm smooth frame pacing and zero memory leaks across repeated sheet open/close cycles in Phase 2.
- **Bluetooth Earbud `USAGE_ALARM` Routing:** OEMs differ on routing `USAGE_ALARM` to speaker vs Bluetooth; verify behavior during Phase 4 physical testing (speaker-fallback/headphone-only mode remains scoped for v1.x).

## Sources

### Primary (HIGH confidence)
- `PROJECT.md` — Cheguei product vision, zero-billing constraints, humanized UX philosophy, and 4-phase scope
- Context7 `/maplibre/maplibre-native` — `MapView` lifecycle, `textureMode`, `GeoJsonSource.setGeoJson()`, `FillLayer`/`LineLayer`
- Context7 `/websites/dagger_dev_hilt` — Hilt `2.61` Gradle, KSP, and `@AndroidEntryPoint` `Service` setup

### Secondary (MEDIUM confidence)
- Official Android Developers (`developer.android.com`) — AGP `9.1.1` built-in Kotlin, Gradle `9.3.1`, Compose BOM `2026.12.00`, Room `2.8.5`, DataStore `1.3.0`, `FOREGROUND_SERVICE_LOCATION`, `USE_FULL_SCREEN_INTENT`, `Geocoder.GeocodeListener`
- Maven Central / GitHub Releases — KSP `2.3.16`, Coroutines `1.11.0`, MockK `1.14.13`, Turbine `1.2.1`
- Competitor & OEM power-management analysis (*Wake Me There*, *Don't Miss the Stop*, *Naplarm*, *DontKillMyApp*)

---
*Research completed: 2026-12-29*
*Ready for roadmap: yes*
