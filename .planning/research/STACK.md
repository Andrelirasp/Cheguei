# Stack Research — v2.0 Túneis & Resiliência

**Domain:** Android Offline-First Commuter Location Alarm (Inertial Dead-Reckoning & Schedule Hardening)  
**Researched:** 2026-12-30  
**Confidence:** MEDIUM (verified against Android Developers SDK docs via Context7 & WebSearch for API 26–36)

> **Scope Note:** This document covers **only** the stack additions and Android SDK APIs required for v2.0 (`LOC-V2-01` tunnel/subway dead-reckoning and `SCHED-03` `ScheduleReceiver` hardening). The existing validated stack (`AGP 9.1.1`, `Kotlin 2.2.10`, `KSP 2.3.16`, `Compose BOM 2026.03.01`, `Hilt 2.61`, `Room 2.8.5`, `DataStore 1.3.0`, `MapLibre 13.7.1`, `Play Services Location 21.4.0`) remains unchanged. **Zero new Gradle dependencies and zero new Android permissions are required.**

---

## Recommended Stack

### Core Technologies (Android SDK — Zero External Dependencies)

| Technology | API Level / Version | Purpose | Why Recommended |
|------------|---------------------|---------|-----------------|
| **`SensorManager` + `Sensor.TYPE_GAME_ROTATION_VECTOR`** | Android SDK (API 18+, safe on `minSdk 26`–`36`) | Relative heading / yaw delta tracking during GPS loss | Fuses accelerometer + gyroscope **without magnetometer**. Subway tunnels and trains contain heavy steel structures and high-voltage traction rails that corrupt magnetometer readings; `TYPE_GAME_ROTATION_VECTOR` is immune to magnetic interference and tracks turns relative to the last valid GPS bearing. |
| **`Sensor.TYPE_LINEAR_ACCELERATION`** | Android SDK (API 9+, safe on `minSdk 26`–`36`) | Gravity-free 3-axis acceleration ($m/s^2$) for motion & station-stop detection (ZUPT) | Isolates linear vehicle acceleration/deceleration from gravity. Enables a Zero-Velocity Update (ZUPT) heuristic to detect when a train/bus is stopped at a station or moving at steady speed, preventing runaway distance extrapolation while stationary. |
| **`SensorManager.getRotationMatrixFromVector()` & `getOrientation()`** | Android SDK (API 9+, safe on `minSdk 26`–`36`) | Quaternion/rotation-vector to Azimuth/Pitch/Roll conversion | Built-in static helpers in `android.hardware.SensorManager` that convert `TYPE_GAME_ROTATION_VECTOR` events into a 3×3 rotation matrix and extract azimuth (yaw) angle in radians without third-party matrix libraries. |
| **Pure-Kotlin Dead-Reckoning Math (`domain/location/`)** | Kotlin `2.2.10` (stdlib `kotlin.math`) | Velocity anchoring, heading-delta integration, spherical forward projection, and drift capping | Keeping the dead-reckoning estimator as pure Kotlin in `domain/location/` (decoupled from `SensorEvent`) makes it 100% deterministic and testable on the JVM with existing `JUnit 4` + `MockK` + `kotlinx-coroutines-test`. |

### Supporting APIs & Fallbacks

| API / Component | API Level / Version | Purpose | When to Use |
|-----------------|---------------------|---------|-------------|
| **`Sensor.TYPE_ROTATION_VECTOR`** | Android SDK (API 9+) | Magnetometer-fused orientation fallback | Use **only** when `sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)` returns `null` (budget devices lacking a hardware gyroscope). |
| **`SensorManager.SENSOR_DELAY_UI` / `SENSOR_DELAY_NORMAL`** | Android SDK (API 3+) | Low-power sensor sampling (~15–20 Hz or ~5 Hz) | Always for tunnel monitoring. Keeps sampling well below the 200 Hz threshold so `HIGH_SAMPLING_RATE_SENSORS` is never needed and battery impact stays minimal. |
| **`Location.getSpeed()` & `Location.getBearing()`** | Android SDK (API 1+) | Initial velocity and heading anchor at tunnel entry | Captured from `FusedLocationProviderClient` fixes (`hasSpeed()`, `hasBearing()`) or computed from the last two accepted `LocationFix` points before GPS signal loss. |
| **`SystemClock.elapsedRealtimeNanos()`** | Android SDK (API 17+) | Monotonic time delta ($\Delta t$) for dead-reckoning & drift caps | Matches `TriggerValidator` and `LocationFix.elapsedRealtimeNanos`; immune to wall-clock (`TIME_SET` / `TIMEZONE_CHANGED`) jumps. |
| **`SCHED-03` Existing APIs (`AlarmManager`, `AlarmAudioController`, `ScheduleWindowCalculator`)** | Android SDK (API 26–36) | Multi-alarm `END` audio stop & retroactive mid-window arming | No new libraries needed. `ScheduleReceiver` already injects `AlarmAudioController`, `AlarmRepository`, `ScheduleWindowCalculator`, and `LocationServiceController`. |

