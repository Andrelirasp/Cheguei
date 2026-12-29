# Phase 3: Adaptive Background Location Engine - Research

**Researched:** 2026-12-29
**Domain:** Android Background Location (`FusedLocationProviderClient`, `ForegroundService`, Adaptive Polling, Signal Validation, Runtime Permissions & OEM Battery Optimization)
**Confidence:** MEDIUM

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Runtime permissions (`ACCESS_FINE_LOCATION`, and `POST_NOTIFICATIONS` on Android 13+) are requested **Just-in-Time** when the user enables or saves an active alarm, preceded by a brief, calm rationale. If denied, the alarm remains saved as disabled (`isEnabled = false`) without breaking the user's flow.
- **D-02:** Friendly OEM battery optimization guidance (`PowerManager.isIgnoringBatteryOptimizations() == false`) is displayed as a discreet banner/card on Home **only when at least one alarm is active** and the user has not dismissed it (`PreferencesDataStore.batteryPromptDismissed`), with a direct button to open system battery settings.
- **D-03:** Tapping the *"Parar"* quick action on the persistent monitoring notification disables all active alarms in Room (`isEnabled = false`), resets `MonitorStateHolder` to `Idle`, and stops `LocationMonitorService` — preserving Room as the single source of truth without "zombie" active switches on Home.
- **D-04:** `TriggerValidator` applies the same quality filters (fix age `<= 15s` via `elapsedRealtimeNanos`, `accuracy <= 100f` and `<= radiusMeters / 2`, impossible speed rejection) to both `ENTER` and `EXIT` modes, requiring **2 consecutive valid hits** (`distance <= radiusMeters` for `ENTER`, `distance > radiusMeters` for `EXIT`) before confirming a trigger.
- **D-05:** When `TriggerValidator` confirms a trigger in Phase 3 (before Phase 4 adds `AlarmTriggerActivity` + audio), `LocationMonitorService` updates `MonitorStateHolder` to `MonitorState.Triggered` and posts a temporary arrival notification so the full background engine and Home state transitions can be tested end-to-end.

### the agent's Discretion
- Exact notification channel IDs, action button copy (*"Parar monitoramento"*), and system intent fallback (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with fallback to `ACTION_APPLICATION_DETAILS_SETTINGS` if unsupported by OEM).
- Exact >30s weak-signal timer threshold (`WEAK_SIGNAL_THRESHOLD_MS = 30_000L`) and distance-to-edge calculation using `GeoUtils.distanceMeters()`.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within Phase 3 scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| LOC-01 | Enabling an alarm starts `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) using `FusedLocationProviderClient` (never `GeofencingClient` or `ACCESS_BACKGROUND_LOCATION`). | Manifest `<service android:foregroundServiceType="location" />`, `ServiceCompat.startForeground` with `FOREGROUND_SERVICE_TYPE_LOCATION`, `@AndroidEntryPoint` on `Service`, `FusedLocationProviderClient` + `LocationCallback` + `Looper.getMainLooper()`, and `LocationServiceController` called from foreground UI actions (`HomeViewModel` / `AlarmEditorViewModel`). |
| LOC-02 | Service applies adaptive `PollingPolicy` based on distance to the perimeter edge (>5 km: `BALANCED_POWER_ACCURACY` 30–60s; 1–5 km: `HIGH_ACCURACY` 10–15s; <1 km: `HIGH_ACCURACY` 2–3s). | Pure Kotlin `PollingPolicy` computing `PollingTier` (`FAR`, `MEDIUM`, `NEAR`) from distance to perimeter edge (`GeoUtils.distanceMeters`) with hysteresis and re-registration of `LocationRequest.Builder` only when tier changes. |
| LOC-03 | `TriggerValidator` filters invalid fixes (age >15s via `elapsedRealtimeNanos`, `accuracy > 100f` or `> radiusMeters / 2`, impossible speed) and requires 2 consecutive valid hits before triggering. | Pure Kotlin `TriggerValidator` with injected monotonic clock (`elapsedRealtimeNanos`), per-alarm consecutive hit tracking (`ENTER`: `distance <= radiusMeters`, `EXIT`: `distance > radiusMeters`), and speed check (`<= 50f` m/s) against last accepted fix. |
| LOC-04 | User sees a reassuring persistent notification (*"Monitorando • Faltam X km para [Destino]"*) with a quick action to stop monitoring. | Low-importance notification channel updated on distance/nearest-alarm changes, with `"Parar monitoramento"` `PendingIntent` (`FLAG_IMMUTABLE`) that disables all alarms in Room, resets `MonitorStateHolder`, and stops `LocationMonitorService`. |
| LOC-05 | User is guided through runtime permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`) and receives friendly OEM battery optimization guidance when `PowerManager.isIgnoringBatteryOptimizations()` is `false`. | Just-in-Time permission flow in Compose (`rememberLauncherForActivityResult` + rationale dialog, fallback to `isEnabled = false`), plus discreet Home banner gated by active alarms + `!isIgnoringBatteryOptimizations()` + `!batteryPromptDismissed`. |
</phase_requirements>

