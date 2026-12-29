# Architecture Research

**Domain:** Offline-first Android location-based alarm app (Kotlin, Jetpack Compose, ForegroundService, Room, Hilt, MapLibre, Lock-Screen Alarm)
**Researched:** 2026-12-29
**Confidence:** MEDIUM (verified against Context7 library docs for MapLibre Native & Hilt, plus official Android 14/15 foreground service & full-screen intent documentation)

## Standard Architecture

### System Overview

```
┌───────────────────────────────────────────────────────────────────────────┐
│                                 UI LAYER                                  │
│  ┌──────────────────────┐  ┌──────────────────────┐  ┌─────────────────┐  │
│  │      HomeScreen      │  │   AlarmEditorSheet   │  │  AlarmTrigger   │  │
│  │  (Active Card, List) │  │ (ModalBottomSheet +  │  │    Activity     │  │
│  │                      │  │  MapLibre AndroidView│  │  (Lock Screen,  │  │
│  └──────────┬───────────┘  └──────────┬───────────┘  │ SlideToDismiss) │  │
│             │                         │              └────────┬────────┘  │
│             └────────────┬────────────┘                       │           │
│                          ▼                                    │           │
│               ┌─────────────────────┐                         │           │
│               │    HomeViewModel    │                         │           │
│               │   (@HiltViewModel)  │                         │           │
│               └──────────┬──────────┘                         │           │
├──────────────────────────┼────────────────────────────────────┼───────────┤
│                          │      DOMAIN & STATE BRIDGE         │           │
│                          ▼                                    ▼           │
│  ┌────────────────────────────────────┐    ┌───────────────────────────┐  │
│  │         MonitorStateHolder         │    │   AlarmAudioController    │  │
│  │  (@Singleton StateFlow<MonitorState>)   │ (USAGE_ALARM + Vibrator)  │  │
│  └──────────────────▲─────────────────┘    └──────────────▲────────────┘  │
│                     │                                     │               │
│  ┌──────────────────┴─────────────────┐                   │               │
│  │   PollingPolicy & TriggerValidator │                   │               │
│  │   GeoRadiusCalculator (Haversine + │                   │               │
│  │   64-vertex spherical GeoJSON)     │                   │               │
│  └──────────────────▲─────────────────┘                   │               │
├─────────────────────┼─────────────────────────────────────┼───────────────┤
│                     │       PLATFORM & DATA LAYER         │               │
│  ┌──────────────────┴─────────────────┐    ┌──────────────┴────────────┐  │
│  │       LocationMonitorService       │    │   FullScreenIntent +      │  │
│  │   (@AndroidEntryPoint, location    │───▶│   NotificationManager     │  │
│  │    ForegroundService + FusedClient)│    │   (IMPORTANCE_HIGH)       │  │
│  └──────────────────┬─────────────────┘    └───────────────────────────┘  │
│                     │                                                     │
│                     ▼                                                     │
│  ┌────────────────────────────────────┐    ┌───────────────────────────┐  │
│  │          AlarmRepository           │    │     Android Geocoder      │  │
│  │   (Room AlarmDao + DataStore)      │    │   & OpenFreeMap Tiles     │  │
│  └────────────────────────────────────┘    └───────────────────────────┘  │
└───────────────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Responsibility | Typical Implementation |
|-----------|----------------|------------------------|
| `ChegueiApp` | App initialization & Hilt root | `@HiltAndroidApp`; calls `MapLibre.getInstance(this)` once in `onCreate()` |
| `AlarmRepository` | Single source of truth for saved alarms & active alarm ID | `@Singleton` wrapping Room `AlarmDao` (`Flow<List<AlarmEntity>>`) and DataStore Preferences |
| `MonitorStateHolder` | Reactive in-memory bridge between `LocationMonitorService` and UI | `@Singleton` holding `MutableStateFlow<MonitorState>` exposed as `StateFlow<MonitorState>` |
| `LocationMonitorService` | Background GPS monitoring & persistent notification | `@AndroidEntryPoint` `Service` (`foregroundServiceType="location"`, `START_STICKY`) driving `FusedLocationProviderClient` |
| `PollingPolicy` | Battery-adaptive `LocationRequest` tier selection | Pure Kotlin object/class mapping remaining distance (`>5km`, `1-5km`, `<1km`) to `Priority` & intervals |
| `TriggerValidator` | False-trigger prevention via accuracy & hysteresis | Pure Kotlin stateful/immutable evaluator checking `accuracy <= 100f && accuracy <= radius/2` + 2 consecutive hits |
| `GeoRadiusCalculator` | Haversine distance & 64-vertex spherical polygon generator | Pure Kotlin math utility using Earth radius (`6,371,000 m`) for `GeoJsonSource` polygons |
| `HomeViewModel` | UI state aggregation & user intent dispatch | `@HiltViewModel` combining `AlarmRepository.alarms` + `MonitorStateHolder.state`; starts/stops `LocationMonitorService` |
| `AlarmEditorSheet` | Create/edit alarm modal with embedded MapLibre map | Material 3 `ModalBottomSheet` hosting `MapLibreEditorView`, radius slider, mode chips, and `Geocoder` lookup |
| `AlarmTriggerActivity` | Lock-screen alarm UI & `SlideToDismiss` | Dedicated `Activity` (`showWhenLocked`, `turnScreenOn`, `FLAG_KEEP_SCREEN_ON`) launched via `FullScreenIntent` |
| `AlarmAudioController` | Gradual alarm sound & rhythmic vibration | `@Singleton` or `@ActivityScoped` controller using `AudioAttributes.USAGE_ALARM`, `MediaPlayer` volume ramp, `VibratorManager` |

## Recommended Project Structure

A single `:app` Gradle module with a **feature-and-layer hybrid package layout** provides clean separation of concerns without multi-module build overhead for a focused 4-phase project:

```
app/src/main/java/com/cheguei/
├── ChegueiApp.kt                       # @HiltAndroidApp + MapLibre.getInstance(this)
├── MainActivity.kt                     # Single-activity Compose host + permission/battery checks
├── di/
│   ├── DatabaseModule.kt               # Room database, AlarmDao, DataStore
│   ├── LocationModule.kt               # FusedLocationProviderClient, Geocoder
│   └── AppModule.kt                    # Coroutine scopes, Dispatchers, Audio/Vibrator services
├── data/
│   ├── local/
│   │   ├── ChegueiDatabase.kt          # RoomDatabase (version = 1)
│   │   ├── AlarmEntity.kt              # @Entity(tableName = "location_alarms")
│   │   ├── AlarmDao.kt                 # Flow queries, insert, update, delete, active toggle
│   │   └── PreferencesDataStore.kt     # Active alarm ID, battery onboarding dismissed flag
│   └── repository/
│       ├── AlarmRepository.kt          # Interface for testability
│       └── AlarmRepositoryImpl.kt      # Coordinates Room + DataStore
├── domain/
│   ├── model/
│   │   ├── LocationAlarm.kt            # Domain model (id, label, address, lat, lng, radiusMeters, triggerMode, ...)
│   │   ├── TriggerMode.kt              # enum class TriggerMode { ENTER, EXIT }
│   │   └── MonitorState.kt             # Sealed interface: Idle, Monitoring, WeakSignal, Triggered
│   ├── geo/
│   │   └── GeoRadiusCalculator.kt      # Haversine distance + 64-vertex spherical GeoJSON Polygon builder
│   └── engine/
│       ├── PollingPolicy.kt            # Distance -> LocationRequest tier (>5km, 1-5km, <1km)
│       └── TriggerValidator.kt         # Accuracy gate + 2-consecutive-hit hysteresis
├── service/
│   ├── LocationMonitorService.kt       # @AndroidEntryPoint foregroundServiceType="location"
│   ├── MonitorStateHolder.kt           # @Singleton MutableStateFlow<MonitorState>
│   ├── MonitorNotificationFactory.kt   # Ongoing monitoring notification + High-importance Alarm FSI
│   └── MockRouteSimulator.kt           # BuildConfig.DEBUG-only coordinate injector
├── alarm/
│   ├── AlarmTriggerActivity.kt         # Lock-screen Activity (showWhenLocked, turnScreenOn)
│   ├── AlarmAudioController.kt         # USAGE_ALARM MediaPlayer fade-in (0.1f -> 1.0f) + VibratorManager
│   └── SlideToDismiss.kt               # Compose drag-to-dismiss gesture component
└── ui/
    ├── theme/
    │   ├── Color.kt                    # Material 3 Dark Mode tokens
    │   ├── Type.kt
    │   └── Theme.kt
    ├── home/
    │   ├── HomeScreen.kt               # ActiveMonitorCard + SavedAlarmsList + FAB
    │   ├── HomeViewModel.kt            # @HiltViewModel
    │   ├── HomeUiState.kt
    │   └── BatteryOptimizationCard.kt  # PowerManager.isIgnoringBatteryOptimizations() prompt
    └── editor/
        ├── AlarmEditorSheet.kt         # ModalBottomSheet (slider, mode, switches, save/delete)
        ├── MapLibreEditorView.kt       # AndroidView + LifecycleEventObserver + touch intercept + 64-pt GeoJSON
        └── GeocoderHelper.kt           # Suspend reverse-geocoding wrapper (API 33+ listener & legacy fallback)
