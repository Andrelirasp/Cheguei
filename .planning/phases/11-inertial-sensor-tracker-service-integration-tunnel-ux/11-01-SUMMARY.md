---
phase: 11-inertial-sensor-tracker-service-integration-tunnel-ux
plan: 01
subsystem: service-location-ux
tags: [dead-reckoning, sensor-manager, wake-lock, foreground-service, tunnel-ux, debug-simulator]
requires:
  - phase: 10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety
    provides: "DeadReckoningEstimator and TriggerValidator DR isolation"
provides:
  - "Lazy InertialSensorTracker wrapping TYPE_LINEAR_ACCELERATION and TYPE_GAME_ROTATION_VECTOR / TYPE_ROTATION_VECTOR"
  - "LocationMonitorService >10s lazy DR loop, GPS speed/bearing anchoring, and bounded PARTIAL_WAKE_LOCK lifecycle"
  - "Calm Portuguese 'Sinal de GPS perdido' status in MonitoringNotificationHelper and HomeScreen with isWeakSignal fallback"
  - "BuildConfig.DEBUG 'Simular túnel (sem GPS)' simulation in MockRouteSimulator and DebugSimulatorSheet"
affects:
  - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
  - app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt
  - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
  - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt
tech-stack:
  added: []
  patterns:
    - "Lazy SensorManager registration (>10s GPS blackout) with 500ms batching latency"
    - "Timeout-bounded PARTIAL_WAKE_LOCK (130s) with explicit release on GPS recovery, DR expiry, and onDestroy"
    - "Backward-compatible MonitorState.Monitoring(isDeadReckoning = false) with weak-signal fallback"
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt
    - app/src/test/java/dev/carloslira/cheguei/service/InertialSensorTrackerTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
    - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
    - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt
decisions:
  - "Inject an azimuthExtractor lambda into InertialSensorTracker internal constructor so JVM unit tests verify rotation-vector yaw delta wrapping without Robolectric"
  - "Track drExhaustedForCurrentGap in LocationMonitorService so expired DR transitions to isWeakSignal = true without re-registering sensors until a real GPS fix arrives"
requirements-completed: [LOC-V2-03, LOC-V2-04]
status: complete
commits: 3
plan_head_before: 8ea3ee91df4add3717c49d4f23fbc4b9785d570d
plan_head_after: 8d0a543450d0c5a6f303bb69af8983f57407c2cf
actuals:
  tokens: 15275
  tasks: 3
  commits: 3
duration: ~3m
completed: 2026-12-30
---

# Phase 11 Plan 01: Inertial Sensor Tracker, Service Integration & Tunnel UX Summary

**Lazy `InertialSensorTracker` + `DeadReckoningEstimator` integration in `LocationMonitorService` with bounded `PARTIAL_WAKE_LOCK`, calm `"Sinal de GPS perdido"` tunnel UX, and `BuildConfig.DEBUG` tunnel GPS-blackout simulation.**

## Performance

- **Duration:** ~3m
- **Completed:** 2026-12-30
- **Tasks:** 3
- **Files modified:** 14

## Accomplishments
- Created `InertialSensorTracker` wrapping `SensorManager` lazily with `TYPE_LINEAR_ACCELERATION` and `TYPE_GAME_ROTATION_VECTOR` (falling back to `TYPE_ROTATION_VECTOR` when null) at `SENSOR_DELAY_UI` with `maxReportLatencyUs = 500_000`, wrapped yaw delta computation across the 0°/360° boundary, and clean `unregisterListener` cleanup on `stop()`.
- Integrated `DeadReckoningEstimator` and `InertialSensorTracker` into `LocationMonitorService`: anchors on valid real GPS fixes (deriving fallback speed/bearing from `previousLocation` when absent), activates DR only after `> 10s` (`DR_ACTIVATION_DELAY_MS`) of GPS loss, acquires `PARTIAL_WAKE_LOCK` (`setReferenceCounted(false)`, `acquire(130_000L)`, `SecurityException`-guarded) with explicit `release()` on GPS recovery, DR expiry, `ACTION_STOP_MONITORING`, empty active alarms, and `onDestroy()`.
- Added `isDeadReckoning: Boolean = false` to `MonitorState.Monitoring` and `HomeUiState`, surfacing `"Sinal de GPS perdido"` in `MonitoringNotificationHelper` and `HomeScreen` without extra explanatory copy, and falling back to `isWeakSignal = true` once DR expires (`drExhaustedForCurrentGap`).
- Added `"Simular túnel (sem GPS)"` (`buildTunnelApproach` with `14_000L` ms GPS blackout and approach speed/bearing) to `MockRouteSimulator` and `DebugSimulatorSheet` strictly behind `BuildConfig.DEBUG`.
- Verified full compilation and JVM unit test suite via `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`.

