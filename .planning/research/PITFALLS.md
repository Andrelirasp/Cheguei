# Pitfalls Research

**Domain:** Android Inertial Dead-Reckoning (`LOC-V2-01`) & Background Schedule Hardening (`SCHED-03`) on an existing `ForegroundService` location alarm app
**Researched:** 2026-12-30
**Confidence:** MEDIUM (verified against Cheguei codebase + Android SDK/sensor behavior)

## Critical Pitfalls

### Pitfall 1: Double-Integration Drift & Constant-Velocity Blindness in Subways

**What goes wrong:**
Integrating raw MEMS accelerometer readings once for velocity and twice for position ($\Delta x = \iint a \, dt^2$) causes quadratic position drift within 15–30 seconds. Conversely, during steady subway cruising between stations, true acceleration is near zero ($a \approx 0$), so an accelerometer-only integrator thinks the train stopped or drifts purely on sensor bias.

**Why it happens:**
Smartphone MEMS accelerometers have static bias offsets ($0.05\text{–}0.2\text{ m/s}^2$) and white noise. Even a $0.1\text{ m/s}^2$ uncompensated bias produces $\frac{1}{2}(0.1)(60)^2 = 180\text{ m}$ of phantom displacement in 60 seconds, and $720\text{ m}$ in 2 minutes.

**How to avoid:**
- **Do NOT use naive double-integration** of `TYPE_LINEAR_ACCELERATION` for displacement.
- **Use Velocity-Anchored Extrapolation + Inertial Motion Gating:** Anchor dead-reckoning to the last valid GPS speed ($v_0$ from `Location.speed` or `lastAcceptedFix` delta, clamped to realistic transit bounds e.g. $2\text{–}35\text{ m/s}$) and heading. Use the accelerometer *only* to classify motion state (cruising/vibrating vs. stationary at an intermediate station) and detect major deceleration/stop events, decaying velocity toward zero when stationary or when dead-reckoning age grows.
- **Enforce hard dead-reckoning bounds:** Cap continuous dead-reckoning at **max 90–120 seconds** OR **max 1,500–2,000 meters** (whichever comes first), after which dead-reckoning halts and reverts to *"Weak GPS"* warning state rather than hallucinating further movement.

**Warning signs:**
- Estimated remaining distance continues dropping at constant rate while the train is stopped at an underground station.
- Dead-reckoned distance diverges by $>300\text{ m}$ after 60 seconds in field tests.

**Phase to address:**
Phase 1 of v2.0 (Dead-Reckoning Engine / Domain Math & Bounds)

---

### Pitfall 2: Magnetometer Distortion Inside Steel Subway Cars & Tunnels

**What goes wrong:**
Using `Sensor.TYPE_ROTATION_VECTOR` or `TYPE_MAGNETIC_FIELD` for heading inside a subway car or electrified rail tunnel causes sudden $45^\circ\text{–}180^\circ$ heading jumps. Dead-reckoning then projects the user's position sideways or backward away from the destination, missing the arrival radius or triggering an adjacent-line false alarm.

**Why it happens:**
Subway cars (steel bodies), DC/AC traction motors, third rails, and reinforced concrete tunnels create severe hard-iron and soft-iron magnetic anomalies that overwhelm Earth's $\sim25\text{–}65\ \mu\text{T}$ magnetic field.

**How to avoid:**
- **Anchor heading to the last valid GPS `bearing`** (smoothed over the last 2–3 valid fixes with speed $>2\text{ m/s}$), NOT the magnetometer.
- If adjusting heading for gentle tunnel curves, use **`Sensor.TYPE_GAME_ROTATION_VECTOR`** (gyro + accelerometer only, no magnetometer) to track *relative yaw delta* ($\Delta\psi$) from the pre-tunnel GPS bearing—and reject $\Delta\psi$ spikes caused by the user picking up or rotating the phone in their hand.
- If `TYPE_GAME_ROTATION_VECTOR` is unavailable on a device, hold the last valid GPS bearing constant (subways/tunnels are locally linear over 60–120s).

**Warning signs:**
- Heading in debug logs swings wildly when train accelerates/brakes or passes tunnel pillars.
- Estimated track bends $90^\circ$ into city blocks when riding a straight underground line.

**Phase to address:**
Phase 1 of v2.0 (Heading & Sensor Fusion Design)

---

### Pitfall 3: Pocket Orientation & Device-Frame vs. World-Frame Axis Confusion

**What goes wrong:**
Reading raw `event.values[0..2]` from `TYPE_LINEAR_ACCELERATION` assumes the phone is held flat and aligned with the train's travel direction. When the commuter puts the phone in a pants pocket, backpack, or tilts it while sleeping, longitudinal braking looks like lateral or vertical motion, breaking stop/motion detection.