## Project Constraints (from GEMINI.md)

Extracted from `GEMINI.md` and `.agents/skills/cheguei-guardrails/SKILL.md`:
- **Location Architecture (Locked):** Must use `FusedLocationProviderClient` inside `ForegroundService` + `StateFlow` (`MonitorStateHolder`) — **NEVER** `GeofencingClient` and **NEVER** `LocalBroadcastManager`.
- **Permissions (MVP Locked):** `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` only — **NO** `ACCESS_BACKGROUND_LOCATION`.
- **Foreground Service Start Rule:** Start `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) only from foreground UI actions, and call `ServiceCompat.startForeground(...)` within 5 seconds.
- **Trigger Validation:** Check monotonic freshness via `location.elapsedRealtimeNanos`, enforce `accuracy <= 100f && accuracy <= radiusMeters / 2f`, and require **2 consecutive valid hits** before triggering.
- **Toolchain (AGP 9.1.1):** Do **NOT** apply `org.jetbrains.kotlin.android` or `kapt`; use AGP built-in Kotlin (`2.2.10`) and KSP (`2.3.16`).
- **UI Stack:** Jetpack Compose + Material 3 Dark Mode.
- **Build Gate:** After editing `.kt` files, run `./gradlew compileDebugKotlin` (and `./gradlew testDebugUnitTest`).

## Summary

Phase 3 implements the background monitoring engine that turns saved `LocationAlarm` records into active, battery-aware arrival/exit tracking. All foundation pieces (`MonitorStateHolder`, `MonitorState`, `AlarmRepository`, `PreferencesDataStore`, and `GeoUtils.distanceMeters`) are already implemented and tested in Phases 1–2. Two dependencies must be added to `gradle/libs.versions.toml` and `app/build.gradle.kts` because they are not yet declared: `com.google.android.gms:play-services-location:21.4.0` and `org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0`.

The core architectural pattern is a clean separation between Android framework plumbing (`LocationMonitorService` annotated with `@AndroidEntryPoint`, managing `FusedLocationProviderClient`, `ServiceCompat.startForeground`, `NotificationManager`, and a `SupervisorJob` coroutine scope) and pure Kotlin domain logic (`PollingPolicy` and `TriggerValidator`). Keeping `PollingPolicy` and `TriggerValidator` free of Android `Context` or `FusedLocationProviderClient` dependencies allows deterministic, millisecond-fast JVM unit testing with JUnit4 + MockK.

**Primary recommendation:** Extract `PollingPolicy` and `TriggerValidator` as pure Kotlin classes injected into `LocationMonitorService`, and coordinate service start/stop from foreground UI actions (`HomeViewModel` and `AlarmEditorViewModel`) via a `@Singleton LocationServiceController` so `ForegroundServiceStartNotAllowedException` is never triggered from background states.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `LocationMonitorService` (`FusedLocationProviderClient`, `startForeground`, `NotificationManager`) | Android Service (`service/`) | Hilt `SingletonComponent` | Owns OS-bound location callbacks, foreground notification lifecycle, and `START_STICKY` recovery. |
| `PollingPolicy` (distance-to-edge tiering & hysteresis) | Domain / Pure Kotlin (`domain/location/` or `service/`) | — | Pure deterministic calculation; unit-tested on JVM without Android framework dependencies. |
| `TriggerValidator` (age, accuracy, speed, 2-hit counter) | Domain / Pure Kotlin (`domain/location/` or `service/`) | — | Pure stateful filter per `alarmId`; unit-tested with injected monotonic clock. |
| `MonitorStateHolder` (`StateFlow<MonitorState>`) | Shared Singleton (`service/`) | UI (`HomeViewModel`) | Single in-process reactive bridge between `LocationMonitorService` and Compose UI (replaces `LocalBroadcastManager`). |
| `AlarmRepository` / `AlarmDao` (`location_alarms` Room table) | Data (`data/`) | Service + ViewModel | Single source of truth for `isEnabled` state, including `"Parar"` notification action and trigger completion. |
| Just-in-Time Permissions & OEM Battery Banner | UI (`ui/home/`, `ui/editor/`) | `PreferencesDataStore` | Compose `ActivityResultContracts` require `ComponentActivity` context; denial gracefully keeps `isEnabled = false`. |

## Standard Stack

### Core (Existing + New for Phase 3)

| Library | Version | Status in Repo | Purpose | Provenance |
|---------|---------|----------------|---------|------------|
| `com.google.android.gms:play-services-location` | `21.4.0` | **Must add** | `FusedLocationProviderClient`, `LocationRequest.Builder`, `Priority`, `LocationCallback` | `[CITED: developers.google.com/android/guides/releases]` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-play-services` | `1.11.0` | **Must add** | `Task<T>.await()` for `fusedLocationClient.lastLocation` | `[CITED: github.com/kotlin/kotlinx.coroutines]` |
| `androidx.core:core-ktx` | `1.18.0` | Already present | `ServiceCompat.startForeground`, `NotificationCompat`, `ContextCompat` | `[VERIFIED: gradle/libs.versions.toml:5,20]` |
| `com.google.dagger:hilt-android` | `2.61` | Already present | `@AndroidEntryPoint` on `LocationMonitorService` (`ServiceComponent`) | `[VERIFIED: gradle/libs.versions.toml:8,35]` |
| `androidx.room:room-ktx` | `2.8.5` | Already present | `AlarmDao` / `AlarmRepository` reactive `Flow<List<LocationAlarm>>` | `[VERIFIED: gradle/libs.versions.toml:10,40]` |
| `androidx.datastore:datastore-preferences` | `1.3.0` | Already present | `PreferencesDataStore.batteryPromptDismissed` | `[VERIFIED: gradle/libs.versions.toml:11,43]` |

