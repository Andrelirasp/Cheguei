---
phase: 11-inertial-sensor-tracker-service-integration-tunnel-ux
verified: 2026-12-30T03:12:00Z
status: human_needed
score: 5/5 must-haves verified
covered_files:
  - .planning/phases/11-inertial-sensor-tracker-service-integration-tunnel-ux/11-01-PLAN.md
  - .planning/phases/11-inertial-sensor-tracker-service-integration-tunnel-ux/11-01-SUMMARY.md
  - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
  - app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt
  - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
  - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/res/values/strings.xml
  - app/src/test/java/dev/carloslira/cheguei/service/InertialSensorTrackerTest.kt
  - app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
covered_digest: "v4:sha256:7d89a470d6aa795b259450373aa711fae78c5d66aef185602477b8c908f2c1b1"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Enable an active alarm on a physical Android device, lock the screen, and run 'Simular túnel (sem GPS)' or ride through a real tunnel"
    expected: "After >10s of GPS loss, notification and HomeScreen show 'Sinal de GPS perdido' without extra text, sensor batching runs without draining battery or crashing, and arrival triggers on target entry or GPS recovery"
    why_human: "Physical MEMS SensorManager hardware batching and OEM Doze/WakeLock behavior cannot be exercised on the JVM"
  - test: "Open DebugSimulatorSheet in a BuildConfig.DEBUG build and tap 'Simular túnel (sem GPS)'"
    expected: "Compose ModalBottomSheet displays 'Túnel sem GPS (14 s)' progress, transitions through dead-reckoning, and triggers the alarm upon tunnel exit"
    why_human: "Compose ModalBottomSheet visual interaction and live ForegroundService timing require manual UI verification"
---

# Phase 11: Inertial Sensor Tracker, Service Integration & Tunnel UX Verification Report