**Why it happens:**
`SensorManager` reports accelerometer vectors in the **device coordinate frame** (X right, Y top, Z out of screen), which rotates arbitrarily relative to the world/vehicle frame whenever the user shifts posture.

**How to avoid:**
- For **motion vs. stationary classification** (detecting subway rail vibration vs. stopped at a station), use **orientation-invariant scalar magnitude** ($\|\vec{a}\| = \sqrt{a_x^2 + a_y^2 + a_z^2}$) on a sliding window variance (e.g., 2–3s window of `TYPE_LINEAR_ACCELERATION`), which is completely independent of how the phone sits in a pocket.
- Only if computing directional acceleration, transform the vector via `SensorManager.getRotationMatrixFromVector()` + matrix multiplication into world coordinates—never assume device Y = forward.

**Warning signs:**
- Dead-reckoning works when holding the phone upright in hand, but stalls or false-triggers when placed upside-down in a pocket.

**Phase to address:**
Phase 1 of v2.0 (Inertial Motion Classifier)

---

### Pitfall 4: `SensorManager` Stalling on Screen-Off & `PARTIAL_WAKE_LOCK` Battery Drain

**What goes wrong:**
Two opposite failures occur when registering `SensorManager` inside `LocationMonitorService`:
1. **No WakeLock:** `ForegroundService` keeps the process alive, **not** the CPU. Once the user locks the screen and puts the phone in their pocket, the AP suspends (`autosleep`) and `onSensorChanged()` stops firing completely—making dead-reckoning dead on arrival when the user is asleep.
2. **Always-On WakeLock + High-Rate Sensors:** Holding a `PARTIAL_WAKE_LOCK` and `SENSOR_DELAY_GAME` for the entire commute drains battery rapidly, triggers Android Vitals excessive wake-lock warnings, and provokes OEMs (HyperOS/MIUI, OneUI) to kill the service.

**Why it happens:**
Developers assume `startForeground()` prevents CPU sleep, or register high-frequency sensors at service start instead of only during GPS blackouts.

**How to avoid:**
- **Lazy Sensor Activation:** Keep `SensorManager` completely unregistered while GPS is healthy. Only register inertial listeners when `elapsedSinceValidFix > 10_000L` (10s without valid GPS) AND `lastValidSpeed >= MIN_TRANSIT_SPEED_MPS` (e.g., $2.0\text{ m/s}$). Unregister immediately when GPS recovers or when the dead-reckoning max window expires.
- **Use Hardware Sensor Batching (`maxReportLatencyUs`)** (e.g., `samplingPeriodUs = 100_000` (10Hz), `maxReportLatencyUs = 5_000_000` (5s)) or acquire a **ref-counted-false `PARTIAL_WAKE_LOCK` with a strict timeout** (`acquire(MAX_DEAD_RECKONING_MS + 5_000L)`) *only* during active dead-reckoning, releasing it immediately on GPS recovery or `onDestroy()`.

**Warning signs:**
- Dead-reckoning works in emulator/desk tests with screen on, but produces zero updates when testing in a pocket with screen locked.
- Battery usage spikes $>10\%$/hour even on open-air surface routes with good GPS.

**Phase to address:**
Phase 2 of v2.0 (Service Integration & Power Management)

---

### Pitfall 5: False Arrival Triggers & `TriggerValidator` Tunnel-Exit Rejection

**What goes wrong:**
Integrating dead-reckoning directly into `LocationMonitorService` + `TriggerValidator` breaks two critical invariants in Cheguei's existing `TriggerValidator.kt`:
1. **False Trigger During Blackout:** If dead-reckoned fixes are fed into `TriggerValidator` with low synthetic accuracy (e.g. `10f`), 2 consecutive ticks 2.5s apart inside the perimeter will fire `AlarmTriggerActivity` even if the train actually stopped 800m earlier.
2. **Silent Rejection at Tunnel Exit:** `TriggerValidator.MAX_SPEED_METERS_PER_SECOND` (`50.0 m/s`) compares each new fix against `lastAcceptedFix`. If dead-reckoning was NOT updating `lastAcceptedFix` (or drifted 1.5 km off), the first real GPS fix upon exiting a tunnel can have `distance / dt` appear as $>50\text{ m/s}$ (or if `lastValidFixElapsedMs` is stale, `dt` is huge or `ageNanos` / speed checks behave unexpectedly), causing `TriggerValidator` to reject real GPS fixes right as the user nears their stop!

