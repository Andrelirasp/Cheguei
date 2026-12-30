# Project Research Summary

**Project:** Cheguei (v2.0 — Túneis & Resiliência)
**Domain:** Offline-First Android Commuter Location Alarm (Inertial Dead-Reckoning & Schedule Hardening)
**Researched:** 2026-12-30
**Confidence:** MEDIUM-HIGH

## Executive Summary

Cheguei v2.0 extends an existing offline-first Android commuter alarm (`ForegroundService` + `FusedLocationProviderClient` + `StateFlow` + `AlarmManager`) to handle two high-impact reliability scenarios: **tunnel/subway GPS blackouts (`LOC-V2-01`)** and **scheduled-window edge cases (`SCHED-03`)**. In transit apps, experts do not attempt full inertial navigation via accelerometer double-integration ($\Delta x = \iint a \, dt^2$), which explodes quadratically from MEMS bias within seconds, nor do they rely on magnetometers (`TYPE_MAGNETIC_FIELD` / `TYPE_ROTATION_VECTOR`) inside steel subway cars and electrified rail tunnels. Instead, the proven approach is **velocity-anchored dead-reckoning**: anchor on the last valid GPS speed and bearing, use orientation-invariant accelerometer variance for Zero-Velocity Updates (ZUPT) at intermediate stops, track relative yaw deltas via gyroscope-fused `TYPE_GAME_ROTATION_VECTOR`, grow synthetic uncertainty monotonically, and cap extrapolation at a strict time/distance horizon before falling back to a calm weak-signal state.

All v2.0 capabilities can be built using **standard Android SDK APIs (`SensorManager`) and pure Kotlin math** with **zero new Gradle dependencies and zero new Android permissions**—preserving Cheguei's locked permission set (no `ACTIVITY_RECOGNITION`, no `HIGH_SAMPLING_RATE_SENSORS`, no `ACCESS_BACKGROUND_LOCATION`). On the scheduling side (`SCHED-03`), `ScheduleReceiver` requires two targeted fixes: injecting `AlarmAudioController` so `ScheduleTransitionType.END` explicitly silences audio even when other alarms remain active, and retroactively calling `armBySchedule()` when `BOOT_COMPLETED` or `TIME_CHANGED` fires inside an active window.

The primary technical risks are (1) **false arrival triggers or silent tunnel-exit rejections** in `TriggerValidator` if estimated fixes overwrite `lastAcceptedGpsFix` or lack strict uncertainty gates, (2) **sensor stalling when the screen locks in a pocket** because `ForegroundService` does not keep the CPU awake without sensor batching or a bounded `PARTIAL_WAKE_LOCK`, and (3) **audio leaks or unintended re-arming** in `ScheduleReceiver`. Mitigating these requires isolating real GPS anchors from estimated fixes in `TriggerValidator`, gating `SensorManager` registration strictly to active GPS blackouts (`>8–12s`), and bounding both dead-reckoning duration and WakeLock timeouts.

## Key Findings

### Recommended Stack

Cheguei v2.0 requires **no changes** to `gradle/libs.versions.toml` or `AndroidManifest.xml` permissions. The existing validated stack (`AGP 9.1.1`, `Kotlin 2.2.10`, `KSP 2.3.16`, `Compose BOM`, `Hilt 2.61`, `Room 2.8.5`, `DataStore 1.3.0`, `MapLibre 13.7.1`, `Play Services Location 21.4.0`) remains intact. See [STACK.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/STACK.md).