### Installation Additions

Add to `gradle/libs.versions.toml`:
```toml
[versions]
playServicesLocation = "21.4.0"

[libraries]
play-services-location = { group = "com.google.android.gms", name = "play-services-location", version.ref = "playServicesLocation" }
kotlinx-coroutines-play-services = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-play-services", version.ref = "coroutines" }
```

Add to `app/build.gradle.kts` (`dependencies`):
```kotlin
implementation(libs.play.services.location)
implementation(libs.kotlinx.coroutines.play.services)
```

### Alternatives Considered

| Recommended | Alternative | Why Not |
|-------------|-------------|---------|
| `FusedLocationProviderClient` in `ForegroundService` | `GeofencingClient` | Locked constraint: `GeofencingClient` suffers 2–5 min Doze/OEM batching delays. |
| `@Singleton MonitorStateHolder` (`StateFlow`) | `LocalBroadcastManager` | Locked constraint: `LocalBroadcastManager` is deprecated. |
| `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` -> `ACTION_APPLICATION_DETAILS_SETTINGS` | `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` requires `<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />` in `AndroidManifest.xml` and triggers Google Play Store policy review; opening `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` (with fallback to `ACTION_APPLICATION_DETAILS_SETTINGS`) requires no extra manifest permission. *(See Open Questions / Pitfalls if direct dialog is preferred.)* |

## Package Legitimacy Audit

Phase 3 adds two Maven dependencies (`com.google.android.gms:play-services-location:21.4.0` from Google Maven and `org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0` from Maven Central). Neither is an npm/PyPI/crates package, so `gsd-tools query package-legitimacy check` is not applicable. Both are first-party Google/JetBrains libraries verified via official release notes / Context7 (`[CITED: developers.google.com/android/guides/releases]`, `[CITED: github.com/kotlin/kotlinx.coroutines]`).

## Architecture Patterns

### System Architecture Diagram

