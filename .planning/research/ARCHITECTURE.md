# Architecture Research: v2.0 Tunnel Dead-Reckoning & ScheduleReceiver Hardening

**Domain:** Offline-first Android Location Alarm (`Cheguei` v2.0)
**Researched:** 2026-12-30
**Confidence:** HIGH (verified directly against existing `Cheguei` v1.1 codebase)

## Standard Architecture

### System Overview

v2.0 integrates **inertial dead-reckoning (`LOC-V2-01`)** and **schedule edge-case hardening (`SCHED-03`)** into Cheguei's existing 4-layer architecture without altering the locked `ForegroundService` + `StateFlow` + `AlarmManager` boundaries or adding any runtime permissions.

```
┌─────────────────────────────────────────────────────────────────────────┐
│                            UI Layer (Compose)                           │
│  HomeScreen ◄── HomeViewModel ◄── MonitorStateHolder (StateFlow)        │
│  AlarmTriggerActivity ◄── AlarmTriggerViewModel                         │
└───────────────────────────────▲─────────────────────────────────────────┘
                                │ (observes StateFlow & Room Flow)
┌───────────────────────────────┴─────────────────────────────────────────┐
│                        Service & Broadcast Layer                        │
│                                                                         │
│  LocationMonitorService (FGS)              ScheduleReceiver             │
│   ├── FusedLocationProviderClient           ├── ScheduleAlarmManager    │
│   ├── InertialSensorTracker [NEW]           ├── ScheduleWindowCalc      │
│   ├── MonitoringNotificationHelper [MOD]    ├── AlarmAudioController    │
│   └── AlarmAudioController                  │   [INJECTED - MOD]        │
│          │                                  └── LocationServiceCtrl     │
├──────────┼──────────────────────────────────────────────────────────────┤
│          ▼              Domain Layer (Pure Kotlin, JVM-Testable)        │
│                                                                         │
│  PollingPolicy       TriggerValidator [MOD]   DeadReckoningEstimator    │
│                       ▲                        [NEW]                    │
│                       └──── LocationFix ◄──────┤                        │
│                             (isEstimated)      └── GeoUtils [MOD]       │
│  MonitorState [MOD: isDeadReckoning]                                    │
├─────────────────────────────────────────────────────────────────────────┤
│                            Data Layer (Room)                            │
│  AlarmRepository ◄── AlarmDao ◄── ChegueiDatabase (location_alarms)     │
└─────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Status | Responsibility | Implementation |
|-----------|--------|----------------|----------------|
| `DeadReckoningEstimator` | **NEW** | Pure-Kotlin position projection during GPS loss using last anchor fix, smoothed velocity, heading, and ZUPT motion gating; enforces drift/time caps | `domain/location/DeadReckoningEstimator.kt` (no `android.*` imports; injectable clock for JVM tests) |
| `InertialSensorTracker` | **NEW** | Lifecycle-gated `SensorManager` wrapper (`TYPE_LINEAR_ACCELERATION` + `TYPE_ROTATION_VECTOR`) emitting `InertialSample` only during GPS gaps | `service/InertialSensorTracker.kt` (interface + Android impl, matching `AlarmAudioController` pattern) |
| `GeoUtils` | **MODIFIED** | Add `bearingDegrees()` and `destinationPoint()` spherical math alongside existing `distanceMeters()` | `domain/geo/GeoUtils.kt` |
| `TriggerValidator` | **MODIFIED** | Evaluate estimated `LocationFix`es with stricter consecutive-hit count (`3` vs `2`) while keeping `lastGpsFix` isolated from estimated fixes for speed-jump checks | `domain/location/TriggerValidator.kt` |
| `MonitorState` | **MODIFIED** | Add `isDeadReckoning: Boolean = false` to `MonitorState.Monitoring` | `domain/model/MonitorState.kt` |
| `MonitoringNotificationHelper` | **MODIFIED** | Format humanized tunnel-estimation copy when `isDeadReckoning = true` | `service/MonitoringNotificationHelper.kt` |
| `LocationMonitorService` | **MODIFIED** | Feed GPS anchors to `DeadReckoningEstimator`, activate `InertialSensorTracker` on GPS gap (>8–10s), run dead-reckoning tick, and fall back to weak-signal (>30s/expired) | `service/LocationMonitorService.kt` |
| `ScheduleReceiver` | **MODIFIED** | Inject `AlarmAudioController` for explicit `stop()` on `END` in multi-alarm setups; retroactively call `armBySchedule()` on boot/time-change inside window | `service/ScheduleReceiver.kt` |

---

## New vs. Modified Components (Explicit Inventory)

### New Components
1. `domain/location/DeadReckoningEstimator.kt` — Pure-Kotlin estimator, `InertialSample`, and `DeadReckoningResult` (`Unavailable` / `Estimated`).
2. `service/InertialSensorTracker.kt` — `SensorTracker` interface + `AndroidInertialSensorTracker` (`SensorManager` listener for `TYPE_LINEAR_ACCELERATION` and `TYPE_ROTATION_VECTOR`, with `TYPE_ACCELEROMETER` fallback).

### Modified Components
1. `domain/geo/GeoUtils.kt` — Add `bearingDegrees(lat1, lng1, lat2, lng2): Float` and `destinationPoint(lat, lng, distanceMeters, bearingDegrees): Pair<Double, Double>`.
2. `domain/location/TriggerValidator.kt` — Add `val isEstimated: Boolean = false` to `LocationFix`; separate `lastGpsFix` from estimated fixes; require `REQUIRED_ESTIMATED_CONSECUTIVE_HITS = 3` when `fix.isEstimated`.
3. `domain/model/MonitorState.kt` — Add `val isDeadReckoning: Boolean = false` to `MonitorState.Monitoring`.
4. `service/MonitoringNotificationHelper.kt` — Add `isDeadReckoning: Boolean = false` parameter to `buildMonitoringNotification`, `updateMonitoringNotification`, and `formatMonitoringText`.
5. `service/LocationMonitorService.kt` — Integrate `DeadReckoningEstimator` and `InertialSensorTracker` into `handleLocation()`, the monitoring ticker loop, `ACTION_STOP_MONITORING`, and `onDestroy()`.
6. `service/ScheduleReceiver.kt` — Inject `AlarmAudioController`; call `alarmAudioController.stop()` in `disarmAndClearTriggerIfNeeded()`; call `alarmRepository.armBySchedule(alarm.id)` in `handleRescheduleAll()` when `insideWindow && !alarm.isEnabled`.
7. `ui/home/HomeUiState.kt` & `HomeViewModel.kt` (optional minor update) — Propagate `isDeadReckoning` if UI differentiates tunnel estimation from weak GPS.

---

## Architectural Patterns & Integration Details

### Pattern 1: Pure-Kotlin Estimator + Interface-Wrapped Sensor Tracker (`LOC-V2-01`)

**What:** Keep all dead-reckoning math, velocity smoothing, zero-velocity updates (ZUPT), and drift-cap logic in `DeadReckoningEstimator` (pure Kotlin), while `InertialSensorTracker` handles Android `SensorManager` registration behind a thin interface.
**Why:** Matches Cheguei's existing `TriggerValidator` (`nowElapsedNanos: () -> Long`) and `AlarmAudioController` (`AudioPlayerFactory` / `VibratorDriver`) patterns, enabling 100% deterministic JVM unit tests without Robolectric.

**Permission & Sensor Constraint:**
- Cheguei's MVP/v2.0 permission set is locked (`ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE`).
- **Do NOT use `Sensor.TYPE_STEP_DETECTOR` or `TYPE_STEP_COUNTER`**, as Android 10+ (API 29+) gates step sensors behind `ACTIVITY_RECOGNITION`.
- **Use `Sensor.TYPE_LINEAR_ACCELERATION`** (with `TYPE_ACCELEROMETER` high-pass fallback) + **`Sensor.TYPE_ROTATION_VECTOR`** at `SensorManager.SENSOR_DELAY_NORMAL` (~200 ms). Neither requires runtime permissions.

### Pattern 2: GPS-Isolated Speed Reference in `TriggerValidator` (`LOC-V2-01`)

**What:** `TriggerValidator` currently rejects fixes where implied speed from `lastAcceptedFix` exceeds `50.0 m/s`. If an estimated dead-reckoning fix overwrote `lastAcceptedFix`, a real GPS fix upon exiting a tunnel (correcting e.g. 400 m of drift in 2 s → 200 m/s) would be falsely rejected as a teleportation glitch.
**Do this instead:**
- Keep `lastAcceptedGpsFix: LocationFix?` updated **only** when `!fix.isEstimated`.
- Estimated fixes validate freshness and `accuracyMeters`, and increment `consecutiveHits[alarm.id]` up to `REQUIRED_ESTIMATED_CONSECUTIVE_HITS = 3` (vs `2` for real GPS).
- Because `DeadReckoningEstimator` inflates `fix.accuracyMeters` linearly with elapsed time/distance since the last GPS anchor, the existing per-alarm gate `if (fix.accuracyMeters > alarm.radiusMeters / 2f) continue` automatically prevents triggers once uncertainty exceeds half the alarm radius.

### Pattern 3: Drift & False-Trigger Guardrails (`LOC-V2-01`)

1. **Minimum Anchor Speed Gate:** Do not activate dead-reckoning if the last known GPS speed is `< 1.5 m/s` (~5.4 km/h). Prevents stationary indoor GPS loss from drifting.
2. **ZUPT (Zero-Velocity Update):** If `TYPE_LINEAR_ACCELERATION` variance stays below a motion threshold for >4–5 s (train stopped at a station), decay estimated speed toward `0f` rather than projecting constant motion.
3. **Hard Time & Distance Caps:** Expire dead-reckoning after `MAX_DURATION_MS = 180_000L` (3 min) or `MAX_DISTANCE_METERS = 3_000f`, returning `DeadReckoningResult.Unavailable`, unregistering `InertialSensorTracker` to save battery, and transitioning to `isWeakSignal = true`.
4. **Hysteresis on Activation:** Only start `InertialSensorTracker` when GPS gap exceeds `DEAD_RECKONING_ACTIVATION_MS = 8_000L` (8 s), and unregister immediately when a valid GPS fix arrives.

### Pattern 4: Multi-Alarm `END` Audio Stop & Retroactive Arming (`SCHED-03`)

**Gap 1 — Multi-Alarm `END` Audio Leak:**
Currently in `ScheduleReceiver.handleScheduleTransition(END)`:
- `disarmAndClearTriggerIfNeeded(alarmId)` cancels the notification and resets `MonitorStateHolder`, **but** if another alarm is enabled (`hasActive == true`), `locationServiceController.syncMonitoring(false)` is skipped. `LocationMonitorService` stays alive, so `onDestroy()` never runs `alarmAudioController.stop()`, leaving the alarm sound playing indefinitely.
- **Fix:** Inject `AlarmAudioController` (`@Singleton`) into `ScheduleReceiver` and call `alarmAudioController.stop()` inside `disarmAndClearTriggerIfNeeded(alarmId)` whenever `triggered?.alarmId == alarmId`. (`AlarmTriggerViewModel.observeAlarm` already finishes `AlarmTriggerActivity` when `isEnabled` becomes `false`.)

**Gap 2 — Retroactive Arming on Boot / Time Change:**
Currently in `ScheduleReceiver.handleRescheduleAll()`:
- When `insideWindow == true` and `alarm.isEnabled == false` (e.g., device was powered off across `START`, or system clock/timezone jumped into the window), the loop skips arming the alarm.
- **Fix:** In `handleRescheduleAll()`, when `insideWindow && !alarm.isEnabled`, call `alarmRepository.armBySchedule(alarm.id)` and set `tapToStartLabel = tapToStartLabel ?: alarm.label`. `scheduleAlarmManager.rescheduleAll(scheduledAlarms)` already schedules the upcoming `END` transition for in-window alarms.

---

## Data Flow

### Dead-Reckoning Flow (GPS Healthy → Tunnel → Exit)

```
[GPS Fix Valid]
    │
    ├─► DeadReckoningEstimator.onGpsFix(fix, speed, bearing)  [updates anchor, resets drift]
    ├─► InertialSensorTracker.stop()                          [zero sensor battery drain]
    └─► TriggerValidator.evaluate(fix, pendingAlarms)         [updates lastAcceptedGpsFix]