**Phase Goal:** Background monitoring seamlessly engages lazy inertial dead-reckoning during tunnels, keeps the user informed with calm Portuguese status copy, and supports GPS-gap testing in debug builds.
**Verified:** 2026-12-30T03:12:00Z
**Status:** human_needed
**Re-verification:** No — initial verification (after `11-REVIEW-FIX.md` fixes `WR-01` and `IN-01`)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | --- | --- | --- |
| 1 | `InertialSensorTracker` registers `TYPE_LINEAR_ACCELERATION` and `TYPE_GAME_ROTATION_VECTOR` (falling back to `TYPE_ROTATION_VECTOR`) at `SENSOR_DELAY_UI` with `maxReportLatencyUs = 500_000` only after `>10s` of GPS loss | ✓ VERIFIED | `InertialSensorTracker.kt` (`SAMPLING_PERIOD_US = SENSOR_DELAY_UI`, `MAX_REPORT_LATENCY_US = 500_000`, `Handler(Looper.getMainLooper())` confinement); `LocationMonitorService.kt` starts `InertialSensorTracker` only when `elapsedSinceFix > DR_ACTIVATION_DELAY_MS` (`10_000L`); verified by `InertialSensorTrackerTest` |
| 2 | `LocationMonitorService` anchors `DeadReckoningEstimator` on valid real GPS fixes and feeds `DeadReckoningEstimator.step()` into `TriggerValidator.evaluate()` every `2.5s` during tunnel dead-reckoning | ✓ VERIFIED | `LocationMonitorService.kt` (`handleLocation` calls `deadReckoningEstimator.anchor(...)` with `resolveSpeedMps`/`resolveBearingDegrees`; `startWeakSignalTickerIfNeeded` ticks every `DR_STEP_INTERVAL_MS = 2_500L` and passes `estimate.fix` to `triggerValidator.evaluate(...)`; `observationJob` guards `if (!isDeadReckoningActive)`) |
| 3 | `LocationMonitorService` acquires `PARTIAL_WAKE_LOCK` with `acquire(130_000L)` only while dead-reckoning is active and explicitly calls `wakeLock.release()` on GPS recovery, DR expiry, or `onDestroy()` | ✓ VERIFIED | `LocationMonitorService.kt` (`acquireDrWakeLock()` uses `setReferenceCounted(false)`, `acquire(DR_WAKE_LOCK_TIMEOUT_MS)` with `130_000L` and `SecurityException` catch; `stopDeadReckoning()` calls `releaseDrWakeLockIfHeld()` on GPS recovery, DR expiry, `ACTION_STOP_MONITORING`, empty alarms, and `onDestroy()`); `AndroidManifest.xml` adds zero new permissions |
| 4 | `MonitorState.Monitoring(isDeadReckoning = true)` surfaces `"Sinal de GPS perdido"` in `MonitoringNotificationHelper` and `HomeScreen` without extra explanatory text, falling back to `isWeakSignal = true` once DR expires | ✓ VERIFIED | `MonitorState.kt` (`isDeadReckoning: Boolean = false`), `strings.xml` (`home_monitoring_gps_lost = "Sinal de GPS perdido"`), `MonitoringNotificationHelper.kt`, `HomeUiState.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, and `LocationMonitorService.kt` (`drExhaustedForCurrentGap` + `transitionToWeakSignal`); verified by `MonitoringNotificationHelperTest` and `HomeViewModelTest` |
| 5 | `DebugSimulatorSheet` and `MockRouteSimulator` (`BuildConfig.DEBUG` only) provide `"Simular túnel (sem GPS)"` to simulate a `>10s` GPS blackout before arriving near the target | ✓ VERIFIED | `MockRouteSimulator.kt` (`buildTunnelApproach` with `TUNNEL_BLACKOUT_DELAY_MS = 14_000L`, `speedMps`, `bearingDegrees`), `DebugSimulatorSheet.kt` (`R.string.debug_simulator_run_tunnel`), `strings.xml`; verified by `MockRouteSimulatorTest` |

**Score:** 5/5 must-haves verified (2 physical-device / Compose UI manual checks remain)

### Required Artifacts

| Artifact | Expected | Status | Details |
| --- | --- | --- | --- |
| `app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt` | Lazy `SensorManager` wrapper with `TYPE_GAME_ROTATION_VECTOR` / `TYPE_ROTATION_VECTOR` fallback | ✓ VERIFIED | Exists, 172 lines, wired in `LocationMonitorService.kt` |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` | GPS anchor, `>10s` lazy DR ticker, bounded `PARTIAL_WAKE_LOCK` lifecycle, and cleanup | ✓ VERIFIED | Exists, 603 lines, wired to `DeadReckoningEstimator`, `InertialSensorTracker`, `TriggerValidator`, `MonitorStateHolder` |
| `app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt` | Backward-compatible `isDeadReckoning` flag on `MonitorState.Monitoring` | ✓ VERIFIED | Exists, 20 lines, consumed by `HomeViewModel` and `LocationMonitorService` |
| `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` | Calm Portuguese tunnel copy `"Sinal de GPS perdido"` during DR and weak-signal fallback | ✓ VERIFIED | Exists, 275 lines, wired in `LocationMonitorService.kt` |
| `app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt` | Tunnel GPS-gap route builder and runner in `BuildConfig.DEBUG` | ✓ VERIFIED | Exists, 299 lines, wired in `DebugSimulatorSheet.kt` |
| `app/src/test/java/dev/carloslira/cheguei/service/InertialSensorTrackerTest.kt` | Unit tests for lazy sensor registration, fallback, yaw delta wrapping, and stop cleanup | ✓ VERIFIED | Exists and passes under `:app:testDebugUnitTest` |

### Key Link Verification