**Core technologies (Android SDK & Pure Kotlin):**
- **`Sensor.TYPE_GAME_ROTATION_VECTOR` (`SensorManager`):** Primary relative heading delta — fuses accelerometer + gyroscope *without* magnetometer, avoiding severe magnetic distortion from steel subway cars and traction rails. Fall back to `TYPE_ROTATION_VECTOR` (or constant GPS bearing) only if `getDefaultSensor(TYPE_GAME_ROTATION_VECTOR) == null`.
- **`Sensor.TYPE_LINEAR_ACCELERATION` (`SensorManager`):** Gravity-free 3-axis acceleration used via orientation-invariant scalar magnitude ($\|\vec{a}\|$) variance for ZUPT station-stop detection.
- **`SENSOR_DELAY_UI` / `SENSOR_DELAY_NORMAL` (~5–20 Hz) + `maxReportLatencyUs`:** Keeps sampling far below the 200 Hz `HIGH_SAMPLING_RATE_SENSORS` threshold and minimizes battery drain.
- **Pure-Kotlin Estimator (`domain/location/`):** Spherical projection, ZUPT damping, and monotonic uncertainty growth decoupled from `android.*` for deterministic JVM testing with `JUnit 4`, `MockK`, and `Turbine`.

### Expected Features

See [FEATURES.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/FEATURES.md) for the full prioritization matrix and competitor comparison.

**Must have (table stakes):**
- **Automatic GPS-loss handover to Dead-Reckoning (DR):** Engages automatically after an 8–12s GPS gap following a moving fix (`speed >= 1.5–2.0 m/s`), anchored on last valid speed and bearing.
- **Uncertainty decay & hard DR horizon (TTL):** Monotonically increases `estimatedAccuracyMeters` and halts DR after a strict cap (90–180s / 1.5–3 km), transitioning cleanly to `isWeakSignal = true`.
- **DR-safe `TriggerValidator` & clean GPS recovery:** Blocks `TriggerMode.EXIT` during DR, applies stricter `ENTER` accuracy/hit gates, and keeps `lastAcceptedGpsFix` isolated so tunnel-exit GPS jumps are not rejected as `>50 m/s` glitches.
- **Multi-alarm `END` explicit audio stop (`SCHED-03`):** `ScheduleReceiver` stops `AlarmAudioController` on `END` even if another alarm keeps `LocationMonitorService` alive.
- **Mid-window retroactive arming (`SCHED-03`):** `ScheduleReceiver.handleRescheduleAll()` arms unarmed scheduled alarms (`armBySchedule`) when `BOOT_COMPLETED` / `TIME_CHANGED` / `TIMEZONE_CHANGED` occurs inside an active window.

**Should have (differentiators):**
- **Inertial ZUPT (Zero-Velocity Update):** Detects intermediate station/traffic stops via acceleration variance so DR pauses instead of overshooting the destination.
- **Magnetometer-free relative heading (`TYPE_GAME_ROTATION_VECTOR`):** Tracks curved tunnels without steel-induced compass spin.
- **Calm humanized tunnel UX:** Surfaces *"Estimando trajeto (sem GPS)"* in `MonitorState.Monitoring` and `MonitoringNotificationHelper` without raw covariance jargon.
- **Lazy sensor lifecycle:** Registers `SensorManager` *only* during active GPS blackouts and unregisters immediately on GPS recovery or service stop.

**Defer (v2.1+):**
- User-configurable "Modo Metrô" opt-out toggle (automatic activation is cleaner unless field tests prove otherwise).
- Barometer (`TYPE_PRESSURE`) underground detection (missing on many budget devices).
- Offline GTFS/OSM tunnel map-matching or Wi-Fi/cell station fingerprinting (violates zero-maintenance offline simplicity or adds permissions).

### Architecture Approach

v2.0 slots cleanly into Cheguei's existing 4-layer architecture (Compose UI → Service/Broadcast → Pure-Kotlin Domain → Room Data) without altering `ForegroundService` + `StateFlow` boundaries. See [ARCHITECTURE.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/ARCHITECTURE.md).