```

### Structure Rationale

- **`domain/geo/` & `domain/engine/`:** Pure Kotlin with zero Android framework dependencies (`Location` values passed as `Double` lat/lng + `Float` accuracy). This makes `GeoRadiusCalculator`, `PollingPolicy`, and `TriggerValidator` 100% unit-testable on the JVM without Robolectric.
- **`service/MonitorStateHolder.kt`:** Isolating the shared `StateFlow` in a `@Singleton` class prevents `HomeViewModel` from holding a reference to `LocationMonitorService` and eliminates `IBinder` or `LocalBroadcastManager` boilerplate.
- **`alarm/`:** Keeping `AlarmTriggerActivity`, `AlarmAudioController`, and `SlideToDismiss` in a dedicated package isolates lock-screen window flags, `FullScreenIntent` extras, and alarm audio focus from the main Compose navigation/UI.

## Architectural Patterns

### Pattern 1: Singleton `MonitorStateHolder` Bridging `ForegroundService` ↔ `ViewModel`

**What:** A `@Singleton` holder class containing a `MutableStateFlow<MonitorState>` is injected into both `LocationMonitorService` (writer) and `HomeViewModel` (reader).
**When to use:** Always for `ForegroundService` → Compose UI communication in single-process Android apps.
**Trade-offs:**
- *Pros:* Zero lifecycle leaks, no `ServiceConnection` binding ceremony, works seamlessly with Hilt (`SingletonComponent`), survives configuration changes, and immediately replays the latest state to any re-subscribing UI.
- *Cons:* Process death clears in-memory `StateFlow`. **Mitigation:** `LocationMonitorService` uses `START_STICKY` and reads the active alarm ID from `AlarmRepository` (Room/DataStore) on `onStartCommand(intent == null)` to rehydrate `MonitorStateHolder` automatically.

```kotlin
sealed interface MonitorState {
    data object Idle : MonitorState
    data class Monitoring(
        val alarm: LocationAlarm,
        val remainingMeters: Float,
        val isWeakSignal: Boolean = false
    ) : MonitorState
    data class Triggered(val alarm: LocationAlarm) : MonitorState
}

