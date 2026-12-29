<!-- GSD:project-start source:PROJECT.md -->

## Project

**Cheguei**

**Cheguei** is a 100% free, ad-free, offline-first Android location-based alarm app built in Kotlin with Jetpack Compose and Material 3 (Dark Mode). Designed for commuters and travelers (using public transit or traveling while tired), it replaces anxious GPS-jargon interfaces with a calm, high-reliability, human-centered experience that wakes the user reliably at the right distance before their stop.

**Core Value:** **Absolute reliability on arrival without battery drain or false triggers:** When a user activates an alarm and closes their eyes, the app must reliably monitor their location in the background and wake them on time—even on locked screens and in silent/DND mode.

### Constraints

- **Map SDK & Style (Locked):** `org.maplibre.gl:android-sdk:13.7.1` with OpenFreeMap dark style `https://tiles.openfreemap.org/styles/dark` (zero API key, zero billing). Must call `MapLibre.getInstance(context)` in `Application`.
- **Radius Rendering (Locked):** Must use `GeoJsonSource` + 64-vertex spherical `Polygon` + `FillLayer`/`LineLayer` updated via `setGeoJson()` — NEVER `CircleLayer` (which renders in screen pixels, not geographic meters).
- **Location Architecture (Locked):** Must use `FusedLocationProviderClient` inside `ForegroundService` + `StateFlow` (`MonitorStateHolder`) — NEVER `GeofencingClient` (2–5 min Doze delays) and NEVER `LocalBroadcastManager` (deprecated).
- **Permissions (MVP Locked):** `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` only (no `ACCESS_BACKGROUND_LOCATION`).
- **UI Stack:** Jetpack Compose + Material 3 Dark Mode.
- **DI & Persistence:** Hilt + Room (`location_alarms` table) + DataStore Preferences.
- **Suggested 4-Phase Structure:**
  1. Foundation & Data (Compose + M3 Dark + Room + Hilt + static/reactive HomeScreen)
  2. Modal Editor + MapLibre (`ModalBottomSheet`, `MapView` lifecycle, touch intercept, 64-vertex GeoJSON polygon, slider, `Geocoder`)
  3. Location Engine (`LocationMonitorService`, `PollingPolicy`, `TriggerValidator`, `MonitorStateHolder`, persistent notification)
  4. Trigger & Audio (`AlarmTriggerActivity`, `SlideToDismiss`, `FullScreenIntent`, `AlarmAudioController` fade-in + `BuildConfig.DEBUG` mock route simulator)

<!-- GSD:project-end -->

<!-- GSD:stack-start source:research/STACK.md -->

## Technology Stack

## Recommended Stack

### Core Technologies