```
  [HomeScreen / AlarmEditorSheet] (Foreground UI)
       │  (1) Check ACCESS_FINE_LOCATION + POST_NOTIFICATIONS (JIT)
       │  (2) Save/Toggle alarm in AlarmRepository (Room)
       │  (3) LocationServiceController.syncMonitoring(hasActiveAlarms)
       ▼
  [LocationMonitorService] (@AndroidEntryPoint, foregroundServiceType="location", START_STICKY)
       │  ├─► ServiceCompat.startForeground(ID, persistentNotification, FOREGROUND_SERVICE_TYPE_LOCATION)
       │  ├─► Observe AlarmRepository.observeAlarms() (filter isEnabled == true)
       │  │     └─► If empty: reset MonitorStateHolder, stopForeground, stopSelf()
       │  ├─► FusedLocationProviderClient.requestLocationUpdates(LocationRequest, callback, Looper.getMainLooper())
       │  │     │
       │  │     ▼ (onLocationResult)
       │  ├─► [TriggerValidator] (age <= 15s, acc <= 100f & <= radius/2, speed <= 50 m/s, 2 hits)
       │  │     ├─► Invalid fix ──► ignore (let 30s weak-signal timer track staleness)
       │  │     ├─► Valid, <2 hits ──► update MonitorStateHolder(Monitoring) + notification
       │  │     └─► Confirmed (2 hits) ──► disable alarm in Room, update MonitorStateHolder(Triggered),
       │  │                               post Phase 3 arrival notification
       │  ├─► [PollingPolicy] (distance to edge -> FAR / MEDIUM / NEAR + hysteresis)
       │  │     └─► Tier changed? ──► re-register FusedLocationProviderClient with new LocationRequest
       │  └─► [Weak-Signal Ticker] (every 5s: nowElapsedMs - lastValidFixMs > 30_000L)
       │        └─► Update MonitorState.Monitoring(..., isWeakSignal = true)
       │
       ▼ (StateFlow<MonitorState>)
  [MonitorStateHolder] (@Singleton) ──► [HomeViewModel] ──► [HomeScreen / ActiveMonitorCard]
```

### Existing Repo Contracts (Verified)

- `MonitorState` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt:3-18]`):
  ```kotlin
  sealed interface MonitorState {
      data object Idle : MonitorState

      data class Monitoring(
          val nearestAlarmId: Long,
          val nearestAlarmLabel: String,
          val activeAlarmsCount: Int,
          val remainingMeters: Float,
          val isWeakSignal: Boolean = false,
      ) : MonitorState

      data class Triggered(
          val alarmId: Long,
          val label: String,
      ) : MonitorState
  }
  ```
- `MonitorStateHolder` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/service/MonitorStateHolder.kt:10-21]`):
  Exposes `val state: StateFlow<MonitorState>`, `fun update(newState: MonitorState)`, `fun reset()`.
- `AlarmRepository` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt:6-16]`):
  Provides `observeAlarms()`, `getById(id)`, `upsert(alarm)`, `setEnabled(id, enabled)`, `deleteById(id)`. Note: Adding `suspend fun disableAll()` (or `UPDATE location_alarms SET is_enabled = 0 WHERE is_enabled = 1` in `AlarmDao`) makes the *"Parar"* notification action atomic.
- `PreferencesDataStore` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt:21-43]`):
  Already has `val batteryPromptDismissed: Flow<Boolean>` and `suspend fun setBatteryPromptDismissed(dismissed: Boolean)`.