@Singleton
class MonitorStateHolder @Inject constructor() {
    private val _state = MutableStateFlow<MonitorState>(MonitorState.Idle)
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    fun update(newState: MonitorState) { _state.value = newState }
}
```

### Pattern 2: MapLibre `AndroidView` Lifecycle & Touch Interception inside `ModalBottomSheet`

**What:** Hosting `org.maplibre.android.maps.MapView` inside Jetpack Compose's `ModalBottomSheet` requires three explicit bridges:
1. **Lifecycle Forwarding:** Use `DisposableEffect(lifecycleOwner, mapView)` with a `LifecycleEventObserver` to forward `ON_CREATE`, `ON_START`, `ON_RESUME`, `ON_PAUSE`, `ON_STOP`, and `ON_DESTROY` (plus `onLowMemory()` via `ComponentCallbacks2` or `onDispose` calling `mapView.onDestroy()`).
2. **Gesture Conflict Prevention:** `ModalBottomSheet` intercepts vertical drag gestures to collapse/dismiss the sheet. Attach an `OnTouchListener` on `MapView` calling `view.parent?.requestDisallowInterceptTouchEvent(true)` on `ACTION_DOWN` / `ACTION_MOVE`, and `false` on `ACTION_UP` / `ACTION_CANCEL` (returning `false` so `MapView` still processes pan/zoom/tap).
3. **64-Vertex Spherical GeoJSON Radius:** Never use `CircleLayer` (screen-pixel radius). Compute a 64-vertex spherical `Polygon` around `(lat, lng)` for `radiusMeters`, wrap in `FeatureCollection`, and update `GeoJsonSource.setGeoJson(featureCollection)` on the UI thread whenever center or slider radius changes.

**Trade-offs:**
- *Pros:* True geographic meter accuracy at any zoom level, smooth sheet dragging outside the map area, and zero memory leaks when the `ModalBottomSheet` closes.
- *Cons:* `MapView` takes ~150–300ms to initialize its GL surface when the sheet opens; keep the `MapView` creation lightweight and apply the OpenFreeMap dark style (`https://tiles.openfreemap.org/styles/dark`) immediately in `getMapAsync`.

