# Feature Research

**Domain:** Commuter Location Alarm — Tunnel/Subway Dead-Reckoning (`LOC-V2-01`) & Schedule Receiver Hardening (`SCHED-03`)
**Researched:** 2026-12-30
**Confidence:** HIGH (grounded in existing codebase + Android `SensorManager` / navigation dead-reckoning patterns)

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist when an alarm claims tunnel/subway resilience and reliable scheduled windows. Missing these = product feels broken or causes missed/false alarms.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Automatic GPS-loss handover to Dead-Reckoning (DR)** | Commuters cannot manually toggle "tunnel mode" before entering a subway or tunnel. | MEDIUM | Triggered in `LocationMonitorService` when no valid GPS fix arrives within a short gap (e.g., 10–15s) after a moving fix (`speed >= 2 m/s`). Anchors on `lastValidLocation` (lat/lng, bearing, speed). |
| **Last-known velocity + heading extrapolation** | Position must continue advancing along the commuter's travel vector rather than freezing at the tunnel entrance. | MEDIUM | Uses `Location.speed` (with fallback to delta between last 2 GPS fixes) and `Location.bearing` to project position updates on a periodic tick (e.g., every 2–3s) while underground. |
| **Uncertainty / confidence decay over time** | Inertial & constant-velocity estimates degrade rapidly; pretending an estimate is exact after 5 minutes underground causes false triggers. | MEDIUM | `estimatedAccuracyMeters` starts at `lastFix.accuracyMeters` and grows monotonically with elapsed DR time and distance (e.g., linear + drift term). Feeds directly into `TriggerValidator` accuracy gate. |
| **Hard DR horizon (TTL) & calm weak-signal fallback** | After 2–4 minutes without GPS or Zero-Velocity updates, extrapolation is pure guesswork. | LOW | Cap DR active window (e.g., 180s or max ~2.5 km) or when `estimatedAccuracyMeters` exceeds ceiling. Once expired, stop advancing position and surface existing `isWeakSignal = true` state (`MonitorState.Monitoring`). |
| **Clean GPS recovery handoff (no false speed-jump rejection)** | On tunnel exit, real GPS often jumps relative to DR position and has initial multipath noise. | MEDIUM | Keep `lastAcceptedGpsFix` separate from DR-synthesized fixes in `TriggerValidator`. On first real GPS return, compute plausibility speed against `lastAcceptedGpsFix` over total tunnel `dt` (not against DR position), then snap and clear DR state. |
| **Anti-false-trigger guard for `EXIT` & low-confidence `ENTER`** | Extrapolating a user *out* of an `EXIT` radius while GPS is lost in a garage/tunnel is a classic false alarm. | LOW | Never trigger `TriggerMode.EXIT` from DR-only fixes. For `TriggerMode.ENTER`, require `estimatedAccuracyMeters <= alarm.radiusMeters * 0.4f` (stricter than GPS's `0.5f`) and valid DR TTL. |
| **Multi-alarm `ScheduleTransitionType.END` explicit audio stop (`SCHED-03`)** | If Alarm A is ringing when its schedule window ends while Alarm B is still active, Alarm A must stop ringing immediately. | LOW | In `ScheduleReceiver.disarmAndClearTriggerIfNeeded(alarmId)`, explicitly call `alarmAudioController.stop()` (and dismiss `AlarmTriggerActivity` if active for `alarmId`) even when `hasActive == true` for other alarms. |
| **Mid-window retroactive arming on boot / time change (`SCHED-03`)** | If the phone reboots or crosses a timezone/clock change while inside an alarm's scheduled window, the alarm must still arm. | LOW | In `ScheduleReceiver.handleRescheduleAll()`, when `insideWindow && !alarm.isEnabled`, call `alarmRepository.armBySchedule(alarm.id)` and attempt `tryStartMonitoringFromSchedule()` (or show Android 14+ tap-to-start notification). |

### Differentiators (Competitive Advantage)

Features that align with Cheguei's Core Value (*"absolute reliability on arrival without battery drain or false triggers"* and *"humanized commuter design"*).

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| **Zero-Velocity Update (ZVU) via accelerometer variance** | Subways and buses stop at intermediate stations and traffic lights. Without ZVU, constant-velocity DR overshoots the destination and fires 1–2 stations early. | MEDIUM | Sample `Sensor.TYPE_LINEAR_ACCELERATION` (or `TYPE_ACCELEROMETER` high-pass) at `SENSOR_DELAY_NORMAL` / `GAME` only during active DR. When acceleration variance drops below stationary threshold for >3s, damp/zero DR velocity until motion resumes. |
| **Magnetometer-free heading delta (`TYPE_GAME_ROTATION_VECTOR`)** | Standard compass (`TYPE_ROTATION_VECTOR` / magnetometer) goes haywire inside steel subway cars and near third-rail/overhead power lines. | MEDIUM | Use `Sensor.TYPE_GAME_ROTATION_VECTOR` (gyro + accel only, no magnetometer) to track *relative* yaw changes from the tunnel-entry GPS bearing—handles curved tunnels without steel-induced compass spin. |
| **Calm humanized tunnel status in notification & Home** | Replaces technical jargon (`±142m DR covariance`) with reassuring commuter copy (*"Estimando trajeto (sem GPS)"*). | LOW | Add `isDeadReckoning: Boolean = false` (or `SignalStatus` enum: `GOOD`, `DEAD_RECKONING`, `WEAK`) to `MonitorState.Monitoring` so `MonitoringNotificationHelper` and `HomeScreen` show calm status without raw numbers. |
| **Battery-conscious sensor lifecycle** | Registering `SensorManager` listeners 100% of the time drains battery. | LOW | Register inertial sensors *only* when DR engages (GPS gap > threshold) and unregister immediately upon GPS recovery or service stop. |

### Anti-Features (Commonly Requested, Often Problematic)

Features that seem appealing for tunnel navigation but create high complexity, battery drain, or false-positive risks without helping Cheguei's offline-first commuter scope.

| Anti-Feature | Why Requested | Why Problematic | Alternative |
|--------------|---------------|-----------------|-------------|
| **Double-integration of raw accelerometer for position** | Sounds like "true inertial navigation" ($\Delta s = \iint a \, dt^2$). | Smartphone MEMS accelerometers have bias/noise that causes quadratic position explosion within 5–10 seconds, guaranteeing false triggers. | Anchor velocity on `lastKnownGpsSpeed` + apply exponential/linear decay + ZVU stationary damping. |
| **Offline rail/tunnel polyline map-matching** | Snapping DR position to subway tracks prevents lateral drift. | Requires bundling/updating city-specific transit geometry databases (GTFS/OSM), breaking Cheguei's zero-maintenance, worldwide, offline-first simplicity. | Use relative heading (`TYPE_GAME_ROTATION_VECTOR`) + bounded DR TTL + conservative `estimatedAccuracyMeters` growth. |
| **Wi-Fi SSID / cell-tower station fingerprinting** | Can reset drift at known underground stations. | Requires crowd-sourced or pre-mapped station BSSID databases and extra permissions (`NEARBY_WIFI_DEVICES` / `ACCESS_WIFI_STATE`), plus breaks in new cities. | Pure kinematic + inertial ZVU DR with strict confidence ceiling. |
| **Indefinite DR until arrival** | Users in 15-minute subways want the alarm to still fire underground. | After >3–4 minutes without GPS, cumulative error exceeds typical alarm radii (500m–1km), causing premature wake-ups or false confidence. | Cap DR at ~3 minutes; transition cleanly to `isWeakSignal = true` so the user is warned if signal never returns. |
| **Unconditional re-arming after manual user dismissal (`SCHED-03`)** | Naive mid-window boot check might re-arm an alarm the user already dismissed earlier in the same window. | Waking a commuter twice in one trip after they slid to dismiss is frustrating. | Track `lastDismissedWindowStart` (or only retroactively arm if `!alarm.isEnabled` and not dismissed in current window), or document clear behavior for `armedBySchedule`. |

## Feature Dependencies

```
[GPS Loss Detection (LocationMonitorService)]
    └──requires──> [Last Valid Fix Anchor (speed, bearing, accuracy)]
                       └──enhances──> [Kinematic Dead-Reckoning Tick]
                                          ├──enhances──> [ZVU Stationary Detection (SensorManager)]
                                          ├──enhances──> [Relative Heading Delta (TYPE_GAME_ROTATION_VECTOR)]
                                          └──requires──> [Confidence/Uncertainty Decay Model]
                                                             └──requires──> [TriggerValidator DR Gate & GPS Handoff]

[MonitorState.Monitoring (SignalStatus / isDeadReckoning)]
    └──requires──> [LocationMonitorService DR State]

[SCHED-03 Explicit Audio Stop]
    └──requires──> [ScheduleReceiver.disarmAndClearTriggerIfNeeded -> AlarmAudioController.stop()]

[SCHED-03 Mid-Window Retroactive Arming]
    └──requires──> [ScheduleWindowCalculator.isInsideWindow + AlarmRepository.armBySchedule]
```

### Dependency Notes

- **`TriggerValidator` DR Gate & GPS Handoff requires separate GPS vs DR anchor:** `TriggerValidator.evaluate()` currently stores a single `lastAcceptedFix` and rejects fixes implying `> 50 m/s`. If DR feeds synthetic `LocationFix` objects into `evaluate()`, `lastAcceptedFix` must remain the last *real* GPS fix so tunnel-exit recovery doesn't get falsely rejected as a speed spike.
- **`LocationMonitorService` owns sensor lifecycle:** `SensorManager` registration/unregistration must be tied to `LocationMonitorService`'s coroutine scope and `onDestroy()` / `ACTION_STOP_MONITORING` to guarantee zero sensor leaks.
- **`SCHED-03` Explicit Audio Stop depends on `AlarmAudioController` + `AlarmTriggerActivity` coordination:** Stopping `AlarmAudioController` inside `ScheduleReceiver` silences the speaker/headphones, and resetting `MonitorStateHolder` (already observed by `AlarmTriggerActivity`) closes the lock-screen UI if `AlarmTriggerActivity` finishes on non-`Triggered` state.

## MVP Definition (v2.0 Scope)

### Must-Have for v2.0 Launch

- [x] **Existing v1.x foundation** — `LocationMonitorService`, `PollingPolicy`, `TriggerValidator`, `AlarmAudioController`, `ScheduleReceiver`
- [ ] **DR Kinematics + Confidence Decay (`LOC-V2-01`)** — GPS-gap detection (>12s), velocity/bearing projection, linear/quadratic uncertainty growth, and 180s TTL cap.
- [ ] **Inertial ZVU + Relative Heading (`LOC-V2-01`)** — `TYPE_LINEAR_ACCELERATION` stationary detection + `TYPE_GAME_ROTATION_VECTOR` yaw delta, registered only during DR.
- [ ] **DR-Safe `TriggerValidator` & GPS Recovery (`LOC-V2-01`)** — Stricter DR `ENTER` accuracy gate, `EXIT` suppression during DR, and clean real-GPS snap on tunnel exit.
- [ ] **Calm DR UI State (`LOC-V2-01`)** — `MonitorState.Monitoring` & notification copy distinguishing active estimation from weak/lost signal.
- [ ] **Multi-alarm `END` audio stop (`SCHED-03`)** — Explicit `AlarmAudioController.stop()` in `ScheduleReceiver.disarmAndClearTriggerIfNeeded()`.
- [ ] **Mid-window boot/time-change arming (`SCHED-03`)** — Retroactive `armBySchedule` in `ScheduleReceiver.handleRescheduleAll()` when `insideWindow && !alarm.isEnabled`.

### Defer / Future Consideration (v2.1+)

- **User-configurable DR sensitivity / "Modo Metrô" toggle** — Defer unless real-world testing shows commuters need to opt out of DR; automatic activation is cleaner.
- **Barometer (`TYPE_PRESSURE`) underground detection** — Useful signal for subway entry, but many budget Android devices lack barometers; not needed for v2.0.

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| `SCHED-03` Multi-alarm `END` explicit audio stop | HIGH | LOW | P1 |
| `SCHED-03` Mid-window boot/time-change retroactive arming | HIGH | LOW | P1 |
| `LOC-V2-01` Kinematic DR + uncertainty decay + TTL | HIGH | MEDIUM | P1 |
| `LOC-V2-01` DR-safe `TriggerValidator` & GPS exit handoff | HIGH | MEDIUM | P1 |
| `LOC-V2-01` Inertial ZVU (stop detection at stations) | HIGH | MEDIUM | P1 |
| `LOC-V2-01` `TYPE_GAME_ROTATION_VECTOR` relative heading | MEDIUM | MEDIUM | P2 |
| `LOC-V2-01` Calm DR notification/Home copy | MEDIUM | LOW | P2 |

## Competitor Feature Analysis

| Feature | Google Maps / Waze | Transit / Moovit | Cheguei (v2.0 Approach) |
|---------|--------------------|------------------|-------------------------|
| **Tunnel DR** | Sensor fusion + map-matching to road/tunnel vector | Schedule/GTFS-realtime stop prediction | Offline kinematic + inertial ZVU + `GAME_ROTATION_VECTOR` (zero map/GTFS data) |
| **Confidence Decay** | Expanding blue accuracy halo; snaps to exit portal | Falls back to scheduled timetable | Monotonic `estimatedAccuracyMeters` growth + 180s TTL -> calm weak-signal fallback |
| **False-Trigger Prevention** | Road-snapped turn-by-turn constraints | Station-level stop confirmation | `EXIT` blocked in DR; `ENTER` gated by `estimatedAccuracyMeters <= 0.4 * radius`; 2-hit GPS recovery |

## Sources

- Existing Cheguei codebase: `LocationMonitorService.kt`, `TriggerValidator.kt`, `MonitorState.kt`, `ScheduleReceiver.kt`
- Domain research: Mobile navigation tunnel dead-reckoning (Kalman/uncertainty decay, post-tunnel multipath handoff) and Android `SensorManager` DR/ZVU patterns (`TYPE_GAME_ROTATION_VECTOR` vs magnetometer interference in subways)

---
*Feature research for: Cheguei v2.0 (LOC-V2-01 & SCHED-03)*
*Researched: 2026-12-30*