**Major components (new & modified):**
1. **`DeadReckoningEstimator` [NEW, `domain/location/`]:** Pure-Kotlin velocity-anchored estimator with ZUPT motion gating, relative yaw delta, monotonic uncertainty growth, and hard TTL/distance caps (injectable monotonic clock).
2. **`GeoUtils` [MOD, `domain/geo/`]:** Adds `bearingDegrees()` and `destinationPoint()` spherical math.
3. **`TriggerValidator` [MOD, `domain/location/`]:** Adds `isEstimated` flag on `LocationFix`, isolates `lastAcceptedGpsFix` from estimated fixes, and enforces stricter consecutive-hit / accuracy gates for estimated fixes while blocking `EXIT`.
4. **`InertialSensorTracker` [NEW, `service/`]:** Interface-wrapped `SensorManager` listener (`TYPE_LINEAR_ACCELERATION` + `TYPE_GAME_ROTATION_VECTOR`) with `maxReportLatencyUs` batching and optional bounded `PARTIAL_WAKE_LOCK`, active only during GPS gaps.
5. **`LocationMonitorService`, `MonitorState`, `MonitoringNotificationHelper` [MOD]:** Wires GPS anchors into `DeadReckoningEstimator`, drives the 2–3s DR ticker on GPS gaps, exposes `isDeadReckoning`, and formats calm tunnel notification copy.
6. **`ScheduleReceiver` [MOD, `service/`]:** Injects `AlarmAudioController` for explicit `stop()` on `END` and adds retroactive `armBySchedule()` in `handleRescheduleAll()`.

### Critical Pitfalls