### Development & Testing Tools (Already in `libs.versions.toml`)

| Tool | Version | Purpose | Notes |
|------|---------|---------|-------|
| **JUnit 4** | `4.13.2` | JVM unit tests for dead-reckoning estimator, drift caps, and `ScheduleReceiver` | Test ZUPT clamping, max-duration/max-distance caps, and multi-alarm `END` audio stop deterministically on JVM. |
| **MockK** | `1.14.13` | Mocking `AlarmAudioController`, `AlarmRepository`, and sensor inputs | Already configured in `app/build.gradle.kts`. |
| **Turbine + Coroutines Test** | `1.2.1` / `1.11.0` | Verifying `MonitorStateHolder` dead-reckoning state transitions | Already configured. |

---

## Installation

**No `libs.versions.toml` or `build.gradle.kts` changes are needed.** All v2.0 sensor APIs are part of the standard Android SDK (`compileSdk = 36`, `minSdk = 26`), and all math is pure Kotlin stdlib.

**No `AndroidManifest.xml` permission additions are needed:**
- Do **NOT** add `ACTIVITY_RECOGNITION` (not using step sensors).
- Do **NOT** add `HIGH_SAMPLING_RATE_SENSORS` (sampling at `SENSOR_DELAY_UI` / `SENSOR_DELAY_NORMAL`, far below 200 Hz).
- Do **NOT** add `ACCESS_BACKGROUND_LOCATION` (locked out of scope).

---

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| **`Sensor.TYPE_GAME_ROTATION_VECTOR`** (gyro + accel, no magnetometer) | `Sensor.TYPE_ROTATION_VECTOR` or `FusedOrientationProviderClient` | Use `TYPE_ROTATION_VECTOR` only as a fallback when a device has no gyroscope (`TYPE_GAME_ROTATION_VECTOR == null`), or for outdoor compass headings away from steel/high-voltage rail infrastructure. |
| **Velocity-anchored + `TYPE_LINEAR_ACCELERATION` ZUPT** (Vehicle/Transit DR) | `Sensor.TYPE_STEP_DETECTOR` / Pedestrian Dead Reckoning (PDR) | Use PDR only for walking navigation apps. Commuters on subways, trains, and buses are seated or standing still while moving at 30–80 km/h—step counting fails completely and requires `ACTIVITY_RECOGNITION` on API 29+. |
| **Pure-Kotlin estimator in `domain/location/`** | Third-party math/Kalman libraries (e.g., Apache Commons Math, EJML) | Use a matrix library only for 6-DoF+ full-state EKF/SLAM. A 2D transit dead-reckoning model (speed, heading, ZUPT, synthetic uncertainty growth) needs ~50 lines of Kotlin `sin`/`cos` math with zero APK size bloat. |
| **AOSP `SensorManager` APIs** | Commercial indoor positioning SDKs (Combain, IndoorAtlas) | Never for Cheguei—commercial SDKs require API keys, billing, or network calls, violating Cheguei's 100% free, offline-first constraints. |