[GPS Gap > 8s (Tunnel Entry)]
    │
    ├─► InertialSensorTracker.start() ──► InertialSample ──► DeadReckoningEstimator
    │
    └─► Monitoring Ticker (every 2–3s):
          DeadReckoningEstimator.estimateCurrentFix()
            ├── Estimated(fix) ──► TriggerValidator.evaluate(fix) [3 hits, accuracy <= radius/2]
            │     ├── Triggered ──► AlarmAudioController.start() + MonitorState.Triggered
            │     └── Monitoring ──► MonitorState.Monitoring(isDeadReckoning = true)
            │                        + Notification ("Estimando trajeto (túnel)...")
            └── Unavailable (stationary or >3m/3km cap)
                  └── InertialSensorTracker.stop()
                  └── if gap > 30s: MonitorState.Monitoring(isWeakSignal = true)
```

### `ScheduleReceiver` Hardened Flows (`SCHED-03`)

```
[END Broadcast (alarmId = A)]
    │
    └─► disarmAndClearTriggerIfNeeded(A)
          ├── alarmRepository.disarmIfArmedBySchedule(A)
          └── if MonitorState.Triggered.alarmId == A:
                ├── alarmAudioController.stop()          ◄── [NEW: stops audio even if Alarm B is active]
                ├── notificationHelper.cancelArrivalNotification(A)
                └── monitorStateHolder.reset()