| Technology | Version | Purpose | Why Recommended | Confidence |
|------------|---------|---------|-----------------|------------|
| **Android Gradle Plugin (AGP)** | `9.1.1` | Build system & Android toolchain | Current stable AGP 9.x release supporting API 36/37, built-in Kotlin (`2.2.10` default KGP), and modern public DSL interfaces. Requires Gradle `9.3.1+` and JDK `17+`. | MEDIUM |
| **Kotlin (via AGP Built-in)** | `2.2.10` (bundled with AGP `9.1.1`) | Primary application language | AGP 9.0+ bundles Kotlin natively and deprecates `org.jetbrains.kotlin.android`. Provides coroutines, `StateFlow`, and null-safety for reliable background service & UI state. | MEDIUM |
| **KSP (`com.google.devtools.ksp`)** | `2.3.16` | Compile-time annotation processing | Decoupled from Kotlin compiler patch versions since KSP 2.3.0; mandatory replacement for `kapt` (which is incompatible with AGP 9's built-in Kotlin) for both Hilt and Room. | MEDIUM |
| **Jetpack Compose BOM** | `2026.12.00` | Declarative UI & Material 3 | Single BOM aligns `ui`, `material3`, `ui-tooling-preview`, and `foundation` versions. Paired with `org.jetbrains.kotlin.plugin.compose` (`2.2.10`) for zero-boilerplate state-driven Dark Mode UI and `ModalBottomSheet`. | MEDIUM |
| **Hilt (`com.google.dagger:hilt-android`)** | `2.61` | Dependency Injection | Native AGP 9.0+ support (introduced in `2.59+`, latest stable `2.61`). Injects `AlarmRepository`, `MonitorStateHolder`, `FusedLocationProviderClient`, and `Service` dependencies cleanly across `Application`, `ViewModel`, `Service`, and `Activity`. | MEDIUM |
| **Room (`androidx.room`)** | `2.8.5` | Local SQLite persistence | Compile-time verified SQL queries and reactive `Flow<List<AlarmEntity>>` for the `location_alarms` table. Zero network dependency for offline-first reliability. | MEDIUM |
| **DataStore Preferences (`androidx.datastore`)** | `1.3.0` | Key-value preferences | Coroutine-based replacement for `SharedPreferences` to store user preferences (default radius, battery optimization prompt dismissal, sound/vibration defaults) without main-thread blocking. | MEDIUM |
| **MapLibre Native Android SDK** | `13.7.1` (Locked) | Vector map & GeoJSON rendering | 100% free, BSD-licensed, zero API key/billing. Supports OpenFreeMap dark style (`https://tiles.openfreemap.org/styles/dark`) and `GeoJsonSource` + `FillLayer`/`LineLayer` for true geographic meter circles. `minSdk 21`. | MEDIUM |
| **Play Services Location** | `21.4.0` | Fused location provider | Provides `FusedLocationProviderClient` and `LocationRequest.Builder` (`Priority.PRIORITY_HIGH_ACCURACY` / `PRIORITY_BALANCED_POWER_ACCURACY`) for adaptive distance-based polling inside `ForegroundService`. | MEDIUM |

### Supporting Libraries

| Library | Version | Purpose | When to Use | Confidence |
|---------|---------|---------|-------------|------------|
| `androidx.core:core-ktx` | `1.20.0` | AndroidX core Kotlin extensions | Always — `NotificationCompat`, `ContextCompat`, `WindowCompat`, and `LocationManagerCompat` helpers. | MEDIUM |
| `androidx.activity:activity-compose` | `1.13.1` | Compose Activity integration | Always — `setContent`, edge-to-edge (`enableEdgeToEdge`), and `rememberLauncherForActivityResult` for runtime permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`). | MEDIUM |
| `androidx.lifecycle:lifecycle-runtime-compose` | `2.11.1` | Lifecycle-aware state collection | Always — `collectAsStateWithLifecycle()` for `MonitorStateHolder` and `HomeViewModel` flows, plus `LifecycleEventObserver` for `MapView`. | MEDIUM |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | `2.11.1` | ViewModel integration in Compose | Always — state holders for Home and Modal Editor. | MEDIUM |
| `androidx.hilt:hilt-lifecycle-viewmodel-compose` | `1.4.0` | `hiltViewModel()` in Compose | Always — injects `@HiltViewModel` instances directly in Compose screens without manual ViewModel factories. | MEDIUM |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.11.0` | Android `Dispatchers.Main` & coroutines | Always — background polling loops, `StateFlow`, and `AlarmAudioController` fade-in coroutine. | MEDIUM |
| `org.jetbrains.kotlinx:kotlinx-coroutines-play-services` | `1.11.0` | `Task<T>.await()` bridge | Whenever calling `fusedLocationClient.lastLocation.await()` or `checkLocationSettings(...).await()` inside suspend functions. | MEDIUM |
| `androidx.compose.material:material-icons-extended` | (via Compose BOM) | Material 3 vector icons | When standard `material-icons-core` lacks commuter/alarm/GPS/battery icons. Use R8 shrinking in release builds to strip unused icons. | MEDIUM |

### Development & Testing Tools

| Tool | Version | Purpose | Notes |
|------|---------|---------|-------|
| **Gradle Wrapper** | `9.3.1` | Build runner | Minimum required by AGP `9.1.1`. |
| **JDK** | `17` or `21` | JVM toolchain | JDK 17+ is strictly mandated by AGP 9.x and Gradle 9.x. |
| **JUnit 4 (`junit:junit`)** | `4.13.2` | Unit test runner | Standard Android unit test framework for `PollingPolicy`, `TriggerValidator`, and Haversine math. |
| **MockK (`io.mockk:mockk`)** | `1.14.13` | Kotlin-first mocking | Mocks `Location`, `FusedLocationProviderClient`, `AlarmDao`, and Android services in JVM unit tests. |
| **Turbine (`app.cash.turbine:turbine`)** | `1.2.1` | `Flow` / `StateFlow` testing | Verifies `MonitorStateHolder` and `HomeViewModel` state emissions deterministically. |
| **Coroutines Test (`kotlinx-coroutines-test`)** | `1.11.0` | `runTest` & virtual time | Tests `PollingPolicy` intervals and `AlarmAudioController` fade-in timing without real wall-clock waits. |

## Installation (`gradle/libs.versions.toml` & `build.gradle.kts`)

### Version Catalog (`gradle/libs.versions.toml`)

### Root `build.gradle.kts` & App `build.gradle.kts` Notes

- **Do NOT declare `org.jetbrains.kotlin.android`:** AGP `9.1.1` has built-in Kotlin enabled by default; applying `kotlin-android` causes plugin conflicts.
- **Enable `buildConfig = true`:** Required in `app/build.gradle.kts` (`buildFeatures { compose = true; buildConfig = true }`) so `BuildConfig.DEBUG` is generated for the debug-only mock route simulator.
- **SDK Targets:** `minSdk = 26` (recommended for clean `NotificationChannel`, `AudioAttributes.USAGE_ALARM`, and `VibrationEffect.createWaveform` without legacy pre-Oreo branching; MapLibre supports down to 21), `compileSdk = 36`, `targetSdk = 36`.

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| **Hilt (`2.61`)** | Koin | Use Koin only if migrating to Kotlin Multiplatform (KMP) or if avoiding annotation processing entirely. Hilt is standard for pure Android and provides compile-time graph verification. |
| **MapLibre Native (`13.7.1`) via `AndroidView`** | `maplibre-compose` (KMP wrapper) | Use `maplibre-compose` only for KMP projects or simple static maps. Direct `org.maplibre.gl:android-sdk:13.7.1` in `AndroidView` gives deterministic `MapView` lifecycle forwarding, touch-intercept control inside `ModalBottomSheet`, and direct `GeoJsonSource.setGeoJson()` updates. |
| **Native Android `Geocoder`** | Nominatim / Photon HTTP API | Use an HTTP geocoding API only if offline/device-independent address search is required on devices without Google Play Services geocoder backend. Native `Geocoder` requires zero API keys and zero rate-limit management. |
| **Room (`2.8.5`)** | SQLDelight | Use SQLDelight for KMP shared databases. Room is simpler and more idiomatic on Android-only projects with Hilt + `Flow`. |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| **`GeofencingClient`** | Subject to 2–5 minute Doze/OEM batching delays on Android, causing commuters to miss their stop. | `FusedLocationProviderClient` inside a `ForegroundService` (`foregroundServiceType="location"`) with adaptive `PollingPolicy`. |
| **`LocalBroadcastManager`** | Deprecated by Google and unnecessary intra-process overhead. | Singleton `MonitorStateHolder` exposing `StateFlow<MonitorState>` injected via Hilt. |
| **Google Maps SDK / Places API** | Requires a billing account, API keys, and incurs per-request autocomplete fees—violating Cheguei's 100% free, zero-billing constraint. | `org.maplibre.gl:android-sdk:13.7.1` + OpenFreeMap dark style (`https://tiles.openfreemap.org/styles/dark`) + native `Geocoder`. |
| **MapLibre `CircleLayer` for alarm radius** | Renders radius in screen pixels rather than geographic meters, breaking scale when zooming. | `GeoJsonSource` + 64-vertex spherical `Polygon` + `FillLayer`/`LineLayer` updated via `setGeoJson()`. |
| **`kapt` (`org.jetbrains.kotlin.kapt`)** | Deprecated and incompatible with AGP 9.0+ built-in Kotlin; significantly slower than KSP. | `com.google.devtools.ksp` (`2.3.16`) for both Hilt and Room. |
| **`org.jetbrains.kotlin.android` plugin** | Conflicts with AGP 9.0+ built-in Kotlin support. | Omit the plugin; AGP `9.1.1` provides Kotlin natively. |
| **`ACCESS_BACKGROUND_LOCATION` (MVP)** | Unnecessary Play Store policy scrutiny and friction when monitoring is explicitly started in foreground via `ForegroundService`. | `ACCESS_FINE_LOCATION` + `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_LOCATION`. |
| **`WorkManager` for active alarm polling** | Minimum 15-minute periodic interval and OS-deferred execution; unusable for real-time commuter arrival detection. | `LocationMonitorService` (`ForegroundService`). |

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|-----------------|-------|
| **AGP `9.1.1`** | **Gradle `9.3.1+`**, **JDK `17+`**, **Kotlin `2.2.10`** | Built-in Kotlin enabled by default; `org.jetbrains.kotlin.android` must not be applied. |
| **Hilt `2.61`** | **AGP `9.1.1`** + **KSP `2.3.16`** | Hilt `2.59+` is required for AGP 9.0+ (older Hilt versions fail on removed `BaseExtension`/legacy variant APIs). |
| **KSP `2.3.16`** | **AGP `9.1.1`** + **Kotlin `2.2.10`** | KSP 2.3.x decoupled from Kotlin patch version and supports AGP 9's built-in Kotlin. |
| **MapLibre `13.7.1`** | **Android `minSdk 21+`**, **Kotlin `2.2.10`** | Must call `MapLibre.getInstance(context)` in `Application.onCreate()` before inflating any `MapView`. |
| **Play Services Location `21.4.0`** | **Coroutines Play Services `1.11.0`** | Uses `LocationRequest.Builder(priority, intervalMillis)` (replaces deprecated `LocationRequest.create()`). |

## Sources

- Context7 `/maplibre/maplibre-native` — `GeoJsonSource`, `FillLayer`, `LineLayer`, `MapLibre.getInstance(context)`, `MapView` lifecycle (MEDIUM confidence)
- Context7 `/websites/dagger_dev_hilt` — Hilt `2.61` Gradle & KSP setup (MEDIUM confidence)
- Official Android Developers (`developer.android.com`) via WebSearch — AGP `9.1.1` / `9.0` built-in Kotlin & Gradle `9.3.1` requirements, Compose BOM `2026.12.00`, Room `2.8.5`, DataStore `1.3.0`, Activity Compose `1.13.1`, Lifecycle `2.11.1`, Core KTX `1.20.0`, Hilt Compose `1.4.0`, Play Services Location `21.4.0` (MEDIUM confidence)
- Maven Central / GitHub Releases via WebSearch — KSP `2.3.16`, Coroutines `1.11.0`, MockK `1.14.13`, Turbine `1.2.1` (MEDIUM confidence)

<!-- GSD:stack-end -->

<!-- GSD:conventions-start source:CONVENTIONS.md -->

## Conventions

Conventions not yet established. Will populate as patterns emerge during development.
<!-- GSD:conventions-end -->

<!-- GSD:architecture-start source:ARCHITECTURE.md -->

## Architecture

Architecture not yet mapped. Follow existing patterns found in the codebase.
<!-- GSD:architecture-end -->

<!-- GSD:skills-start source:skills/ -->

## Project Skills

No project skills found. Add skills to any of: `.agents/skills/`, `.agents/skills/`, `.cursor/skills/`, `.github/skills/`, or `.codex/skills/` with a `SKILL.md` index file.
<!-- GSD:skills-end -->

<!-- GSD:workflow-start source:GSD defaults -->

## GSD Workflow Enforcement

Before using Edit, Write, or other file-changing tools, start work through a GSD command so planning artifacts and execution context stay in sync.

Use these entry points:
- `/gsd-fast` for a trivial task inline, with no subagents and no PLAN.md
- `/gsd-quick` for small fixes, doc updates, and ad-hoc tasks
- `/gsd-debug` for investigation and bug fixing
- `/gsd-execute-phase` for planned phase work

Do not make direct repo edits outside a GSD workflow unless the user explicitly asks to bypass it.
<!-- GSD:workflow-end -->

<!-- GSD:profile-start -->

## Developer Profile

> Profile not yet configured. Run `/gsd-profile-user` to generate your developer profile.
> This section is managed by `generate-claude-profile` -- do not edit manually.
<!-- GSD:profile-end -->