### Pattern 3: Adaptive `PollingPolicy` + `TriggerValidator` Hysteresis

**What:** `LocationMonitorService` re-evaluates the distance to the target after every valid fix and only calls `fusedLocationClient.requestLocationUpdates(...)` when the polling tier changes:
- `> 5,000 m`: `Priority.PRIORITY_BALANCED_POWER_ACCURACY`, interval `45_000L` ms (min `30_000L`, max `60_000L`)
- `1,000 m – 5,000 m`: `Priority.PRIORITY_HIGH_ACCURACY`, interval `12_000L` ms (min `10_000L`)
- `< 1,000 m`: `Priority.PRIORITY_HIGH_ACCURACY`, interval `2_500L` ms (min `2_000L`)

`TriggerValidator` gates every fix before firing:
1. **Accuracy Gate:** Reject if `accuracy > 100f` or `accuracy > (radiusMeters / 2f)`.
2. **Hysteresis (2 Consecutive Hits):** Increment hit counter when inside (`ENTER`) or outside (`EXIT`) the target radius; reset counter to `0` on any miss. Trigger only when `consecutiveHits >= 2`.
3. **Weak Signal Timer:** Track `lastValidFixTimestamp`; if `now - lastValidFixTimestamp > 30_000L`, set `isWeakSignal = true` in `MonitorState.Monitoring` so the Home card gently informs the user.

### Pattern 4: Lock-Screen `AlarmTriggerActivity` via `FullScreenIntent` (Android 14/15)

**What:** When `TriggerValidator` fires, `LocationMonitorService` posts an `IMPORTANCE_HIGH` notification (`NotificationCompat.CATEGORY_ALARM`, `VISIBILITY_PUBLIC`, `setOngoing(true)`) with `setFullScreenIntent(pendingIntent, true)`.
**Android 14/15 Requirement:** The `PendingIntent` must be built with `ActivityOptions` setting `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` on API 34+, and the manifest must declare `USE_FULL_SCREEN_INTENT` plus `android:showWhenLocked="true"` and `android:turnScreenOn="true"` on `AlarmTriggerActivity`.
**Audio/Vibration:** `AlarmAudioController` plays on `AudioAttributes.USAGE_ALARM` (bypasses silent/DND media mute), starting at `0.1f` volume and ramping to `1.0f` over 5–8 seconds, paired with `VibratorManager` rhythmic waveform.

## Data Flow

### 1. Location Update → Trigger Flow

```
FusedLocationProviderClient (or MockRouteSimulator in DEBUG)
    │  Location(lat, lng, accuracy, time)
    ▼
LocationMonitorService (LocationCallback)
    ├─▶ GeoRadiusCalculator.distanceMeters(current, target)
    │       │
    │       ├─▶ PollingPolicy.tierFor(distanceMeters)
    │       │       └─▶ (If tier changed) Re-register LocationRequest
    │       │
    │       └─▶ Update MonitorNotificationFactory (ongoing distance text)
    │
    ├─▶ MonitorStateHolder.update(Monitoring(alarm, distanceMeters, isWeakSignal))
    │       └─▶ HomeViewModel collects StateFlow -> HomeScreen recomposes
    │
    └─▶ TriggerValidator.evaluate(distanceMeters, accuracy, radiusMeters, mode)
            └─▶ (If 2 consecutive valid hits)
                    ├─▶ MonitorStateHolder.update(Triggered(alarm))
                    ├─▶ AlarmRepository.deactivateAlarm(alarm.id)
                    ├─▶ Post IMPORTANCE_HIGH Notification + FullScreenIntent
                    └─▶ stopSelf() (after handing off to AlarmTriggerActivity)
```

### 2. User Action → Service Lifecycle & Persistence Flow