**Why it happens:**
`TriggerValidator` was designed strictly for real GNSS fixes (`MAX_ACCURACY_METERS = 100f`, `accuracy <= radiusMeters / 2f`, `MAX_SPEED_METERS_PER_SECOND = 50.0`), not hybrid synthetic estimates with growing error radii.

**How to avoid:**
- **Separate Real vs. Estimated Fix Streams (or Tag `FixSource.GPS` vs `FixSource.DEAD_RECKONING`):**
  - Never overwrite `lastAcceptedGpsFix` with a dead-reckoned position.
  - Model dead-reckoning uncertainty explicitly ($\sigma(t) = \sigma_0 + v_{\text{err}} \cdot t$). Only allow a dead-reckoned fix to trigger an `ENTER` alarm if the user's *entire* uncertainty circle is conservatively inside the perimeter (or require explicit user opt-in / higher confidence + larger margin, and never allow dead-reckoning alone to trigger `EXIT` alarms prematurely).
  - When a **real GPS fix** arrives after a dead-reckoning window (`gap > 15s`), **bypass or relax the `50 m/s` jump check against the stale pre-tunnel fix** if the new GPS fix itself has good accuracy (e.g., `accuracy <= 35f`) and fresh `elapsedRealtimeNanos`, and immediately reset dead-reckoning state.

**Warning signs:**
- Alarm triggers 1–2 stations early inside a tunnel.
- Alarm fails to trigger immediately after emerging from a tunnel because `TriggerValidator` returns `Rejected` on the first 1–2 real GPS fixes.

**Phase to address:**
Phase 2 of v2.0 (`TriggerValidator` & `LocationMonitorService` Hybrid Fusion)

---

### Pitfall 6: `ScheduleReceiver` Multi-Alarm `END` Leaving Audio Playing (`SCHED-03`)

**What goes wrong:**
In `ScheduleReceiver.kt`, when `ScheduleTransitionType.END` fires for Alarm A while Alarm B is still enabled (`hasActive == true`):
1. `disarmAndClearTriggerIfNeeded(alarmId)` cancels the arrival notification and resets `monitorStateHolder`, **but never calls `alarmAudioController.stop()`**.
2. Because `hasActive` is `true`, `locationServiceController.syncMonitoring(false)` is **not** called, so `LocationMonitorService.onDestroy()` never runs.
3. Result: Alarm A's ringtone/vibration keeps playing indefinitely in the background even though Alarm A was disarmed and its notification was dismissed!

**Why it happens:**
`AlarmAudioController` is a `@Singleton` started by `LocationMonitorService` on trigger, and `ScheduleReceiver` currently delegates audio stop implicitly to `LocationMonitorService.onDestroy()`—which only runs when *zero* alarms remain enabled.

**How to avoid:**
- Inject `AlarmAudioController` into `ScheduleReceiver` and explicitly call `alarmAudioController.stop()` inside `disarmAndClearTriggerIfNeeded(alarmId)` whenever `triggered?.alarmId == alarmId`.
- Also verify `LocationMonitorService` clears `alarmId` from `triggeredAlarmIds` (via `observeAlarms()` `retainAll(enabledIds)`) so re-arming later works cleanly.

**Warning signs:**
- Enable two alarms (one scheduled, one manual); let the scheduled alarm trigger; wait for its `END` window transition -> notification disappears, `MonitorState` resets, **sound keeps playing**.

**Phase to address:**
Phase 3 of v2.0 (`SCHED-03` ScheduleReceiver Hardening)

---

### Pitfall 7: `ScheduleReceiver` Failing Retroactive Arming on Boot / Clock Change (`SCHED-03`)