---

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| **`Sensor.TYPE_STEP_DETECTOR` / `TYPE_STEP_COUNTER`** | Requires runtime `ACTIVITY_RECOGNITION` permission on Android 10+ (API 29+) and does not measure train/bus motion when the user is seated or standing. | `TYPE_LINEAR_ACCELERATION` (motion/ZUPT) + last known GPS speed. |
| **`SENSOR_DELAY_FASTEST` or >200 Hz sampling** | Triggers `SecurityException` on Android 12+ (API 31+) unless `HIGH_SAMPLING_RATE_SENSORS` is declared, wastes battery, and invites extra Google Play review scrutiny. | `SENSOR_DELAY_UI` (~15–20 Hz) or `SENSOR_DELAY_NORMAL` (~5 Hz) registered **only** while GPS signal is lost. |
| **Primary reliance on `TYPE_MAGNETIC_FIELD` underground** | Subway tunnels, steel rails, and electric traction motors cause severe magnetic anomalies and erratic heading jumps. | `TYPE_GAME_ROTATION_VECTOR` relative heading delta anchored to the last valid GPS bearing. |
| **Unbounded inertial integration ($p = \iint a \, dt^2$)** | Consumer MEMS accelerometers suffer quadratic drift within seconds, causing false alarm triggers far from the destination. | Anchor on last known GPS speed, apply ZUPT on deceleration/stops, grow synthetic `accuracyMeters` with time/distance so `TriggerValidator`'s `accuracy <= radiusMeters / 2f` naturally blocks low-confidence triggers, and enforce hard time/distance caps. |

---

## Stack Patterns by Variant

**If the device has a gyroscope (`TYPE_GAME_ROTATION_VECTOR != null`):**
- Register `TYPE_GAME_ROTATION_VECTOR` + `TYPE_LINEAR_ACCELERATION` at `SENSOR_DELAY_UI` only when `LocationMonitorService` enters weak/lost GPS state.
- Compute relative yaw delta from tunnel-entry orientation and apply it to the last valid GPS bearing.

**If the device lacks a gyroscope (`TYPE_GAME_ROTATION_VECTOR == null`):**
- Fall back to `TYPE_ROTATION_VECTOR` if available, or hold the last valid GPS bearing with higher synthetic uncertainty growth (conservative drift cap).

**If `ScheduleReceiver` receives `END` or `BOOT_COMPLETED` / `TIME_CHANGED` (`SCHED-03`):**
- On `END`: Explicitly call `alarmAudioController.stop()` when disarming an alarm even if other alarms remain active (preventing orphaned audio in multi-alarm scenarios).
- On `BOOT_COMPLETED` / `TIME_CHANGED` / `TIMEZONE_CHANGED`: If `insideWindow && !alarm.isEnabled && !alarm.armedBySchedule`, retroactively arm the alarm (`armBySchedule`) and attempt `tryStartMonitoringFromSchedule()` (falling back to tap-to-start notification on Android 14+).

---

## Version Compatibility

| Component | Compatibility (API 26–36) | Notes |
|-----------|---------------------------|-------|
| `Sensor.TYPE_GAME_ROTATION_VECTOR` | API 18–36 | Always check `getDefaultSensor(...) != null`; emulators and ultra-budget phones may omit a gyroscope. |
| `Sensor.TYPE_LINEAR_ACCELERATION` | API 9–36 | Software/virtual sensor; available on virtually all API 26+ devices. Check `!= null` defensively. |
| `SensorManager` sampling rates | API 26–36 | `SENSOR_DELAY_UI` / `SENSOR_DELAY_NORMAL` require no special permissions on Android 12–16 (API 31–36). Note: Android 12+ global sensor privacy toggle mutes sensors cleanly (no crash, just no events). |
| `ScheduleReceiver` (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`) | API 26–36 | Already declared in `AndroidManifest.xml`. Retroactive FGS start from background receiver on Android 14+ (API 34–36) must use existing `tryStartMonitoringFromSchedule()` + tap-to-start notification fallback. |

---

## Sources

- Context7 `/websites/developer_android` — `SensorManager.getRotationMatrixFromVector`, `SensorManager.getOrientation`, `Sensor.TYPE_GAME_ROTATION_VECTOR`, `Sensor.TYPE_LINEAR_ACCELERATION` (MEDIUM confidence, verified)
- Android Developers via WebSearch (`developer.android.com`) — `ACTIVITY_RECOGNITION` requirement for `TYPE_STEP_DETECTOR`/`TYPE_STEP_COUNTER` on API 29+, `HIGH_SAMPLING_RATE_SENSORS` >200 Hz threshold on API 31+ (MEDIUM confidence, verified)
- Mobile Dead-Reckoning & Transit Positioning literature via WebSearch — magnetometer distortion in subway tunnels, ZUPT (Zero-Velocity Update), last-known-speed anchoring, and drift-cap strategies (MEDIUM confidence, verified)

---
*Stack research for: Cheguei v2.0 (LOC-V2-01 & SCHED-03)*  
*Researched: 2026-12-30*
