# Cheguei

## What This Is

**Cheguei** is a 100% free, ad-free, offline-first Android location-based alarm app built in Kotlin with Jetpack Compose and Material 3 (Dark Mode). Designed for commuters and travelers (using public transit or traveling while tired), it replaces anxious GPS-jargon interfaces with a calm, high-reliability, human-centered experience that wakes the user reliably at the right distance before their stop.

## Core Value

**Absolute reliability on arrival without battery drain or false triggers:** When a user activates an alarm and closes their eyes, the app must reliably monitor their location in the background and wake them on time—even on locked screens and in silent/DND mode.

## Current Milestone: v1.1 Fone, Auto-Update & Agenda

**Goal:** Tornar o Cheguei mais prático no uso diário com áudio exclusivo para fones, agendamentos recorrentes por dia/horário, atualização in-app via GitHub Releases e fluxo de release local assinada.

**Target features:**
- **`AUDIO-01`:** Roteamento exclusivo para fones (Bluetooth/cabeado) com fallback automático para alto-falante se desconectar.
- **`SCHED-01`:** Agendamento recorrente por dias da semana e janela de horário para armar/desarmar alarmes automaticamente.
- **`UPD-01`:** Checagem e instalação de atualização in-app via GitHub Releases (`releases/latest`, limite 1x/24h no `DataStore` + botão manual, SHA-256, `FileProvider`, `REQUEST_INSTALL_PACKAGES`).
- **`REL-01`:** Build release assinada com keystore fixo fora do Git e script local de publicação (`gh release create` + `checksum.txt`).

## Requirements

### Validated

- ✓ **FOUND-01..03 (Foundation & Persistence):** AGP 9.1.1, Kotlin 2.2.10, KSP 2.3.16, Jetpack Compose Material 3 Dark Mode, Hilt 2.61, Room (`location_alarms`), DataStore Preferences, and `MonitorStateHolder` (`StateFlow<MonitorState>`) — v1.0
- ✓ **HOME-01..04 (Home Screen):** Active-first alarm list with inline `AlarmStatusDot` (`3c365d6`), `+` FAB, edit-on-tap, and >30s weak-GPS warning — v1.0
- ✓ **EDIT-01..05 (Modal Map Editor):** Single `ModalBottomSheet` with MapLibre `13.7.1` (`textureMode(true)`), OpenFreeMap Dark style, tap-to-pin + native `Geocoder` reverse & text search (`4cb4575`), 64-vertex spherical GeoJSON polygon slider (200m–5000m), `ENTER`/`EXIT` chips, gradual audio & vibration toggles, and confirmed delete — v1.0
- ✓ **LOC-01..05 (Adaptive Background Location Engine):** `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`), `FusedLocationProviderClient`, distance-adaptive `PollingPolicy`, 2-hit `TriggerValidator`, persistent notification with *"Parar monitoramento"*, Just-in-Time permissions, and OEM battery guidance — v1.0
- ✓ **TRIG-01..05 (Lock-Screen Trigger, Audio & Debug Simulator):** `AlarmTriggerActivity` via `FullScreenIntent`, `SlideToDismiss` (>= 85%), `AlarmAudioController` (`USAGE_ALARM` 6s fade-in + `Ringtone` fallback + `VibratorManager`), Room/Service cleanup on dismiss, and `BuildConfig.DEBUG` `MockRouteSimulator` — v1.0

### Active

- [ ] **AUDIO-01:** Headphone-only audio routing mode (Bluetooth/wired) with automatic speaker fallback if headphones disconnect.
- [ ] **SCHED-01:** Recurring weekday/time-window schedules to auto-arm and disarm commute alarms.
- [ ] **UPD-01:** Lightweight in-app auto-update via public GitHub Releases API (`releases/latest`), max 1x/24h DataStore throttle + manual check button, download progress to `cacheDir`, SHA-256 checksum validation, Android 8+ `canRequestPackageInstalls()` flow, and `FileProvider` install (`REQUEST_INSTALL_PACKAGES`).
- [ ] **REL-01:** Fixed-keystore release signing configuration (`.jks` outside Git) and local publish script (`./gradlew assembleRelease` + `sha256sum` + `gh release create`).

### Out of Scope

- **Paid tiers, ads, or subscriptions** — Explicitly 100% free and ad-free.
- **Google Maps / Places API** — Avoids billing account requirements and per-request autocomplete fees; MapLibre + OpenFreeMap + native `Geocoder` is zero-cost at any scale.
- **`ACCESS_BACKGROUND_LOCATION` permission in MVP** — Unnecessary when monitoring starts explicitly in foreground via `ForegroundService` (`foregroundServiceType="location"`).
- **Recurring weekday/time schedules & headphone-only routing** — Deferred to v2/post-MVP to keep v1 focused on core reliability.
- **Raw GPS metrics on Home (e.g. `±4 m` corner badges) or duplicate controls** — Deliberately removed to reduce technical noise and cognitive friction.
- **Dead-reckoning (`LOC-V2-01`) in v1.1** — Deferred to v2.0; inertial sensor drift calibration and field testing would delay v1.1 without proportional value.

## Context

- **Shipped v1.0 MVP (2026-12-29):** 5 phases (15 plans, 35 tasks), 12 JVM test suites (69/69 tests passing), verified on physical Android device (`686e8344`).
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
| App name: Cheguei | Matches workspace and natural Brazilian Portuguese commuter framing | ✓ Good |
| Dependency Injection: Hilt | Standard Android DI, strong portfolio signal | ✓ Good |
| MapLibre 13.7.1 + OpenFreeMap Dark | 100% free, BSD-licensed, no API key or billing account required | ✓ Good |
| `FusedLocationProviderClient` + `ForegroundService` over `GeofencingClient` | Real-time reliability without 2–5 min Doze/OEM delays | ✓ Good |
| Single `ModalBottomSheet` for alarm creation/editing | Eliminates fragmented screens and duplicated slider controls | ✓ Good |
| Inline `AlarmStatusDot` on Home (`3c365d6`) | Replaced `ActiveMonitorCard` to keep Home calmer; remaining distance stays in persistent notification | ✓ Good |
| `RingtoneManager.getRingtone` fallback in `AlarmAudioController` (`4101c97`) | Prevents `SecurityException` on HyperOS/MIUI when `MediaPlayer.setDataSource` hits restricted alarm URIs | ✓ Good |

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
*Last updated: 2026-12-29 for milestone v1.1*
