---
phase: 11-inertial-sensor-tracker-service-integration-tunnel-ux
reviewed: 2026-12-30T03:10:00Z
depth: standard
files_reviewed: 10
files_reviewed_list:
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
findings:
  critical: 0
  warning: 1
  info: 1
  total: 2
  necessity: 0
status: issues_found
---

# Phase 11: Code Review Report

**Reviewed:** 2026-12-30T03:10:00Z
**Depth:** standard
**Files Reviewed:** 10
**Status:** issues_found

## Summary

Reviewed the Phase 11 implementation (`5aa2981..8d0a543`) covering `InertialSensorTracker`, `LocationMonitorService` dead-reckoning integration and `PARTIAL_WAKE_LOCK` lifecycle, `MonitorState` / `MonitoringNotificationHelper` / `HomeScreen` tunnel UX (`"Sinal de GPS perdido"`), and `MockRouteSimulator` / `DebugSimulatorSheet` tunnel simulation.

- **WakeLock & SensorManager lifecycle:** Clean. `drWakeLock` uses `setReferenceCounted(false)` with a bounded `130_000L` ms timeout, `SecurityException` protection (since `WAKE_LOCK` is not declared in `AndroidManifest.xml`), and explicit `release()` across GPS recovery, DR expiry, DR trigger, empty active alarms, `ACTION_STOP_MONITORING`, and `onDestroy()`. `InertialSensorTracker` is idempotent on `start()` and unregisters `sensorListener` + clears callbacks on `stop()`.
- **Concurrency:** `LocationMonitorService.serviceScope` (`Dispatchers.Main.immediate`), `LocationCallback` (`Looper.getMainLooper()`), and `SensorEventListener` all run on the main thread, avoiding data races on `DeadReckoningEstimator`.
- **Defects found:** One warning-level state-consistency bug when `alarmRepository.observeAlarms()` emits while dead-reckoning is active (`WR-01`), and one info-level maintainability note on implicit Looper thread confinement (`IN-01`).

## Narrative Findings (AI reviewer)

## Warnings

### WR-01: Active dead-reckoning state overwritten when `observeAlarms()` emits during a tunnel blackout

**File:** `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt:234-236`
**Issue:** While dead-reckoning is active (`isDeadReckoningActive == true`), editing or toggling another alarm causes `alarmRepository.observeAlarms()` to emit `enabledAlarms` and call `updateMonitoringFromCurrentLocation(enabledAlarms)` (`LocationMonitorService.kt:393-416`). `updateMonitoringFromCurrentLocation` unconditionally passes `isDeadReckoning = false` and uses the stale pre-tunnel `lastLocation`, briefly reverting `MonitorState.Monitoring` and the foreground notification from `"Sinal de GPS perdido"` back to the stale GPS distance (or `"Sinal de GPS fraco"` if `> 30_000L` ms) until the next `DR_STEP_INTERVAL_MS` (`2_500L` ms) tick.
**Fix:** Skip `updateMonitoringFromCurrentLocation(enabledAlarms)` in `observationJob` while `isDeadReckoningActive` is `true` (or re-evaluate the current DR step immediately):
```kotlin
isStopping = false
activeAlarms = enabledAlarms
if (!isDeadReckoningActive) {
    updateMonitoringFromCurrentLocation(enabledAlarms)
}
```

## Info

### IN-01: Implicit main-thread Looper confinement for `SensorEventListener`

**File:** `app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt:65-79`
**Issue:** `SensorManager.registerListener(...)` is called without an explicit `Handler`, so sensor callbacks are delivered on the caller thread's `Looper` (`Looper.getMainLooper()` via `Dispatchers.Main.immediate`). Because `DeadReckoningEstimator` is unsynchronized (`ArrayDeque` and mutable state), moving `LocationMonitorService` off `Dispatchers.Main.immediate` in the future would silently introduce a thread-safety race.
**Fix:** Consider passing `Handler(Looper.getMainLooper())` to `registerListener` or documenting the main-thread confinement contract on `InertialSensorTracker.start()`.

---

_Reviewed: 2026-12-30T03:10:00Z_
_Reviewer: the agent (gsd-code-reviewer)_
_Depth: standard_
