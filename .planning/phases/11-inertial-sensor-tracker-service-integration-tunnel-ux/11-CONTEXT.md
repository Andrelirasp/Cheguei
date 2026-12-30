# Phase 11: Inertial Sensor Tracker, Service Integration & Tunnel UX - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Wire the pure-Kotlin `DeadReckoningEstimator` and hardened `TriggerValidator` (Phase 10) into Android's `LocationMonitorService` via a lazy, timeout-bounded `InertialSensorTracker` (`LOC-V2-03`), expose calm/minimal Portuguese status (`"Sinal de GPS perdido"`) during tunnel estimation with `isWeakSignal = true` fallback on expiry, and support simulating GPS-loss tunnel segments in `BuildConfig.DEBUG` `MockRouteSimulator` (`LOC-V2-04`).

</domain>

<decisions>
## Implementation Decisions

### Tunnel Status Copy (`LOC-V2-04`)
- Use short, uncluttered Portuguese copy `"Sinal de GPS perdido"` (without extra explanatory text) when dead-reckoning is active, keeping the persistent notification and Home status clean.

### Decided autonomously
- [Lazy Sensors] Q: "When and how should `InertialSensorTracker` register `SensorManager`?" → Selected: "Register `TYPE_LINEAR_ACCELERATION` + `TYPE_GAME_ROTATION_VECTOR` (`TYPE_ROTATION_VECTOR` fallback) at `SENSOR_DELAY_UI` with `maxReportLatencyUs = 500_000` only after `> 10s` of GPS loss" — isolated in `InertialSensorTracker.kt` and `LocationMonitorService.kt`.
- [WakeLock Safety] Q: "How should `PARTIAL_WAKE_LOCK` be bounded?" → Selected: "Acquire with `acquire(130_000L)` (120s DR cap + 10s margin) only while DR is active and release explicitly on GPS recovery, DR expiry, or `onDestroy()`" — local lifecycle guard in `LocationMonitorService.kt`.
- [State Contract] Q: "How should `MonitorState.Monitoring` expose DR status?" → Selected: "Add `val isDeadReckoning: Boolean = false` (defaulting to `false`), falling back to `isWeakSignal = true` on DR expiry" — backward-compatible default parameter in `MonitorState.kt`.
- [Debug Tunnel Sim] Q: "How should `BuildConfig.DEBUG` simulate a tunnel GPS gap?" → Selected: "Add a 'Simular túnel (sem GPS)' option/segment in `MockRouteSimulator` and `DebugSimulatorSheet` that pauses GPS fixes for a tunnel window before resuming near the target" — debug-only UI/simulator code.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `DeadReckoningEstimator.kt` & `TriggerValidator.kt`: Pure-Kotlin DR engine and GPS/DR isolation from Phase 10.
- `LocationMonitorService.kt`: Existing `FusedLocationProviderClient` loop, `PollingPolicy`, `MonitorStateHolder`, and `onDestroy()` cleanup.
- `MonitoringNotificationHelper.kt`: Persistent monitoring notification builder.
- `MockRouteSimulator.kt` & `DebugSimulatorSheet.kt`: `BuildConfig.DEBUG`-only route simulator.

### Integration Points
- `InertialSensorTracker.kt` (new class in `service/`)
- `LocationMonitorService.kt` (lazy DR loop, `PARTIAL_WAKE_LOCK`, `InertialSensorTracker` & `DeadReckoningEstimator` wiring)
- `MonitorState.kt`, `MonitoringNotificationHelper.kt`, `HomeScreen.kt` (`isDeadReckoning` / `"Sinal de GPS perdido"` copy)
- `MockRouteSimulator.kt`, `DebugSimulatorSheet.kt` (tunnel GPS-gap simulation)

</code_context>

<specifics>
## Specific Ideas

- Keep `"Sinal de GPS perdido"` concise without extra explanatory sentences.
- Ensure `PARTIAL_WAKE_LOCK` uses `acquire(timeout)` AND explicit `release()` in `onDestroy()` / end of `DEAD_RECKONING`.
- Zero new Gradle dependencies and zero new Android permissions.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