## Task Commits

Each task was committed atomically:

1. **Task 1: End-to-end tunnel DR tracer — InertialSensorTracker, MonitorState/UI copy, and LocationMonitorService DR loop** - `5aa2981` (`feat(11-01): wire tracer slice for InertialSensorTracker, LocationMonitorService DR, and tunnel UX`)
2. **Task 2: Harden LocationMonitorService GPS speed/bearing derivation, WakeLock safety, and DR expiry fallback** - `497422d` (`feat(11-01): harden DR speed/bearing anchoring, WakeLock lifecycle, and rotation fallback tests`)
3. **Task 3: Add "Simular túnel (sem GPS)" to MockRouteSimulator and DebugSimulatorSheet** - `8d0a543` (`feat(11-01): add debug tunnel GPS-loss simulation to MockRouteSimulator and DebugSimulatorSheet`)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt` - Lazy `SensorManager` wrapper with `TYPE_ROTATION_VECTOR` fallback and yaw delta wrapping
- `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` - GPS anchoring, >10s lazy DR ticker, bounded `PARTIAL_WAKE_LOCK`, and cleanup
- `app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt` - Added `isDeadReckoning: Boolean = false` to `MonitorState.Monitoring`
- `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` - Added `isDeadReckoning` `"Sinal de GPS perdido"` formatting
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` - Added `isDeadReckoning: Boolean = false`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` - Mapped `MonitorState.Monitoring.isDeadReckoning` to `HomeUiState`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Rendered `"Sinal de GPS perdido"` status on active alarm cards during DR
- `app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt` - Added `buildTunnelApproach`, `startTunnelSimulation`, and `speedMps`/`bearingDegrees` extras
- `app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt` - Added `"Simular túnel (sem GPS)"` button
- `app/src/main/res/values/strings.xml` - Added `home_monitoring_gps_lost` and `debug_simulator_run_tunnel`
- `app/src/test/java/dev/carloslira/cheguei/service/InertialSensorTrackerTest.kt` - Unit tests for lazy registration, fallback, idempotency, yaw delta wrapping, and stop reset
- `app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt` - Unit tests for DR vs weak-signal notification copy
- `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` - Unit tests for `isDeadReckoning` state propagation and fallback
- `app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt` - Unit tests for `buildTunnelApproach`

## Decisions Made
- Injected an `azimuthExtractor: (FloatArray) -> Double?` parameter into `InertialSensorTracker`'s `internal constructor` (defaulting to `SensorManager.getRotationMatrixFromVector` + `SensorManager.getOrientation`) so JVM unit tests can verify yaw delta wrapping without Robolectric.
- Tracked `drExhaustedForCurrentGap` in `LocationMonitorService` so once `DeadReckoningEstimator.step()` expires (120s / 2000m cap), the service transitions to `isDeadReckoning = false, isWeakSignal = true` and does not re-register sensors until a new valid real GPS fix arrives.

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None.

## Threat Flags

None - all trust boundaries (`SensorManager -> InertialSensorTracker -> DeadReckoningEstimator`, `DeadReckoningEstimator -> TriggerValidator`, `BuildConfig.DEBUG` simulator extras, and zero-permission WakeLock) are mitigated per the plan's threat register (`T-11-01`, `T-11-02`, `T-11-03`, `T-11-SC`).

## Self-Check: PASSED

- `InertialSensorTracker.kt`, `InertialSensorTrackerTest.kt`, `LocationMonitorService.kt`, `MonitorState.kt`, `MonitoringNotificationHelper.kt`, `HomeUiState.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, `MockRouteSimulator.kt`, `DebugSimulatorSheet.kt`, `strings.xml`, `MonitoringNotificationHelperTest.kt`, `HomeViewModelTest.kt`, `MockRouteSimulatorTest.kt`: FOUND
- Commits `5aa2981`, `497422d`, `8d0a543`: FOUND
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`: PASSED