```
User taps Toggle / Save in HomeScreen or AlarmEditorSheet
    ▼
HomeViewModel
    ├─▶ AlarmRepository.upsert(alarm) / setActive(id) ──▶ Room (location_alarms) + DataStore
    └─▶ ContextCompat.startForegroundService(Intent(ACTION_START / ACTION_STOP))
            ▼
LocationMonitorService.onStartCommand()
    ├─▶ startForeground(NOTIFICATION_ID, notification)  [immediately < 5s]
    ├─▶ Load active alarm from AlarmRepository
    └─▶ Start FusedLocationProviderClient updates
```

### 3. Map Editor → 64-Vertex GeoJSON & Reverse Geocoding Flow

```
User pans/taps MapLibreEditorView OR drags Radius Slider
    ├─▶ MapView OnTouchListener -> parent.requestDisallowInterceptTouchEvent(true)
    ├─▶ GeoRadiusCalculator.createCirclePolygon(lat, lng, radiusMeters, vertices = 64)
    │       └─▶ GeoJsonSource.setGeoJson(FeatureCollection) -> FillLayer + LineLayer redraw
    └─▶ (Debounced on map idle / tap) GeocoderHelper.reverseGeocode(lat, lng)
            └─▶ Updates subtitle suggestion in AlarmEditorSheet (non-blocking; falls back gracefully offline)
```

## Suggested Build Order & Phase Implications

The architecture has a strict **bottom-up dependency chain**. Building in this order prevents mocks/throwaway wiring and aligns directly with the 4-phase structure in `PROJECT.md`:

1. **Phase 1 — Foundation, Persistence & Reactive Home (`di/`, `data/`, `domain/model/`, `ui/theme/`, `ui/home/`):**
   - *Build:* `ChegueiApp`, Hilt modules, Room (`AlarmEntity`, `AlarmDao`), DataStore, `AlarmRepository`, `MonitorState` + `MonitorStateHolder` (initially idle), and `HomeScreen` + `HomeViewModel`.
   - *Why first:* Every upper layer (`AlarmEditorSheet`, `LocationMonitorService`, `AlarmTriggerActivity`) reads/writes `LocationAlarm` via `AlarmRepository` and observes `MonitorStateHolder`.
2. **Phase 2 — Modal Map Editor & Geo Math (`domain/geo/`, `ui/editor/`):**
   - *Build:* `GeoRadiusCalculator` (Haversine + 64-vertex spherical GeoJSON), `MapLibreEditorView` (`AndroidView` + `LifecycleEventObserver` + `requestDisallowInterceptTouchEvent` + `GeoJsonSource`), `GeocoderHelper`, and `AlarmEditorSheet`.
   - *Why second:* Depends only on Phase 1's `AlarmRepository` and `LocationAlarm` model; `GeoRadiusCalculator` is immediately reused by Phase 3's `LocationMonitorService`.