**What goes wrong:**
In `ScheduleReceiver.handleRescheduleAll()` (called on `BOOT_COMPLETED`, `TIME_CHANGED`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`), the loop checks:
```kotlin
if (insideWindow && alarm.isEnabled) {
    tapToStartLabel = tapToStartLabel ?: alarm.label
} else if (!insideWindow && alarm.armedBySchedule) {
    disarmAndClearTriggerIfNeeded(alarm.id)
}
```
If the phone was powered off before `START` (or the user changed system time/timezone into an active window), `alarm.isEnabled` is still `false`. `handleRescheduleAll()` schedules the *next* future transition and skips arming the alarm for the *current* active window—leaving the commuter unmonitored for the entire rest of that window.

**Why it happens:**
`handleRescheduleAll()` assumed `START` already ran before reboot/time change, only checking `alarm.isEnabled` instead of `insideWindow && !alarm.isEnabled`.

**How to avoid:**
- Inside `handleRescheduleAll()`, when `insideWindow && !alarm.isEnabled` (for `alarm.scheduleEnabled == true`), **retroactively call `alarmRepository.armBySchedule(alarm.id)`** before computing `enabledAlarms` and calling `tryStartMonitoringFromSchedule()` / showing the Android 14+ tap-to-start notification.
- **Guard against unintended re-arming after manual user dismissal:** Only retroactively arm if the user didn't explicitly dismiss/disable it during the *same* window (or document/track `lastDismissedWindowStartEpoch` if needed so rebooting doesn't re-arm an already-completed commute).

**Warning signs:**
- Reboot device at 07:30 for a `07:00–09:00` scheduled alarm -> `ScheduleReceiver` reschedules tomorrow's `07:00`, but today's alarm remains disabled (`isEnabled = false`).

**Phase to address:**
Phase 3 of v2.0 (`SCHED-03` ScheduleReceiver Hardening)

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Feeding dead-reckoned coordinates into `LocationMonitorService` as fake `Location("dead_reckoning")` with hardcoded `accuracy = 15f` | Reuses `TriggerValidator` without changing its signature | False triggers inside tunnels; corrupts `lastAcceptedFix` and rejects real GPS at tunnel exit | **Never** — always tag fix source or keep dead-reckoning validation separate |
| Registering `SensorManager` permanently in `LocationMonitorService.onCreate()` | Simpler lifecycle | Continuous CPU/sensor battery drain even on open-air trips with 100% GPS | **Never** — register lazily only on GPS blackout |
| Holding an indefinite `WakeLock.acquire()` without timeout | Prevents sensor stall when screen locks | Battery drain & Google Play / Android Vitals wake-lock violations if service crashes | **Never** — always pass `acquire(timeoutMs)` bounded to max dead-reckoning duration |
| Ignoring `lastDismissedWindow` on `BOOT_COMPLETED` retroactive arming | 2-line fix in `handleRescheduleAll()` | If user arrives early, dismisses alarm, and reboots inside the same window, alarm re-arms | Acceptable in v2.0 MVP if documented; add window-dismissal timestamp if users report it |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| **`SensorManager` + `ForegroundService`** | Assuming `FOREGROUND_SERVICE_TYPE_LOCATION` keeps CPU awake with screen off | Use `maxReportLatencyUs` batching + bounded `PARTIAL_WAKE_LOCK` only during active GPS loss |
| **`TriggerValidator` + Tunnel Exit** | Comparing first post-tunnel GPS fix against pre-tunnel `lastAcceptedFix` with strict `50 m/s` speed cap | Allow stale-gap recovery (`dt > MAX_FIX_AGE_NANOS`) when the new real GPS fix has high accuracy (`<= 35f`) |
| **`PollingPolicy` + Dead-Reckoning** | Switching `PollingTier` to `FAR` or stopping `FusedLocationProviderClient` while dead-reckoning | Keep `FusedLocationProviderClient` running at `MEDIUM`/`NEAR` during dead-reckoning so real GPS recovery happens immediately upon tunnel exit |
| **`ScheduleReceiver` + `AlarmAudioController`** | Relying on `LocationMonitorService.onDestroy()` to stop audio on schedule `END` | Inject `AlarmAudioController` directly into `ScheduleReceiver` and call `stop()` when `triggered?.alarmId == alarmId` |
| **`ScheduleReceiver` + Android 14+ FGS** | Calling `startForegroundService()` unconditionally from `BOOT_COMPLETED` / `TIME_CHANGED` | Always go through `locationServiceController.tryStartMonitoringFromSchedule()` and fall back to `showScheduleTapToStartNotification()` on `SecurityException` / `ForegroundServiceStartNotAllowedException` |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Unbatched `SENSOR_DELAY_FASTEST` / `GAME` (`50–200 Hz`) on main thread | UI jank, dropped frames, high CPU wakeups | Use `SENSOR_DELAY_NORMAL` / `10 Hz` (`100_000 us`) with `Dispatchers.Default` and `maxReportLatencyUs` | Immediately on mid/low-end devices |
| Heavy `Room` queries on `BroadcastReceiver.onReceive()` main thread | ANR after 10s on boot when multiple receivers run | Keep `goAsync()` + `Dispatchers.IO` + `withTimeoutOrNull` (already used in `ScheduleReceiver.kt`) | During cold boot with 5+ alarms |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Showing dead-reckoned distance as if it were exact GPS | User trusts stale/drifted estimate and misses or panics at wrong stop | Keep subtle *"Estimando posição (túnel)"* / weak-signal indicator in notification & `MonitorState.Monitoring` |
| Triggering `AlarmTriggerActivity` on low-confidence dead-reckoning 1.5 km early | Wakes sleeping commuter 2 stations too early | Require conservative uncertainty-adjusted perimeter check and cap dead-reckoning at 90–120s / 1.5–2 km |

## "Looks Done But Isn't" Checklist

- [ ] **Dead-Reckoning Screen-Off Test:** Verified on physical device with screen locked (`adb shell dumpsys power` / pocket test), not just Android Studio emulator with screen awake.
- [ ] **Tunnel-Exit Recovery:** Verified that exiting a 60s GPS blackout does NOT get rejected by `TriggerValidator.MAX_SPEED_METERS_PER_SECOND` (`50 m/s`).
- [ ] **Station Stop Gating:** Verified that stopping at an intermediate underground station for 45s does NOT keep advancing the dead-reckoned position at cruising speed.
- [ ] **Max Dead-Reckoning Bounds:** Verified that after max time (90–120s) or max distance (1.5–2 km) without GPS, dead-reckoning stops extrapolating and transitions cleanly to weak-signal state.
- [ ] **Multi-Alarm Schedule `END`:** Verified with 2 active alarms (1 scheduled + 1 manual) that when the scheduled alarm triggers and hits `END`, its audio stops immediately while the manual alarm continues monitoring.
- [ ] **Mid-Window Boot/Time-Change:** Verified via `adb` broadcast (`BOOT_COMPLETED` / `TIME_CHANGED`) inside an active schedule window that an unarmed scheduled alarm is retroactively armed (and shows tap-to-start notification if FGS start is blocked).

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Dead-reckoning causes false triggers in production | LOW | Gate dead-reckoning behind a feature flag / `PreferencesDataStore` toggle or tighten max time bound (e.g. 60s) without schema migration |
| WakeLock drain reported on specific OEM | LOW | Reduce sensor sampling to 5 Hz, rely on `maxReportLatencyUs`, or shorten WakeLock acquisition timeout |
| Reboot re-arms an already-dismissed scheduled alarm | LOW | Add `lastDismissedEpochMillis` column or DataStore key per alarm ID to skip retroactive arming for the current window |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| Double-integration drift & cruising blindness | Phase 1 (Dead-Reckoning Domain Engine) | JVM unit tests with simulated constant-speed, station-stop, and bias-noise IMU streams |
| Magnetometer distortion in subways | Phase 1 (Dead-Reckoning Domain Engine) | Unit tests verifying `TYPE_GAME_ROTATION_VECTOR` / GPS-bearing lock ignores magnetic spikes |
| Pocket orientation mismatch | Phase 1 (Dead-Reckoning Domain Engine) | Unit tests with rotated device-frame acceleration vectors yielding identical motion classification |
| `SensorManager` screen-off stall & WakeLock drain | Phase 2 (`LocationMonitorService` Integration) | Physical device test with screen off >60s + `dumpsys batterystats` / WakeLock release check |
| `TriggerValidator` false triggers & tunnel-exit rejection | Phase 2 (`LocationMonitorService` & `TriggerValidator`) | Unit tests for post-tunnel GPS jump recovery + `MockRouteSimulator` tunnel simulation |
| Multi-alarm `END` audio leak (`SCHED-03`) | Phase 3 (`ScheduleReceiver` Hardening) | Unit test in `ScheduleReceiverTest` verifying `alarmAudioController.stop()` when second alarm remains active |
| Missing retroactive arming on boot/time-change (`SCHED-03`) | Phase 3 (`ScheduleReceiver` Hardening) | Unit test in `ScheduleReceiverTest` for `BOOT_COMPLETED` and `TIME_CHANGED` inside active window with `isEnabled = false` |

## Sources

- Cheguei codebase inspection: `LocationMonitorService.kt`, `TriggerValidator.kt`, `PollingPolicy.kt`, `ScheduleReceiver.kt` (verified directly)
- Android Developers documentation via WebSearch: `SensorManager` batching (`maxReportLatencyUs`), `PowerManager.PARTIAL_WAKE_LOCK`, `ForegroundService` CPU sleep behavior, `BOOT_COMPLETED` / `TIME_CHANGED` / `AlarmManager` exact alarm constraints (MEDIUM confidence)
- Inertial Navigation / Subway Dead-Reckoning literature via WebSearch: MEMS double-integration drift, hard/soft-iron magnetometer distortion in rail tunnels, non-holonomic & motion-state constraints (MEDIUM confidence)

---
*Pitfalls research for: Cheguei v2.0 (LOC-V2-01 Dead-Reckoning & SCHED-03 Schedule Hardening)*
*Researched: 2026-12-30*