- `GeoUtils.distanceMeters` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt:15-34]`):
  Returns `Float` distance in meters between `(lat1, lng1)` and `(lat2, lng2)`.

### Pattern 1: ForegroundService & Hilt Lifecycle
**What:** `LocationMonitorService` extends `Service()`, is annotated `@AndroidEntryPoint`, and uses an explicit `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` cancelled in `onDestroy()`.
**When to use:** Always for `LocationMonitorService`.
**Critical rules:**
1. Declare in `AndroidManifest.xml`:
   ```xml
   <service
       android:name=".service.LocationMonitorService"
       android:exported="false"
       android:foregroundServiceType="location" />
   ```
2. Call `ServiceCompat.startForeground(this, NOTIFICATION_ID_MONITORING, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)` **synchronously** at the top of `onStartCommand()` (within 5 seconds of `startForegroundService()`).
3. Guard `startForeground` / `requestLocationUpdates` with `ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED`; if missing (e.g., user revoked permission in OS settings while app was dead and `START_STICKY` restarted service), reset `MonitorStateHolder`, disable alarms or stop cleanly via `stopSelf()`.
4. Handle `intent?.action == ACTION_STOP_MONITORING` (from notification *"Parar"* button): disable all active alarms in Room, call `monitorStateHolder.reset()`, call `ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)`, and `stopSelf()`.

### Pattern 2: Adaptive `PollingPolicy` with Hysteresis
**What:** Maps distance-to-perimeter-edge (`Float` meters) to one of three tiers:
- `FAR` (`> 5_000f` m): `Priority.PRIORITY_BALANCED_POWER_ACCURACY`, interval `45_000L` ms, minUpdateInterval `30_000L` ms
- `MEDIUM` (`1_000f..5_000f` m): `Priority.PRIORITY_HIGH_ACCURACY`, interval `12_000L` ms, minUpdateInterval `10_000L` ms
- `NEAR` (`< 1_000f` m): `Priority.PRIORITY_HIGH_ACCURACY`, interval `2_500L` ms, minUpdateInterval `2_000L` ms

**Hysteresis:** To prevent rapid re-registration when hovering near 5,000 m or 1,000 m, apply a hysteresis margin (e.g., `200f` m) when moving *up* to a less-frequent tier (e.g., `NEAR -> MEDIUM` only when distance `> 1_200f`, `MEDIUM -> FAR` only when distance `> 5_200f`). Only call `removeLocationUpdates` + `requestLocationUpdates` when `newTier != currentTier`.
**Distance-to-edge calculation:**
- For `TriggerMode.ENTER`: `(centerDistanceMeters - alarm.radiusMeters).coerceAtLeast(0f)`
- For `TriggerMode.EXIT`: `(alarm.radiusMeters - centerDistanceMeters).coerceAtLeast(0f)`
- Across multiple active alarms, select the minimum distance-to-edge to drive `PollingPolicy` and `MonitorState.Monitoring.nearestAlarmId` / `remainingMeters`.

### Pattern 3: `TriggerValidator` (Pure Kotlin, Per-Alarm State)
**What:** Validates each incoming `Location` fix for each active `LocationAlarm`:
1. **Freshness:** `val ageNanos = nowElapsedRealtimeNanos() - location.elapsedRealtimeNanos`. Reject if `ageNanos < 0L` or `ageNanos > 15_000_000_000L` (15s).
2. **Accuracy:** Reject if `!location.hasAccuracy()` or `location.accuracy <= 0f` or `location.accuracy > 100f` or `location.accuracy > alarm.radiusMeters / 2f`.
3. **Impossible Speed:** Compare `(location.latitude, location.longitude, location.elapsedRealtimeNanos)` against the last accepted fix `(lat, lng, elapsedNanos)`. If `dtSeconds > 0` and `GeoUtils.distanceMeters(...) / dtSeconds > 50f` (180 km/h), reject as GPS teleportation/jump.
4. **Condition & 2-Hit Confirmation:**
   - `TriggerMode.ENTER`: `isInsideCondition = distanceMeters <= alarm.radiusMeters`
   - `TriggerMode.EXIT`: `isInsideCondition = distanceMeters > alarm.radiusMeters`
   - If `isInsideCondition`, increment `consecutiveHits[alarm.id]`; if `>= 2`, return `Triggered` and clear counter. If not in condition, reset `consecutiveHits[alarm.id] = 0`.

### Pattern 4: Just-in-Time Permissions & OEM Battery Banner
**What:**
- **Permissions (`LOC-05`, D-01):** Before enabling an alarm (`HomeViewModel.onToggleAlarm(..., true)`) or saving an enabled alarm (`AlarmEditorViewModel.onSaveClick`), check `ACCESS_FINE_LOCATION` and (on API 33+) `POST_NOTIFICATIONS`. If missing, show a calm Material 3 rationale `AlertDialog` explaining why location & notification permissions are needed, then launch `rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions())`. If `ACCESS_FINE_LOCATION` is denied, save/keep `isEnabled = false` without crashing or blocking the user. (Note: `POST_NOTIFICATIONS` denial on API 33+ should not prevent saving/enabling if user only declined notifications, or can be handled gracefully — `LocationMonitorService` still runs as a foreground service, though the notification won't be visible in the shade; D-01 says if runtime permissions are denied, save `isEnabled = false` cleanly.)
- **OEM Battery Banner (`LOC-05`, D-02):** On `HomeScreen`, show a discreet `Surface` banner above the alarm list when `alarms.any { it.isEnabled } && !isIgnoringBatteryOptimizations && !batteryPromptDismissed`. Include a *"Configurar"* button that opens `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` (with fallback to `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`) and a *"Dispensar"* action that calls `preferencesDataStore.setBatteryPromptDismissed(true)`.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Location provider fusion (GPS + Wi-Fi + Cell) | Raw `LocationManager` provider switching | `FusedLocationProviderClient` (`21.4.0`) | Handles sensor fusion, power batching, and OEM quirks automatically. |
| Geographic distance | Custom lat/lng math | `GeoUtils.distanceMeters()` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt:15-34]`) | Already implemented and unit-tested in Phase 2. |
| Service-to-UI state sync | `BroadcastReceiver` / `LocalBroadcastManager` | `MonitorStateHolder` (`StateFlow<MonitorState>`) | Locked guardrail; zero lifecycle leaks. |
| Foreground type compat | Manual `Build.VERSION.SDK_INT` branching for `startForeground` | `ServiceCompat.startForeground(...)` | Handles API 26–36 `FOREGROUND_SERVICE_TYPE_LOCATION` cleanly. |