[BOOT_COMPLETED / TIME_CHANGED / TIMEZONE_CHANGED]
    │
    └─► handleRescheduleAll()
          ├── scheduleAlarmManager.rescheduleAll(scheduledAlarms)
          └── for each alarm:
                ├── if insideWindow && !alarm.isEnabled ──► alarmRepository.armBySchedule(alarm.id) [NEW]
                └── if !insideWindow && alarm.armedBySchedule ──► disarmAndClearTriggerIfNeeded(alarm.id)
```

---

## Anti-Patterns to Avoid

1. **Overwriting `lastAcceptedFix` with estimated coordinates in `TriggerValidator`:** Causes false speed-jump rejections when real GPS recovers upon exiting a tunnel.
2. **Keeping `SensorManager` registered continuously:** Drains battery during normal GPS operation; always gate registration to active GPS-loss windows (`>8s` without valid fix).
3. **Using `TYPE_STEP_DETECTOR` / `TYPE_STEP_COUNTER`:** Triggers `ACTIVITY_RECOGNITION` permission requirement on Android 10+, violating Cheguei's locked permission scope.
4. **Silently resetting `MonitorStateHolder` on `END` without stopping `AlarmAudioController`:** Breaks multi-alarm scheduled commutes where `LocationMonitorService` remains alive for a second alarm.

---

## Suggested Phase Build Order

Order prioritizes **pure-Kotlin domain testability first**, **independent `SCHED-03` quick win**, and **Android service/sensor wiring last**:

1. **Step 1 — `SCHED-03` ScheduleReceiver Hardening (Independent, Immediate):**
   - Modify `ScheduleReceiver.kt` (inject `AlarmAudioController`, stop audio in `disarmAndClearTriggerIfNeeded`, retroactive `armBySchedule` in `handleRescheduleAll`).
   - Extend `ScheduleReceiverTest.kt` to cover multi-alarm `END` audio stop and mid-window `BOOT_COMPLETED` / `ACTION_TIME_CHANGED` retroactive arming.
2. **Step 2 — Pure-Kotlin Geo & Dead-Reckoning Domain (`LOC-V2-01` Core):**
   - Update `GeoUtils.kt` (`bearingDegrees`, `destinationPoint`) + unit tests.
   - Create `DeadReckoningEstimator.kt` (anchor tracking, velocity/heading projection, ZUPT, drift & time caps) + comprehensive JVM unit tests.
   - Update `TriggerValidator.kt` (`isEstimated` flag, `lastAcceptedGpsFix` isolation, 3-hit gate) + unit tests for tunnel trigger & GPS recovery jump.
3. **Step 3 — State & Notification Contracts:**
   - Update `MonitorState.kt` (`isDeadReckoning = false`) and `MonitoringNotificationHelper.kt` (tunnel copy) + `MonitoringNotificationHelperTest.kt`.
4. **Step 4 — Android Sensor Tracker & Service Integration:**
   - Create `InertialSensorTracker.kt` (`SensorManager` wrapper).
   - Wire `DeadReckoningEstimator` + `InertialSensorTracker` into `LocationMonitorService.kt` (GPS anchor feed, 8s activation threshold, 2–3s estimation tick, 30s/expired weak-signal fallback, cleanup on stop/destroy).
   - Verify with `./gradlew testDebugUnitTest` and physical device / `MockRouteSimulator` tunnel gap testing.

---

## Sources

- Existing Cheguei codebase (`LocationMonitorService.kt`, `TriggerValidator.kt`, `PollingPolicy.kt`, `MonitorState.kt`, `MonitoringNotificationHelper.kt`, `ScheduleReceiver.kt`, `AlarmTriggerViewModel.kt`, `GeoUtils.kt`, `AndroidManifest.xml`) — **HIGH confidence** (directly inspected).
- Android `SensorManager` permission model (`TYPE_LINEAR_ACCELERATION`, `TYPE_ROTATION_VECTOR` require no runtime permission vs `TYPE_STEP_DETECTOR` requiring `ACTIVITY_RECOGNITION` on API 29+) — **HIGH confidence**.

---
*Architecture research for: Cheguei v2.0 (LOC-V2-01 & SCHED-03)*
*Researched: 2026-12-30*
