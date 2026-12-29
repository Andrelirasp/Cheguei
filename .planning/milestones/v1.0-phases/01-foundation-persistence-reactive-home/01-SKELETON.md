# Walking Skeleton — Cheguei

**Phase:** 1
**Generated:** 2026-12-29

## Capability Proven End-to-End

> A commuter can launch the Cheguei Android app in fixed night-friendly Material 3 Dark Mode, persist location alarms in Room (`location_alarms`) with simple preferences in DataStore, toggle multiple active alarms on/off, and see a calm reactive Home screen driven by `MonitorStateHolder` (`StateFlow<MonitorState>`).

## Architectural Decisions

| Decision | Choice | Rationale |
|---|---|---|
| Base Package & SDK | `dev.carloslira.cheguei`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` | Locked in D-01 & D-02; clean native `NotificationChannel` and `VibrationEffect` APIs without pre-Oreo branching |
| Build Toolchain | AGP `9.1.1` + built-in Kotlin `2.2.10` + KSP `2.3.16` + Gradle `9.3.1` | AGP 9 built-in Kotlin eliminates `org.jetbrains.kotlin.android` and `kapt` |
| DI Framework | Hilt `2.61` (`@HiltAndroidApp`, `@HiltViewModel`) | Compile-time verified DI across `Application`, `ViewModel`, `Repository`, and Phase 3 `ForegroundService` |
| Data Layer | Room `2.8.5` (`location_alarms` table) + DataStore Preferences `1.3.0` | Offline-first SQLite persistence with reactive `Flow<List<AlarmEntity>>` and coroutine-safe preferences |
| Monitoring State Bridge | `@Singleton MonitorStateHolder` (`StateFlow<MonitorState>`) | Replaces deprecated `LocalBroadcastManager`; survives service/UI lifecycle boundaries |
| UI & Theme | Jetpack Compose BOM `2026.12.00` + Material 3 fixed Dark Mode (`dynamicColor = false`) | Locked in D-05; consistent low-glare readability in dark transit without Dynamic Color shifts |
| Map SDK Init | `MapLibre.getInstance(this)` in `ChegueiApp.onCreate()` | Required once per process before Phase 2 inflates `MapView` |
| Directory Layout | Single `:app` module under `dev.carloslira.cheguei/{di,data,domain,service,ui}` | Clean separation of persistence, domain models, service state bridge, and Compose UI |

## Stack Touched in Phase 1

- [x] Project scaffold — AGP `9.1.1`, Gradle `9.3.1` wrapper, `libs.versions.toml`, Hilt `2.61`, KSP `2.3.16`, JUnit 4 + MockK + Turbine
- [x] Routing / Entry — `MainActivity` (`@AndroidEntryPoint`) hosting `HomeScreen` with `enableEdgeToEdge()`
- [x] Database — Room `ChegueiDatabase` (`location_alarms`), `AlarmDao` (`Flow` sorted active-first), `AlarmRepositoryImpl`, `PreferencesDataStore`
- [x] UI — `HomeScreen`, `ActiveMonitorCard` (animated radar pulse + clean distance), `AlarmListItem` (multi-active toggle), empty state, `+` FAB
- [x] Local Build & Verification — `./gradlew compileDebugKotlin testDebugUnitTest` and `./gradlew assembleDebug`

## Out of Scope (Deferred to Later Slices)

- `ModalBottomSheet` MapLibre editor, `MapView` lifecycle, `Geocoder`, 64-vertex GeoJSON spherical polygon, and alarm deletion UI (Phase 2)
- `LocationMonitorService` (`ForegroundService`), `FusedLocationProviderClient`, `PollingPolicy`, `TriggerValidator`, runtime permissions, OEM battery dialog (Phase 3)
- `AlarmTriggerActivity`, `FullScreenIntent`, `SlideToDismiss`, `AlarmAudioController`, `MockRouteSimulator` (Phase 4)
- Swipe-to-delete on Home list (permanently excluded per D-04)

## Subsequent Slice Plan

Each later phase adds one vertical slice on top of this skeleton without altering its architectural decisions:

- **Phase 2:** Modal Map Editor & Geo Math (`AlarmEditorSheet` with MapLibre `13.7.1`, `Geocoder`, and 64-vertex `GeoJsonSource` polygon)
- **Phase 3:** Adaptive Background Location Engine (`LocationMonitorService`, `PollingPolicy`, `TriggerValidator`, persistent notification, permissions/OEM guidance)
- **Phase 4:** Lock-Screen Trigger, Audio & Debug Simulator (`AlarmTriggerActivity`, `SlideToDismiss`, `AlarmAudioController`, `MockRouteSimulator`)