3. **Phase 3 — Adaptive Background Location Engine (`domain/engine/`, `service/`, `ui/home/BatteryOptimizationCard`):**
   - *Build:* `PollingPolicy`, `TriggerValidator`, `MonitorNotificationFactory`, `LocationMonitorService`, permission flow (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`), and `BatteryOptimizationCard`.
   - *Why third:* Plugs directly into Phase 1's `MonitorStateHolder` and `AlarmRepository`, and reuses Phase 2's `GeoRadiusCalculator.distanceMeters()`.
4. **Phase 4 — Lock-Screen Trigger, Audio & Debug Simulator (`alarm/`, `service/MockRouteSimulator`):**
   - *Build:* `AlarmTriggerActivity`, `SlideToDismiss`, `AlarmAudioController` (`USAGE_ALARM` fade-in + `VibratorManager`), `FullScreenIntent` wiring in `MonitorNotificationFactory`, and `BuildConfig.DEBUG` `MockRouteSimulator`.
   - *Why fourth:* Completes the end-to-end trigger sink from Phase 3's `TriggerValidator` and enables full-route portfolio demos without leaving the desk.

## Anti-Patterns

### Anti-Pattern 1: Using `GeofencingClient` for Commuter Alarms
**What people do:** Register a Play Services `GeofencingClient` radius and wait for a `BroadcastReceiver` callback.
**Why it's wrong:** Android Doze mode and OEM battery savers (HyperOS/MIUI, One UI) batch or delay geofence transitions by 2–5 minutes—causing commuters to miss their stop.
**Do this instead:** Run `FusedLocationProviderClient` inside an explicit `ForegroundService` (`foregroundServiceType="location"`) with distance-based `PollingPolicy`.

### Anti-Pattern 2: Using MapLibre `CircleLayer` for Radius Visualization
**What people do:** Render the alarm radius with MapLibre's `CircleLayer` and `circleRadius(...)`.
**Why it's wrong:** `CircleLayer` sizes are in **screen pixels** (or static style expressions), not real-world geographic meters, so the circle shrinks/grows incorrectly when zooming.
**Do this instead:** Generate a 64-vertex spherical `Polygon` in `GeoRadiusCalculator` and render via `GeoJsonSource.setGeoJson()` + `FillLayer` + `LineLayer`.

### Anti-Pattern 3: `LocalBroadcastManager` or Bound-Service `IBinder` for UI Updates
**What people do:** Broadcast `Intent`s with `LocalBroadcastManager` (deprecated) or bind `MainActivity` to `LocationMonitorService` just to read remaining distance.
**Why it's wrong:** `LocalBroadcastManager` is deprecated; `ServiceConnection` adds lifecycle coupling and boilerplate across configuration changes.
**Do this instead:** Inject `@Singleton MonitorStateHolder` (`StateFlow<MonitorState>`) into both `LocationMonitorService` and `HomeViewModel`.

### Anti-Pattern 4: Embedding `MapView` in `ModalBottomSheet` without Touch Interception
**What people do:** Place `AndroidView { MapView(it) }` directly inside a Material 3 `ModalBottomSheet` without an `OnTouchListener`.
**Why it's wrong:** Dragging down on the map dismisses or collapses the `ModalBottomSheet` instead of panning the map.
**Do this instead:** Call `view.parent?.requestDisallowInterceptTouchEvent(true)` on `ACTION_DOWN` / `ACTION_MOVE` and `false` on `ACTION_UP` / `ACTION_CANCEL`.

## Integration Points

### External Services & OS APIs

| Service / API | Integration Pattern | Notes |
|---------------|---------------------|-------|
| OpenFreeMap Dark Style | `https://tiles.openfreemap.org/styles/dark` loaded by MapLibre `Style.Builder` | Zero API key, zero billing; degrades gracefully offline if tiles aren't cached |
| `FusedLocationProviderClient` | `LocationRequest.Builder(Priority, interval)` inside `LocationMonitorService` | Requires `ACCESS_FINE_LOCATION` + `FOREGROUND_SERVICE_LOCATION` (API 34+) |
| Android `Geocoder` | `GeocoderHelper` with API 33+ async `GeocodeListener` and legacy `getFromLocation` fallback | Offline-safe: treat `IOException` / empty results as optional subtitle, never block saving |
| `PowerManager` | `isIgnoringBatteryOptimizations(packageName)` check on `HomeScreen` | Guides OEM users (HyperOS/MIUI, One UI) to exempt app from aggressive background kill |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `LocationMonitorService` ↔ `HomeViewModel` | `@Singleton MonitorStateHolder` (`StateFlow<MonitorState>`) | Unidirectional: Service writes state, ViewModel observes; ViewModel sends `Intent`s to start/stop Service |
| `HomeViewModel` ↔ `AlarmRepository` | Kotlin `Flow<List<LocationAlarm>>` + `suspend` CRUD | Room is source of truth; `AlarmRepository` also persists `activeAlarmId` in DataStore |
| `LocationMonitorService` ↔ `AlarmTriggerActivity` | `IMPORTANCE_HIGH` Notification + `setFullScreenIntent` | Android 14+ requires `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` on `ActivityOptions` |
| `Compose` ↔ `MapView` | `AndroidView` + `DisposableEffect(LifecycleEventObserver)` | `MapLibre.getInstance(context)` must run in `Application.onCreate()` before `MapView` inflation |

## Sources

- MapLibre Native Android `MapView` lifecycle & `GeoJsonSource.setGeoJson()` docs (Context7 `/maplibre/maplibre-native`)
- Dagger Hilt `@AndroidEntryPoint` for `Service` and `SingletonComponent` lifecycle docs (Context7 `/websites/dagger_dev_hilt`)
- Android 14/15 `USE_FULL_SCREEN_INTENT`, `setShowWhenLocked`, `setTurnScreenOn`, and `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED` documentation
- Android `FusedLocationProviderClient` `LocationRequest.Builder` & `FOREGROUND_SERVICE_LOCATION` documentation
- Jetpack Compose `AndroidView` inside `ModalBottomSheet` `requestDisallowInterceptTouchEvent` pattern

---
*Architecture research for: Cheguei (Offline-first Android location-based alarm)*
*Researched: 2026-12-29*
