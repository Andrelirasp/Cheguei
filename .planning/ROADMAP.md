# Roadmap: Cheguei

## Milestones

- ✅ **v1.0 MVP** — Phases 1–4.1 (shipped 2026-12-29)
- ✅ **v1.1 Fone, Auto-Update & Agenda** — Phases 5–8 (shipped 2026-12-29)
- 🚧 **v2.0 Túneis & Resiliência** — Phases 9–11 (in progress)

## Phases

<details>
<summary>✅ v1.0 MVP (Phases 1–4.1) — SHIPPED 2026-12-29</summary>

- [x] Phase 1: Foundation, Persistence & Reactive Home (5/5 plans) — completed 2026-12-29
- [x] Phase 2: Modal Map Editor & Geo Math (3/3 plans) — completed 2026-12-29
- [x] Phase 3: Adaptive Background Location Engine (3/3 plans) — completed 2026-12-29
- [x] Phase 4: Lock-Screen Trigger, Audio & Debug Simulator (3/3 plans) — completed 2026-12-29
- [x] Phase 4.1: Address tech debt: audit & nyquist (1/1 plan) — completed 2026-12-29

</details>

<details>
<summary>✅ v1.1 Fone, Auto-Update & Agenda (Phases 5–8) — SHIPPED 2026-12-29</summary>

- [x] Phase 5: Release Signing & Publish Foundation (1/1 plan) — completed 2026-12-29
- [x] Phase 6: Schema Migration v1→v2 & Headphone Audio Routing (2/2 plans) — completed 2026-12-29
- [x] Phase 7: Recurring Commute Schedules (3/3 plans) — completed 2026-12-29
- [x] Phase 8: GitHub Releases In-App Auto-Update (2/2 plans) — completed 2026-12-29

</details>

### 🚧 v2.0 Túneis & Resiliência (In Progress)

- [ ] **Phase 9: ScheduleReceiver Hardening** - Explicit multi-alarm END audio stop and retroactive mid-window boot/time-change arming
- [x] **Phase 10: Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety** - Velocity-anchored DR estimator with ZUPT, monotonic uncertainty, and DR-safe trigger gating (completed 2026-12-29)
- [ ] **Phase 11: Inertial Sensor Tracker, Service Integration & Tunnel UX** - Lazy SensorManager tracker, LocationMonitorService integration, calm Portuguese tunnel copy, and debug GPS-gap simulation

## Phase Details

### Phase 9: ScheduleReceiver Hardening
**Goal**: Scheduled alarms reliably silence audio at window end in multi-alarm setups and retroactively resume monitoring after reboots or clock changes inside an active window.
**Depends on**: Phase 7, Phase 8
**Requirements**: SCHED-03, SCHED-04
**Success Criteria** (what must be TRUE):
  1. When a scheduled alarm's `END` transition fires after it was triggered—even if other alarms remain enabled and `AlarmTriggerActivity` is not open—`ScheduleReceiver` explicitly calls `AlarmAudioController.stop()` without disrupting unrelated active alarms.
  2. When `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, or `MY_PACKAGE_REPLACED` fires while inside an active schedule window, eligible `scheduleEnabled` alarms are retroactively armed via `armBySchedule()` (`armedBySchedule = true`).
  3. On Android 14+ when background foreground-service start is blocked during retroactive arming, the user receives the high-priority tap-to-start notification fallback.
  4. Alarms that were manually stopped or dismissed during the current window are preserved and not unexpectedly re-armed on reboot or time-change broadcasts.
**Plans**: 1 plan

Plans:
- [ ] 09-01-PLAN.md — Harden ScheduleReceiver for multi-alarm END audio stop (SCHED-03) and retroactive mid-window arming with manual-stop preservation (SCHED-04)

### Phase 10: Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety
**Goal**: The pure-Kotlin location domain accurately extrapolates movement through GPS blackouts with bounded uncertainty and protects against false triggers or tunnel-exit rejections.
**Depends on**: Phase 4.1
**Requirements**: LOC-V2-01, LOC-V2-02
**Success Criteria** (what must be TRUE):
  1. `DeadReckoningEstimator` extrapolates position from the last valid GPS speed and bearing (`GeoUtils.bearingDegrees` / `GeoUtils.destinationPoint`), applies ZUPT clamping when stationary via `TYPE_LINEAR_ACCELERATION` variance, grows uncertainty monotonically, and enforces hard bounds (`<= 120s` / `<= 2000m`).
  2. `TriggerValidator` isolates real GPS fixes from synthetic dead-reckoning fixes (`isEstimated = true`), blocks `TriggerMode.EXIT` during dead-reckoning, and gates `TriggerMode.ENTER` on `estimatedAccuracy <= 0.4 * radiusMeters` with 3 consecutive hits aligned to perimeter polling cadence.
  3. Upon exiting a tunnel and receiving a real GPS fix, `TriggerValidator` recovers cleanly without falsely rejecting the post-tunnel position jump as a `> 50 m/s` speed-jump glitch.
**Plans**: 1/1 plans complete

Plans:
- [x] 10-01-PLAN.md — Pure-Kotlin DeadReckoningEstimator + GeoUtils spherical math (LOC-V2-01) and DR-safe TriggerValidator isolation (LOC-V2-02)

### Phase 11: Inertial Sensor Tracker, Service Integration & Tunnel UX
**Goal**: Background monitoring seamlessly engages lazy inertial dead-reckoning during tunnels, keeps the user informed with calm Portuguese status copy, and supports GPS-gap testing in debug builds.
**Depends on**: Phase 10
**Requirements**: LOC-V2-03, LOC-V2-04
**Success Criteria** (what must be TRUE):
  1. `InertialSensorTracker` lazily registers `SensorManager` (`TYPE_LINEAR_ACCELERATION` + `TYPE_GAME_ROTATION_VECTOR` with fallback) only after >10s of GPS loss inside `LocationMonitorService`, using `maxReportLatencyUs` batching and a timeout-bounded `PARTIAL_WAKE_LOCK` (`acquire(timeout)`) explicitly released on `onDestroy()` or end of `DEAD_RECKONING`, with zero new Android permissions.
  2. During active dead-reckoning, `MonitorState.Monitoring` (`isDeadReckoning`) and `MonitoringNotificationHelper` display calm Portuguese tunnel estimation copy, and fall back to `isWeakSignal = true` once dead-reckoning expires.
  3. In `BuildConfig.DEBUG` builds, `MockRouteSimulator` supports simulating GPS-loss tunnel segments to verify dead-reckoning handover and tunnel-exit recovery end-to-end.
**Plans**: 1 plan

Plans:
- [ ] 11-01-PLAN.md — InertialSensorTracker, LocationMonitorService DR integration, "Sinal de GPS perdido" UX, and debug tunnel simulation (LOC-V2-03, LOC-V2-04)

## Progress

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 9. ScheduleReceiver Hardening | v2.0 | 0/TBD | Not started | - |
| 10. Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety | v2.0 | 1/1 | Complete    | 2026-12-29 |
| 11. Inertial Sensor Tracker, Service Integration & Tunnel UX | v2.0 | 0/TBD | Not started | - |
