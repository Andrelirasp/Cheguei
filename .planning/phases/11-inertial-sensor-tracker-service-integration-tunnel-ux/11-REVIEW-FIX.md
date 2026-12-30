---
phase: 11-inertial-sensor-tracker-service-integration-tunnel-ux
fixed_at: 2026-12-30T03:10:00Z
review_path: .planning/phases/11-inertial-sensor-tracker-service-integration-tunnel-ux/11-REVIEW.md
iteration: 1
findings_in_scope: 2
fixed: 2
skipped: 0
status: all_fixed
---

# Phase 11: Code Review Fix Report

**Fixed at:** 2026-12-30T03:10:00Z
**Source review:** `.planning/phases/11-inertial-sensor-tracker-service-integration-tunnel-ux/11-REVIEW.md`
**Iteration:** 1

**Summary:**
- Findings in scope: 2
- Fixed: 2
- Skipped: 0

**Verification environment:** Main checkout (`/home/carloslira/Projetos/Cheguei`) — `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` passed (`BUILD SUCCESSFUL`, 33 actionable tasks).

## Fixed Issues

### WR-01: Active dead-reckoning state overwritten when `observeAlarms()` emits during a tunnel blackout

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt`
**Commit:** `596cedb`
**Status:** fixed
**Applied fix:** Guarded `updateMonitoringFromCurrentLocation(enabledAlarms)` in `observationJob` with `if (!isDeadReckoningActive)` so `alarmRepository.observeAlarms()` emissions during active dead-reckoning update `activeAlarms` without overwriting `MonitorState.Monitoring(isDeadReckoning = true)` or reverting the foreground notification to stale GPS state.

### IN-01: Implicit main-thread Looper confinement for `SensorEventListener`

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/service/InertialSensorTracker.kt`
**Commit:** `bb35544`
**Status:** fixed
**Applied fix:** Added an optional `mainHandler: Handler? = null` parameter to `InertialSensorTracker`'s `internal constructor`, passed `Handler(Looper.getMainLooper())` from the `@Inject constructor`, and used the 5-argument `SensorManager.registerListener(..., mainHandler)` overload when `mainHandler != null` (preserving the 4-argument overload for pure-JVM unit tests).

---

_Fixed: 2026-12-30T03:10:00Z_
_Fixer: the agent (gsd-code-fixer)_
_Iteration: 1_
