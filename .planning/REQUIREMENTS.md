# Requirements: Cheguei

**Defined:** 2026-12-29
**Milestone:** v2.0 — Túneis & Resiliência
**Core Value:** Absolute reliability on arrival without battery drain or false triggers — wake the user on time, even on locked screens and in silent/DND mode.

## v2.0 Requirements

Requirements for the v2.0 release. Each maps to roadmap phases.

### Schedule Hardening

- [x] **SCHED-03**: `ScheduleReceiver` explicitly stops `AlarmAudioController` on window `END` for a triggered `alarmId` even when other alarms remain enabled without `AlarmTriggerActivity` open.
- [x] **SCHED-04**: `ScheduleReceiver` retroactively arms `scheduleEnabled` alarms on `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED` when already inside an active window (marking `armedBySchedule = true`, using the Android 14+ tap-to-start notification fallback if background FGS start is blocked, and respecting prior manual stops/dismissals).

### Tunnel & Subway Dead-Reckoning

- [x] **LOC-V2-01**: Pure-Kotlin `DeadReckoningEstimator` extrapolates position from the last valid GPS speed and bearing (`GeoUtils.destinationPoint`), applies Zero-Velocity Update (ZUPT) clamping when stationary via `TYPE_LINEAR_ACCELERATION` variance, grows uncertainty monotonically, and enforces hard bounds (`<= 120s` / `<= 2000m`).
- [x] **LOC-V2-02**: `TriggerValidator` isolates real GPS fixes from synthetic dead-reckoning fixes (`isEstimated = true`), blocks `TriggerMode.EXIT` during dead-reckoning, gates `TriggerMode.ENTER` on `estimatedAccuracy <= 0.4 * radiusMeters` with 3 consecutive hits aligned to perimeter polling cadence, and allows clean GPS recovery upon tunnel exit without false `> 50 m/s` speed-jump rejections.
- [ ] **LOC-V2-03**: `InertialSensorTracker` lazily registers `SensorManager` (`TYPE_LINEAR_ACCELERATION` + `TYPE_GAME_ROTATION_VECTOR` with fallback) only after >10s of GPS loss inside `LocationMonitorService`, using `maxReportLatencyUs` batching and a timeout-bounded `PARTIAL_WAKE_LOCK` (`acquire(timeout)` with explicit release in `onDestroy()` / end of `DEAD_RECKONING`), with zero new Android permissions (`ACTIVITY_RECOGNITION` / `HIGH_SAMPLING_RATE_SENSORS`).
- [ ] **LOC-V2-04**: `MonitorState.Monitoring` (`isDeadReckoning`), `MonitoringNotificationHelper`, and `MockRouteSimulator` (`BuildConfig.DEBUG`) display calm Portuguese tunnel estimation status, fall back to `isWeakSignal = true` once dead-reckoning expires, and support simulating GPS-loss tunnel segments in debug mode.

## Future Requirements

- **LOC-V2-05**: Optional calibration/learning of device-specific tunnel drift profiles (deferred beyond v2.0).

## Out of Scope

| Feature | Reason |
|---------|--------|
| Double-integration of raw accelerometer | Quadratic drift (~180m in 60s) and zero delta during constant-speed subway cruising |
| Magnetometer-based heading (`TYPE_ROTATION_VECTOR` primary) | Steel subway cars and third rails severely distort magnetic heading |
| `ACTIVITY_RECOGNITION` / `HIGH_SAMPLING_RATE_SENSORS` | Violates locked MVP/v2 permission budget and adds Play Store policy friction |
| `ACCESS_BACKGROUND_LOCATION` | Unnecessary with `ForegroundService` + Android 14+ tap-to-start notification fallback |
| New third-party Gradle dependencies | Standard Android SDK `SensorManager` + pure Kotlin math cover all v2.0 needs |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| SCHED-03 | Phase 9 | Complete |
| SCHED-04 | Phase 9 | Complete |
| LOC-V2-01 | Phase 10 | Complete |
| LOC-V2-02 | Phase 10 | Complete |
| LOC-V2-03 | Phase 11 | Pending |
| LOC-V2-04 | Phase 11 | Pending |

**Coverage:**
- v2.0 requirements: 6 total
- Mapped to phases: 6
- Unmapped: 0

---
*Requirements defined: 2026-12-29*
*Last updated: 2026-12-29 for milestone v2.0*
