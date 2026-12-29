# Cheguei

## What This Is

**Cheguei** is a 100% free, ad-free, offline-first Android location-based alarm app built in Kotlin with Jetpack Compose and Material 3 (Dark Mode). Designed for commuters and travelers (using public transit or traveling while tired), it replaces anxious GPS-jargon interfaces with a calm, high-reliability, human-centered experience that wakes the user reliably at the right distance before their stop.

## Core Value

**Absolute reliability on arrival without battery drain or false triggers:** When a user activates an alarm and closes their eyes, the app must reliably monitor their location in the background and wake them on time—even on locked screens and in silent/DND mode.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] **Foundation & Persistence:** Android project setup with Kotlin, Jetpack Compose, Material 3 Dark Mode, Room (`AlarmEntity`, `AlarmDao`, `AlarmRepository`), DataStore Preferences, and Hilt dependency injection.
- [ ] **Home Screen:** Clean state-driven Home displaying an active monitoring highlight card (radar pulse animation, destination label, real-time remaining distance), clickable list of saved location alarms (with toggle and edit), and a single `+` FAB.
- [ ] **Modal Map Editor:** `ModalBottomSheet` over Home with embedded MapLibre (`MapView` via `AndroidView` + `LifecycleEventObserver`), touch conflict prevention (`requestDisallowInterceptTouchEvent`), tap-to-place pin, dynamic 64-vertex spherical GeoJSON polygon for real-meter radius visualization, distance slider (e.g., 200m–5000m), `Ao chegar` / `Ao sair` (`ENTER`/`EXIT`) selector, gradual sound & vibration switches, and native `Geocoder` reverse geocoding.
- [ ] **Adaptive Background Location Engine:** `LocationMonitorService` (`foregroundServiceType="location"`) using `FusedLocationProviderClient` with adaptive `PollingPolicy` (>5 km: `BALANCED_POWER_ACCURACY` 30–60s; 1–5 km: `HIGH_ACCURACY` 10–15s; <1 km: `HIGH_ACCURACY` 2–3s), `TriggerValidator` (accuracy filter `<= 100f` and `<= radiusMeters / 2`, plus 2 consecutive hits), `MonitorStateHolder` (`StateFlow<MonitorState>`), and reassuring persistent notification.
- [ ] **Lock-Screen Alarm & Audio:** Dedicated `AlarmTriggerActivity` (`setShowWhenLocked`, `setTurnScreenOn`, `FLAG_KEEP_SCREEN_ON`) triggered via `IMPORTANCE_HIGH` notification with `setFullScreenIntent`, animated pulse, large destination label, `SlideToDismiss` gesture to prevent accidental dismissal, and `AlarmAudioController` (`AudioAttributes.USAGE_ALARM`, gradual fade-in from `0.1f` over 5–8s, `VibratorManager` rhythmic waveform).
- [ ] **Battery Optimization & Debug Simulation:** Gentle onboarding/card checking `PowerManager.isIgnoringBatteryOptimizations()` to guide users on OEMs (HyperOS/MIUI, One UI), plus a `BuildConfig.DEBUG`-only route simulation shortcut to inject mock coordinates for testing and portfolio demos.

### Out of Scope

- **Paid tiers, ads, or subscriptions** — Explicitly 100% free and ad-free.
- **Google Maps / Places API** — Avoids billing account requirements and per-request autocomplete fees; MapLibre + OpenFreeMap + native `Geocoder` is zero-cost at any scale.
- **`ACCESS_BACKGROUND_LOCATION` permission in MVP** — Unnecessary when monitoring starts explicitly in foreground via `ForegroundService` (`foregroundServiceType="location"`).
- **Recurring weekday/time schedules & headphone-only routing** — Deferred to v2/post-MVP to keep v1 focused on core reliability.
- **Raw GPS metrics on Home (e.g. `±4 m` corner badges) or duplicate controls** — Deliberately removed to reduce technical noise and cognitive friction.