## Common Pitfalls

### Pitfall 1: `ForegroundServiceStartNotAllowedException` on Android 12+
**What goes wrong:** Starting `LocationMonitorService` from a background `WorkManager`, `BroadcastReceiver`, or delayed coroutine after the user leaves the app throws `ForegroundServiceStartNotAllowedException`.
**How to avoid:** Only call `ContextCompat.startForegroundService()` from foreground UI interactions (toggling an alarm on `HomeScreen` or saving an enabled alarm in `AlarmEditorSheet`). Never start the service from `Application.onCreate()` or background flows.

### Pitfall 2: `SecurityException` on `startForeground` with `FOREGROUND_SERVICE_TYPE_LOCATION`
**What goes wrong:** Calling `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)` when `ACCESS_FINE_LOCATION` is not granted throws `SecurityException` on Android 14+ (API 34+).
**How to avoid:** Always verify `ACCESS_FINE_LOCATION` is granted *before* calling `startForegroundService`, and double-check inside `LocationMonitorService.onStartCommand()` before `ServiceCompat.startForeground()` (stop self if revoked).

### Pitfall 3: `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` Missing Permission / Play Policy
**What goes wrong:** Launching `Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` without `<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />` in `AndroidManifest.xml` fails silently or throws `SecurityException` on some devices, and adding that permission triggers Google Play policy review.
**How to avoid:** Use `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` with fallback to `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` (no extra manifest permission needed), OR if `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is used, declare `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` and justify core background safety/alarm functionality.

### Pitfall 4: `Wall Clock` vs `Monotonic Clock` in Fix Age
**What goes wrong:** Comparing `location.time` (UTC wall clock) against `System.currentTimeMillis()` breaks when network time syncs or timezones/NTP drift occur.
**How to avoid:** Always use `(SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos)` as required by `LOC-03`.

### Pitfall 5: Re-registering `FusedLocationProviderClient` on Every Fix
**What goes wrong:** Calling `requestLocationUpdates` on every `onLocationResult` drains battery and resets the GPS warm-up cycle.
**How to avoid:** Store `currentPollingTier: PollingTier?` and only call `removeLocationUpdates` + `requestLocationUpdates` when `newTier != currentPollingTier`.

## Code Examples

### Adaptive `LocationRequest.Builder` & `FusedLocationProviderClient`
```kotlin
// Source: Play Services Location 21.4.0 (Context7 / Google Developers)
val request = LocationRequest.Builder(tier.priority, tier.intervalMillis)
    .setMinUpdateIntervalMillis(tier.minIntervalMillis)
    .build()