| From | To | Via | Status | Details |
| --- | --- | --- | --- | --- |
| `LocationMonitorService.kt` | `InertialSensorTracker.kt` | `start()` / `stop()` on `>10s` GPS loss, GPS recovery, DR expiry, and `onDestroy()` | ✓ WIRED | Same package (`dev.carloslira.cheguei.service`); `@Inject lateinit var inertialSensorTracker` invoked in `startDeadReckoning()` and `stopDeadReckoning()` |
| `LocationMonitorService.kt` | `DeadReckoningEstimator.kt` | `anchor()` on valid GPS fix, sensor callbacks, and `2.5s` `step()` into `TriggerValidator.evaluate()` | ✓ WIRED | `deadReckoningEstimator.anchor(...)` in `handleLocation()`, `onLinearAccelerationSample` / `updateHeadingDelta` in `startDeadReckoning()`, `step()` in `startWeakSignalTickerIfNeeded()` |
| `HomeViewModel.kt` | `MonitorState.kt` | Maps `MonitorState.Monitoring.isDeadReckoning` to `HomeUiState.isDeadReckoning` | ✓ WIRED | `val isDeadReckoning = monitoring?.isDeadReckoning == true` passed into `HomeUiState` and rendered in `HomeScreen.kt` |
| `DebugSimulatorSheet.kt` | `MockRouteSimulator.kt` | Triggers `buildTunnelApproach` simulation on `"Simular túnel (sem GPS)"` | ✓ WIRED | `FilledTonalButton` calls `MockRouteSimulator.startTunnelSimulation(...)` |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| --- | --- | --- | --- |
| Full Kotlin compilation & JVM unit test suite | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | `BUILD SUCCESSFUL in 15s` (33 actionable tasks) | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| --- | --- | --- | --- | --- |
| `LOC-V2-03` | `11-01-PLAN.md` | Lazy `InertialSensorTracker` (`>10s` GPS loss), `maxReportLatencyUs` batching, bounded `PARTIAL_WAKE_LOCK`, zero new Android permissions | ✓ SATISFIED (automated; physical device check in Human Verification) | `InertialSensorTracker.kt`, `LocationMonitorService.kt`, `AndroidManifest.xml`, `InertialSensorTrackerTest.kt` |
| `LOC-V2-04` | `11-01-PLAN.md` | `MonitorState.Monitoring(isDeadReckoning)`, `MonitoringNotificationHelper`, `HomeScreen` calm Portuguese status, `isWeakSignal` fallback, `BuildConfig.DEBUG` tunnel simulation | ✓ SATISFIED (automated; Compose sheet check in Human Verification) | `MonitorState.kt`, `MonitoringNotificationHelper.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, `MockRouteSimulator.kt`, `DebugSimulatorSheet.kt`, `strings.xml` |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| --- | --- | --- | --- | --- |
| — | — | None found (`TBD`/`FIXME`/`XXX`/`TODO`/`HACK`/`PLACEHOLDER`) | — | Clean |

### Human Verification Required

### 1. Physical Device Tunnel & WakeLock Verification (`LOC-V2-03`)

**Test:** Enable an active alarm on a physical Android device, lock the screen, and run `"Simular túnel (sem GPS)"` or ride through a real tunnel.
**Expected:** After `>10s` of GPS loss, the persistent notification and `HomeScreen` show `"Sinal de GPS perdido"` without extra text, sensor batching runs cleanly without crashing, and arrival triggers on target entry or GPS recovery.
**Why human:** Physical MEMS `SensorManager` hardware batching and OEM Doze/`PARTIAL_WAKE_LOCK` behavior cannot be exercised on the JVM.

### 2. DebugSimulatorSheet `"Simular túnel (sem GPS)"` UI Flow (`LOC-V2-04`)

**Test:** Open `DebugSimulatorSheet` in a `BuildConfig.DEBUG` build and tap `"Simular túnel (sem GPS)"`.
**Expected:** The `ModalBottomSheet` displays `"Túnel sem GPS (14 s)"` progress, transitions through dead-reckoning (`"Sinal de GPS perdido"`), and triggers the alarm upon tunnel exit.
**Why human:** Compose `ModalBottomSheet` visual interaction and live `ForegroundService` timing require manual UI verification.

---

_Verified: 2026-12-30T03:12:00Z_
_Verifier: the agent (gsd-verifier)_