See [PITFALLS.md](file:///home/carloslira/Projetos/Cheguei/.planning/research/PITFALLS.md) for full details and verification checklists.

1. **Double-integration drift & stationary overshoot:** Integrating raw MEMS acceleration causes quadratic drift in seconds, while constant-velocity extrapolation overshoots when trains stop at stations. **Avoid:** Anchor on last GPS speed, use scalar-magnitude acceleration variance solely for ZUPT stationary damping, and enforce hard time/distance caps.
2. **Magnetometer distortion in steel subway cars:** `TYPE_ROTATION_VECTOR` / `TYPE_MAGNETIC_FIELD` jumps $45^\circ\text{–}180^\circ$ near steel cars and third rails. **Avoid:** Use `TYPE_GAME_ROTATION_VECTOR` (no magnetometer) for relative yaw delta from the last valid GPS bearing, or hold bearing constant if no gyro exists.
3. **Pocket orientation axis mismatch:** Reading raw `values[0..2]` breaks when the phone is tilted or in a pocket. **Avoid:** Compute orientation-invariant scalar magnitude ($\sqrt{a_x^2 + a_y^2 + a_z^2}$) variance over a sliding 2–3s window for ZUPT.
4. **Screen-off sensor stalling & WakeLock drain:** `ForegroundService` does not keep the CPU awake when the screen locks, causing `onSensorChanged()` to stall in the user's pocket. **Avoid:** Register sensors lazily only during GPS gaps using `maxReportLatencyUs` batching and a strictly timeout-bounded (`refCounted = false`) `PARTIAL_WAKE_LOCK` released immediately on GPS recovery or `onDestroy()`.
5. **`TriggerValidator` false triggers & tunnel-exit rejection:** Estimated fixes can fire `EXIT` prematurely or overwrite `lastAcceptedFix`, causing the first real GPS fix at tunnel exit to be rejected by the `50 m/s` speed-jump check. **Avoid:** Keep `lastAcceptedGpsFix` strictly for real GPS fixes, block `EXIT` on DR fixes, require stricter `ENTER` accuracy/hits, and allow clean GPS snap on tunnel exit.

## Implications for Roadmap

Based on dependencies, risk isolation, and testability, a **3-phase** v2.0 structure is recommended:

### Phase 1: `SCHED-03` ScheduleReceiver Hardening
**Rationale:** Completely independent of dead-reckoning, low implementation complexity, and closes two concrete production bugs (orphaned alarm audio in multi-alarm setups and missed monitoring after mid-window reboot/time change).
**Delivers:** Hardened `ScheduleReceiver` with explicit `AlarmAudioController.stop()` on `END`, retroactive `armBySchedule()` in `handleRescheduleAll()` (with Android 14+ tap-to-start fallback), and expanded `ScheduleReceiverTest`.
**Addresses:** Multi-alarm `END` audio stop; mid-window boot/time-change retroactive arming (`FEATURES.md`).
**Avoids:** Multi-alarm audio leak and missed post-boot schedule windows (`PITFALLS.md` Pitfalls 6 & 7).

### Phase 2: Pure-Kotlin Dead-Reckoning Domain & `TriggerValidator` Safety (`LOC-V2-01` Core)
**Rationale:** Pure-Kotlin domain math and validation rules can be built and exhaustively unit-tested on the JVM before touching Android `SensorManager` or `ForegroundService` lifecycles.
**Delivers:** `GeoUtils` spherical projection (`bearingDegrees`, `destinationPoint`), `DeadReckoningEstimator` (velocity anchoring, scalar-magnitude ZUPT, relative yaw delta, monotonic uncertainty decay, hard TTL/distance caps), and DR-safe `TriggerValidator` (`isEstimated`, isolated `lastAcceptedGpsFix`, `EXIT` suppression, 3-hit / stricter `ENTER` gate, clean tunnel-exit GPS recovery).
**Uses:** Pure Kotlin `kotlin.math`, `JUnit 4`, `MockK`, `kotlinx-coroutines-test`.
**Implements:** `DeadReckoningEstimator`, `GeoUtils`, `TriggerValidator` (`ARCHITECTURE.md`).
**Avoids:** Double-integration drift, pocket orientation bugs, magnetometer reliance, false `EXIT` triggers, and tunnel-exit speed-jump rejections (`PITFALLS.md` Pitfalls 1, 2, 3, 5).

### Phase 3: Inertial Sensor Tracker, Service Integration & Tunnel UX (`LOC-V2-01` Integration)
**Rationale:** Connects the tested domain engine to Android's `SensorManager`, `LocationMonitorService`, `MonitorState`, and notification/UI layers, followed by physical screen-off and `MockRouteSimulator` verification.
**Delivers:** `InertialSensorTracker` (`TYPE_GAME_ROTATION_VECTOR` + `TYPE_LINEAR_ACCELERATION` with lazy GPS-gap activation, `maxReportLatencyUs` batching, and timeout-bounded `PARTIAL_WAKE_LOCK`), `LocationMonitorService` DR ticker & 30s/expired weak-signal fallback, `MonitorState.Monitoring(isDeadReckoning)`, and calm humanized copy in `MonitoringNotificationHelper` (and `HomeUiState` if surfaced).
**Uses:** `SensorManager`, `PowerManager.PARTIAL_WAKE_LOCK`, `StateFlow`, `Turbine`.
**Implements:** `InertialSensorTracker`, `LocationMonitorService`, `MonitorState`, `MonitoringNotificationHelper` (`ARCHITECTURE.md`).
**Avoids:** Screen-off sensor stalling and always-on WakeLock/sensor battery drain (`PITFALLS.md` Pitfall 4).

### Phase Ordering Rationale

- **Independent quick win first:** `SCHED-03` (Phase 1) has zero coupling to `LOC-V2-01` and can be shipped/verified immediately.
- **Domain-first for `LOC-V2-01`:** Separating pure-Kotlin math and `TriggerValidator` invariants (Phase 2) from Android `SensorManager` and `WakeLock` power management (Phase 3) keeps 90% of edge cases (ZUPT, drift caps, tunnel-exit jumps) deterministic on the JVM.
- **Power & lifecycle isolation last:** `LocationMonitorService` integration (Phase 3) focuses cleanly on sensor lifecycle, screen-off behavior, and calm commuter UX.

### Research Flags

Phases likely needing deeper research/validation during planning:
- **Phase 3 (`InertialSensorTracker` & `LocationMonitorService`):** Needs careful verification of `SensorManager` hardware batching (`maxReportLatencyUs`) + timeout-bounded `PARTIAL_WAKE_LOCK` behavior on physical devices with screen locked, as well as `MockRouteSimulator` support for simulating GPS blackouts.

Phases with standard patterns (skip `research-phase`):
- **Phase 1 (`SCHED-03`):** Existing `ScheduleReceiver.kt`, `ScheduleReceiverTest.kt`, and `AlarmAudioController` patterns are already established and directly inspected.
- **Phase 2 (Pure-Kotlin DR Domain & `TriggerValidator`):** Standard spherical kinematics, scalar-variance ZUPT, and existing `TriggerValidator` architecture; only parameter tuning (TTL/thresholds) needs calibration.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | Verified against Android Developers SDK docs via Context7 & WebSearch; zero new dependencies or permissions required. |
| Features | HIGH | Grounded directly in existing Cheguei v1.1 codebase (`LocationMonitorService`, `TriggerValidator`, `ScheduleReceiver`) and standard transit DR patterns. |
| Architecture | HIGH | Directly inspected all target files in Cheguei codebase; clean fit with existing `ForegroundService` + `StateFlow` + pure-Kotlin domain pattern. |
| Pitfalls | MEDIUM | Verified against Cheguei codebase + Android SDK `SensorManager`/`PowerManager` behavior and transit DR literature; physical tunnel field behavior still needs empirical validation. |

**Overall confidence:** MEDIUM-HIGH

### Gaps to Address

- **DR Horizon & Activation Threshold Tuning:** `FEATURES.md`/`ARCHITECTURE.md` suggest 180s / 2.5–3 km TTL and 8–12s GPS gap activation, while `PITFALLS.md` recommends a more conservative 90–120s / 1.5–2 km cap. Resolve the exact default constants during Phase 2 planning (and keep them easily tunable).
- **Mid-Window Dismissal vs. Reboot (`SCHED-03`):** If a user arrives early, dismisses a scheduled alarm, and reboots inside the *same* schedule window, naive retroactive arming in `handleRescheduleAll()` will re-arm it. Decide during Phase 1 planning whether to add a `lastDismissedWindowStart` guard or accept/document the edge case for v2.0.
- **Gyroscope-less Budget Devices:** Verify graceful degradation when `getDefaultSensor(TYPE_GAME_ROTATION_VECTOR)` returns `null` (hold constant GPS bearing with faster synthetic accuracy decay).
- **Physical Screen-Off Pocket Verification:** Emulator tests cannot validate `SensorManager` wake-ups under Android `autosleep` or real subway magnetic/vibration profiles; Phase 3 must include physical device screen-off testing.

## Sources

### Primary (HIGH confidence)
- Existing Cheguei codebase (`LocationMonitorService.kt`, `TriggerValidator.kt`, `PollingPolicy.kt`, `MonitorState.kt`, `MonitoringNotificationHelper.kt`, `ScheduleReceiver.kt`, `AlarmTriggerViewModel.kt`, `GeoUtils.kt`, `AndroidManifest.xml`)
- Context7 `/websites/developer_android` — `SensorManager.getRotationMatrixFromVector`, `SensorManager.getOrientation`, `Sensor.TYPE_GAME_ROTATION_VECTOR`, `Sensor.TYPE_LINEAR_ACCELERATION`

### Secondary (MEDIUM confidence)
- Android Developers (`developer.android.com`) — `ACTIVITY_RECOGNITION` requirement on API 29+, `HIGH_SAMPLING_RATE_SENSORS` >200 Hz rule on API 31+, `maxReportLatencyUs` sensor batching, `PARTIAL_WAKE_LOCK`, and Android 14+ FGS background start restrictions
- Mobile Dead-Reckoning & Transit Positioning literature — subway magnetometer distortion, velocity-anchored extrapolation, ZUPT stationary gating, and post-tunnel multipath handoff

---
*Research completed: 2026-12-30*
*Ready for roadmap: yes*