## Context

- **Target Purpose:** Personal use and Android engineering portfolio showcase (demonstrating real-world `ForegroundService` lifecycle handling, adaptive location polling, lock-screen `FullScreenIntent`, and MapLibre GeoJSON rendering).
- **UX Philosophy (Humanized Commuter Design):**
  - Prioritize short nicknames ("Casa", "Trabalho") over raw street addresses; keep addresses as subtle subtitles.
  - Replace robotic copy with human phrasing ("Avise ao chegar" / "Avise ao sair", "Acordar 1 km antes").
  - Reassuring monitoring state without technical clutter; only surface GPS warnings if signal is weak/lost for >30s.
  - One-handed, sleepy-safe dismissal via `SlideToDismiss`.

## Constraints

- **Map SDK & Style (Locked):** `org.maplibre.gl:android-sdk:13.7.1` with OpenFreeMap dark style `https://tiles.openfreemap.org/styles/dark` (zero API key, zero billing). Must call `MapLibre.getInstance(context)` in `Application`.
- **Radius Rendering (Locked):** Must use `GeoJsonSource` + 64-vertex spherical `Polygon` + `FillLayer`/`LineLayer` updated via `setGeoJson()` — NEVER `CircleLayer` (which renders in screen pixels, not geographic meters).
- **Location Architecture (Locked):** Must use `FusedLocationProviderClient` inside `ForegroundService` + `StateFlow` (`MonitorStateHolder`) — NEVER `GeofencingClient` (2–5 min Doze delays) and NEVER `LocalBroadcastManager` (deprecated).
- **Permissions (MVP Locked):** `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` only (no `ACCESS_BACKGROUND_LOCATION`).
- **UI Stack:** Jetpack Compose + Material 3 Dark Mode.
- **DI & Persistence:** Hilt + Room (`location_alarms` table) + DataStore Preferences.
- **Suggested 4-Phase Structure:**
  1. Foundation & Data (Compose + M3 Dark + Room + Hilt + static/reactive HomeScreen)
  2. Modal Editor + MapLibre (`ModalBottomSheet`, `MapView` lifecycle, touch intercept, 64-vertex GeoJSON polygon, slider, `Geocoder`)
  3. Location Engine (`LocationMonitorService`, `PollingPolicy`, `TriggerValidator`, `MonitorStateHolder`, persistent notification)
  4. Trigger & Audio (`AlarmTriggerActivity`, `SlideToDismiss`, `FullScreenIntent`, `AlarmAudioController` fade-in + `BuildConfig.DEBUG` mock route simulator)

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| App name: Cheguei | Matches workspace and natural Brazilian Portuguese commuter framing | — Pending |
| Dependency Injection: Hilt | Standard Android DI, strong portfolio signal | — Pending |
| MapLibre 13.7.1 + OpenFreeMap Dark | 100% free, BSD-licensed, no API key or billing account required | — Pending |
| `FusedLocationProviderClient` + `ForegroundService` over `GeofencingClient` | Real-time reliability without 2–5 min Doze/OEM delays | — Pending |
| Single `ModalBottomSheet` for alarm creation/editing | Eliminates fragmented screens and duplicated slider controls | — Pending |

## Evolution

This document evolves at phase transitions and milestone boundaries.

**After each phase transition** (via `/gsd-transition`):
1. Requirements invalidated? → Move to Out of Scope with reason
2. Requirements validated? → Move to Validated with phase reference
3. New requirements emerged? → Add to Active
4. Decisions to log? → Add to Key Decisions
5. "What This Is" still accurate? → Update if drifted

**After each milestone** (via `/gsd-complete-milestone`):
1. Full review of all sections
2. Core Value check — still the right priority?
3. Audit Out of Scope — reasons still valid?
4. Update Context with current state

---
*Last updated: 2026-12-29 after initialization*