fusedLocationClient.requestLocationUpdates(
    request,
    locationCallback,
    Looper.getMainLooper(),
)
```

### `ServiceCompat.startForeground` + `START_STICKY`
```kotlin
// Source: Android Developers (ServiceCompat)
ServiceCompat.startForeground(
    this,
    NOTIFICATION_ID_MONITORING,
    notification,
    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
)
```

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` is preferred over `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to avoid adding `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to `AndroidManifest.xml` (per locked permission list). | Standard Stack / Pitfall 3 | Low — `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` can be used instead if `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` is explicitly added to `AndroidManifest.xml`. |
| A2 | Hysteresis margin of `200f` meters and impossible speed threshold of `50f` m/s (180 km/h) are appropriate defaults for urban rail/bus commuters. | Architecture Patterns | Low — both are isolated constants in `PollingPolicy` and `TriggerValidator`. |

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| OpenJDK | Gradle / Kotlin compilation | ✓ | 17.0.21.1 | — |
| Gradle Wrapper | Build & unit tests | ✓ | 9.3.1 | — |
| Android Emulator / Physical Device | Manual foreground service & notification verification | Not checked | — | Unit tests (`testDebugUnitTest`) + Phase 4 `MockRouteSimulator` |

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + MockK `1.14.13` + Turbine `1.2.1` + `kotlinx-coroutines-test` `1.11.0` |
| Config file | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| Quick run command | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.*" --tests "dev.carloslira.cheguei.domain.location.*"` |
| Full suite command | `./gradlew testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| LOC-01 | `LocationServiceController` syncs service start/stop on alarm enable/disable | unit | `./gradlew testDebugUnitTest --tests "*HomeViewModelTest"` | ✅ Update existing / ❌ Wave 0 |
| LOC-02 | `PollingPolicy` tier selection (>5km, 1–5km, <1km) & hysteresis | unit | `./gradlew testDebugUnitTest --tests "*PollingPolicyTest"` | ❌ Wave 0 |
| LOC-03 | `TriggerValidator` age (>15s), accuracy (>100f / >r/2), speed (>50 m/s), 2-hit `ENTER`/`EXIT` | unit | `./gradlew testDebugUnitTest --tests "*TriggerValidatorTest"` | ❌ Wave 0 |
| LOC-04 | Notification text formatting & stop action disables Room + resets `MonitorStateHolder` | unit | `./gradlew testDebugUnitTest --tests "*MonitorStateHolderTest"` | ✅ / ❌ Wave 0 |
| LOC-05 | Permission denial keeps `isEnabled = false`; battery banner visibility logic | unit | `./gradlew testDebugUnitTest --tests "*HomeViewModelTest"` | ✅ Update existing |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin` and targeted unit test class
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** Full `./gradlew testDebugUnitTest` green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` — covers `LOC-02`
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt` — covers `LOC-03`

## Security Domain

`security_enforcement` is `true` in `.planning/config.json`.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline-first local app with no user accounts |
| V3 Session Management | no | No sessions |
| V4 Access Control | yes | `LocationMonitorService` declared `android:exported="false"` in `AndroidManifest.xml`; `PendingIntent.FLAG_IMMUTABLE` on all notification intents |
| V5 Input Validation | yes | `TriggerValidator` rejects negative/stale `elapsedRealtimeNanos`, invalid accuracy, and impossible GPS speeds |
| V6 Cryptography | no | No sensitive payloads encrypted or transmitted |

### Known Threat Patterns for Android Location Service
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Exported `Service` hijacking | Elevation of Privilege | Set `android:exported="false"` on `<service>` |
| Mutable `PendingIntent` hijacking | Tampering | Always pass `PendingIntent.FLAG_IMMUTABLE` |
| Spoofed / stale GPS jumps | Integrity | `TriggerValidator` monotonic `elapsedRealtimeNanos` + speed + 2-hit checks |

## Sources

### Primary (MEDIUM confidence)
- Context7 `/websites/dagger_dev_hilt` — `@AndroidEntryPoint` on `Service`, `ServiceComponent`
- Context7 `/kotlin/kotlinx.coroutines` — `kotlinx-coroutines-play-services` `Task.await()`
- `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `MonitorStateHolder.kt`, `MonitorState.kt`, `PreferencesDataStore.kt`, `GeoUtils.kt`, `HomeViewModel.kt`, `AlarmEditorViewModel.kt` (direct file reads)

### Secondary (LOW–MEDIUM confidence)
- Google Play Services Release Notes via WebSearch — `com.google.android.gms:play-services-location:21.4.0`
- Android Developers via WebSearch — `ServiceCompat.startForeground`, `LocationRequest.Builder`, `PowerManager.isIgnoringBatteryOptimizations`

## Metadata

**Confidence breakdown:**
- Standard stack: MEDIUM — `play-services-location:21.4.0` and `kotlinx-coroutines-play-services:1.11.0` verified via release notes & Context7.
- Architecture: MEDIUM — All integration points verified against existing Phase 1–2 code.
- Pitfalls: MEDIUM — Android 12+/14+ foreground service and battery optimization intent rules verified.

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days)
