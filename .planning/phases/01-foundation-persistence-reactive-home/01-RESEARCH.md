# Phase 1: Foundation, Persistence & Reactive Home - Research

**Researched:** 2026-12-29
**Domain:** Android Kotlin Foundation (AGP 9.1.1, Built-in Kotlin 2.2.10, KSP 2.3.16, Hilt 2.61, Room 2.8.5, DataStore 1.3.0, Jetpack Compose Material 3 Dark Mode)
**Confidence:** MEDIUM (toolchain & library patterns verified via Context7 official docs and local environment probes; Gradle resolution against Maven Central/Google will be confirmed when `./gradlew` executes in Wave 1)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Base package and `applicationId` is `dev.carloslira.cheguei` — **Reversibility:** costly — renaming package/namespace later touches Manifest, Hilt modules, Room schema exports, and all Kotlin files.
- **D-02:** `minSdk` is API 26 (Android 8.0 Oreo), `compileSdk = 36`, `targetSdk = 36` — enables clean native `NotificationChannel` and `VibrationEffect` APIs without pre-Oreo legacy branching.
- **D-03:** Multiple alarms can be active simultaneously (`multi-active`); toggling one alarm on does NOT disable other enabled alarms. The active monitoring highlight card on Home displays the nearest active alarm (`nearestAlarmId` / `activeAlarmsCount` from `MonitorState`).
- **D-04:** When no alarms exist yet, Home displays a calm empty state inviting the user to tap `+` to create their first stop. Alarm deletion lives strictly inside the modal editor (Phase 2) — no swipe-to-delete on the Home list to prevent accidental removal.
- **D-05:** Fixed night-friendly Material 3 Dark Mode palette (deep dark surfaces with calm blue/cyan accent) rather than Android 12+ Dynamic Color, ensuring consistent low-glare readability in dark buses/trains.

### the agent's Discretion
- Exact hex tokens for the deep dark surface hierarchy and calm blue/cyan primary/secondary accents (following Material 3 Dark tonal contrast).
- Exact spacing, typography scale, and radar pulse animation curve on the active monitoring card.
- Sample/empty-state illustration or icon choice (`Icons.Rounded.*`).

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within Phase 1 scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **FOUND-01** | Android project configured with AGP 9.1.1, Kotlin 2.2.10, KSP 2.3.16, Jetpack Compose (Material 3 Dark Mode), and Hilt 2.61. | AGP 9.1.1 built-in Kotlin setup (no `org.jetbrains.kotlin.android`, no `kapt`), `libs.versions.toml` catalog, Gradle 9.3.1 wrapper bootstrap from local cache, `local.properties` for SDK path, `ChegueiApp` (`@HiltAndroidApp` + `MapLibre.getInstance(this)`). |
| **FOUND-02** | User's location alarms are persisted locally in Room (`location_alarms` table) with label, address, coordinates, radius in meters, trigger type (`ENTER`/`EXIT`), enabled state, gradual volume, vibration, and created timestamp. | `AlarmEntity` (`@Entity(tableName = "location_alarms")`), `TriggerMode` enum (`ENTER`, `EXIT`) with Room `TypeConverter` or string mapping, `AlarmDao` returning `Flow<List<AlarmEntity>>` sorted active-first (`ORDER BY is_enabled DESC, created_at DESC`), and `AlarmRepository`. |
| **FOUND-03** | Monitoring state (`MonitorStateHolder` via `StateFlow<MonitorState>`) and simple preferences (DataStore) survive service restarts without using deprecated `LocalBroadcastManager`. | `@Singleton MonitorStateHolder` holding `MutableStateFlow<MonitorState>`, `PreferencesDataStore` (`androidx.datastore:datastore-preferences:1.3.0`) storing simple preferences (`defaultRadiusMeters`, `batteryPromptDismissed`, `gradualVolumeDefault`, `vibrationDefault`). |
| **HOME-01** | User sees a calm active monitoring highlight card when an alarm is active, showing animated radar pulse, destination nickname, and live remaining distance (no raw `±4 m` GPS clutter). | `ActiveMonitorCard` composable driven by `MonitorState.Monitoring` (or fallback summary from active alarms when service is idle/not yet wired in Phase 1), `rememberInfiniteTransition` radar pulse, formatted distance (`"1.4 km"` / `"450 m"`). |
| **HOME-02** | User sees saved alarms sorted with active ones first, displaying nickname prominently, street address as subtle subtitle, and a quick enable/disable toggle. | `LazyColumn` of `AlarmListItem` cards backed by `AlarmDao` query sorted `is_enabled DESC, created_at DESC`, Material 3 `Switch` calling `HomeViewModel.onToggleAlarm(id, enabled)` (multi-active per D-03). |
| **HOME-03** | User can tap any saved alarm card to edit it or tap the single `+` FAB to initiate editing/creation. | `HomeScreen` `Scaffold` with single `FloatingActionButton` (`+`) and clickable `AlarmListItem` exposing `onEditAlarm(alarmId)` / `onCreateAlarm()` callbacks (wired to `HomeUiState.editorTarget` placeholder or snackbar/sheet hook ready for Phase 2's `AlarmEditorSheet`). |
| **HOME-04** | User sees a discreet warning only when GPS signal is weak or lost for >30s, keeping the interface calm during normal tracking. | `MonitorState.Monitoring` carries `isWeakSignal: Boolean` (set true only when signal degraded >30s); `ActiveMonitorCard` renders a subtle, non-alarming amber/muted inline status row only when `isWeakSignal == true`. |
</phase_requirements>

## Project Constraints (from GEMINI.md & Project Skills)

Extracted from `GEMINI.md` and `.agents/skills/cheguei-guardrails/SKILL.md` (enforced by `.claude/hooks/guardrails-check.sh` and `.claude/hooks/compile-check.sh`):

- **Forbidden APIs & Plugins:**
  - NEVER apply `org.jetbrains.kotlin.android` or `kapt` (`org.jetbrains.kotlin.kapt`) — AGP 9.1.1 uses built-in Kotlin (`2.2.10`) and KSP (`2.3.16`).
  - NEVER use `GeofencingClient`, `LocalBroadcastManager`, `ACCESS_BACKGROUND_LOCATION`, or MapLibre `CircleLayer`.
- **MapLibre Initialization:** `ChegueiApp.onCreate()` MUST call `MapLibre.getInstance(this)` [CITED: Context7 /maplibre/maplibre-native].
- **Toolchain Gate:** After editing `.kt` files, `./gradlew compileDebugKotlin` must pass.
- **Locked Permissions (MVP):** Declare only `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` (and `INTERNET` for OpenFreeMap vector tiles in Phase 2).
- **UI & Security Rules:** No hardcoded hex colors scattered inside UI composables — centralize all color tokens in `ui/theme/Color.kt` and consume via `MaterialTheme.colorScheme` [project UI rule].

## Summary

Phase 1 establishes the entire greenfield Android project under `dev.carloslira.cheguei` (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`), using AGP `9.1.1` with built-in Kotlin `2.2.10`, KSP `2.3.16`, Hilt `2.61`, Room `2.8.5`, DataStore `1.3.0`, and Jetpack Compose Material 3 Dark Mode (`2026.12.00` BOM). Because no Gradle files exist yet in the repository, Phase 1 must also bootstrap the Gradle `9.3.1` wrapper (already cached locally in `~/.gradle/wrapper/dists/gradle-9.3.1-bin`) and write `local.properties` pointing to `/home/carloslira/Android/Sdk` (where `platforms/android-36` and `build-tools/36.0.0` are installed, while `ANDROID_HOME` is unset in the shell).

On the data and state side, Room persists `location_alarms` via `AlarmEntity` and `AlarmDao` sorted active-first (`ORDER BY is_enabled DESC, created_at DESC`), while `PreferencesDataStore` holds simple user preferences. Crucially, `01-CONTEXT.md` (D-03) specifies **multi-active alarms**: toggling one alarm on must NOT disable other enabled alarms, and `MonitorStateHolder` (`@Singleton` `StateFlow<MonitorState>`) must model `nearestAlarmId` and `activeAlarmsCount` so `HomeScreen` highlights the nearest active alarm on `ActiveMonitorCard` while keeping all enabled alarms active in the list.

**Primary recommendation:** Scaffold the single `:app` module with `gradle/libs.versions.toml` and `gradle-9.3.1` wrapper first, implement the pure-Kotlin domain models (`LocationAlarm`, `TriggerMode`, `MonitorState`) and Room/DataStore/Hilt data layer next, and build the fixed-palette Dark Mode `HomeScreen` + `HomeViewModel` with unit tests for DAO sorting, repository toggling, `MonitorStateHolder`, and `HomeViewModel`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| App initialization & DI graph (`ChegueiApp`, `di/*`) | Application / DI | — | Initializes Hilt (`@HiltAndroidApp`) and `MapLibre.getInstance(this)` once per process before any UI or Service starts. |
| Alarm persistence (`AlarmEntity`, `AlarmDao`, `ChegueiDatabase`) | Database / Storage | Data Repository | Room SQLite (`location_alarms` table) is the offline-first single source of truth for all saved alarms. |
| User preferences (`PreferencesDataStore`) | Database / Storage | Data Repository | Asynchronous key-value persistence for simple preferences without blocking the main thread. |
| Reactive monitoring state (`MonitorStateHolder`) | Domain / State Bridge | — | `@Singleton` `StateFlow<MonitorState>` decouples `HomeViewModel` from `LocationMonitorService` (Phase 3) without `LocalBroadcastManager`. |
| Home state aggregation (`HomeViewModel`) | UI State Holder (`@HiltViewModel`) | — | Combines `AlarmRepository.observeAlarms()` + `MonitorStateHolder.state` into `HomeUiState` and handles toggle/create/edit intents. |
| Home UI (`HomeScreen`, `ActiveMonitorCard`, `AlarmListItem`) | Browser / Client (Compose UI) | — | Pure state-driven Material 3 Dark Mode rendering: radar pulse card, active-first alarm list, empty state, and `+` FAB. |

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Android Gradle Plugin (`com.android.application`) | `9.1.1` | Build system & built-in Kotlin | Locked in `FOUND-01` / `STACK.md`; provides Kotlin `2.2.10` natively without `org.jetbrains.kotlin.android` [ASSUMED — version from `STACK.md`, to be verified on first Gradle sync]. |
| KSP (`com.google.devtools.ksp`) | `2.3.16` | Annotation processing | Required replacement for `kapt` (incompatible with AGP 9 built-in Kotlin) for Hilt and Room [CITED: developer.android.com / `agp-9-upgrade` skill]. |
| Jetpack Compose BOM (`androidx.compose:compose-bom`) | `2026.12.00` | Declarative UI & Material 3 | Aligns `ui`, `material3`, `ui-tooling-preview`, `material-icons-extended`, and `ui-test-junit4` [ASSUMED — from `STACK.md`]. |
| Compose Compiler (`org.jetbrains.kotlin.plugin.compose`) | `2.2.10` | Kotlin Compose compiler plugin | Matches AGP `9.1.1` built-in Kotlin `2.2.10` [ASSUMED — from `STACK.md`]. |
| Hilt (`com.google.dagger:hilt-android`) | `2.61` | Dependency Injection | Native AGP 9 support (`2.59.2+` required); uses `ksp` for `hilt-compiler` [CITED: dagger.dev/hilt/gradle-setup]. |
| Room (`androidx.room:room-runtime`, `room-ktx`) | `2.8.5` | Local SQLite persistence | Reactive `Flow<List<AlarmEntity>>` queries and compile-time SQL verification [CITED: developer.android.com/training/data-storage/room]. |
| DataStore Preferences (`androidx.datastore:datastore-preferences`) | `1.3.0` | Key-value preferences | Coroutine-safe preference storage [CITED: developer.android.com/topic/libraries/architecture/datastore]. |
| MapLibre Native (`org.maplibre.gl:android-sdk`) | `13.7.1` | Vector map SDK | Locked in `PROJECT.md`; initialized via `MapLibre.getInstance(this)` in `ChegueiApp.onCreate()` [CITED: Context7 /maplibre/maplibre-native]. |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `androidx.core:core-ktx` | `1.20.0` | AndroidX Kotlin extensions | Always (edge-to-edge, compatibility helpers) [ASSUMED — from `STACK.md`]. |
| `androidx.activity:activity-compose` | `1.13.1` | Compose Activity host | `MainActivity` `setContent` and `enableEdgeToEdge()` [ASSUMED — from `STACK.md`]. |
| `androidx.lifecycle:lifecycle-runtime-compose` | `2.11.1` | `collectAsStateWithLifecycle()` | Collecting `HomeUiState` safely in `HomeScreen` [ASSUMED — from `STACK.md`]. |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | `2.11.1` | `ViewModel` lifecycle | Backing `HomeViewModel` [ASSUMED — from `STACK.md`]. |
| `androidx.hilt:hilt-lifecycle-viewmodel-compose` | `1.4.0` | `hiltViewModel()` | Injecting `HomeViewModel` in `HomeScreen` [ASSUMED — from `STACK.md`]. |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.11.0` | Coroutines & `StateFlow` | `MonitorStateHolder`, `AlarmRepository`, `HomeViewModel` [ASSUMED — from `STACK.md`]. |
| `androidx.compose.material:material-icons-extended` | (BOM) | Material 3 rounded icons | Radar/location/bell/empty-state icons (`Icons.Rounded.*`) [ASSUMED — from `STACK.md`]. |

### Testing
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `junit:junit` | `4.13.2` | JVM unit test runner | Domain models, `MonitorStateHolder`, `AlarmRepository`, `HomeViewModel` |
| `io.mockk:mockk` | `1.14.13` | Kotlin mocking | Mocking `AlarmDao` / `AlarmRepository` in JVM unit tests |
| `app.cash.turbine:turbine` | `1.2.1` | `Flow` / `StateFlow` assertions | Verifying `MonitorStateHolder` and `HomeViewModel` emissions |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.11.0` | `runTest` & `UnconfinedTestDispatcher` | Deterministic coroutine unit tests |
| `androidx.compose.ui:ui-test-junit4` | (BOM) | Compose UI tests | Testing `HomeScreen` states (empty, active card, >30s weak signal, list sorting) |

## Package Legitimacy Audit

> **Note:** This project uses Gradle/Maven Central/Google Maven coordinates rather than npm/PyPI/crates. `gsd-tools query package-legitimacy check` targets npm/PyPI/crates registries, so Maven coordinates are verified via official documentation (`Context7` / `developer.android.com` / `dagger.dev`). All packages are standard first-party Google AndroidX, JetBrains, Dagger Hilt, or MapLibre artifacts defined in `.planning/research/STACK.md`.

| Package | Registry | Source | Verdict | Disposition |
|---------|----------|--------|---------|-------------|
| `com.android.application` (`9.1.1`) | Google Maven | Android Developers / `STACK.md` | OK | Approved |
| `com.google.devtools.ksp` (`2.3.16`) | Gradle Plugin Portal | `STACK.md` / `agp-9-upgrade` | OK | Approved |
| `com.google.dagger:hilt-android` (`2.61`) | Google Maven / Maven Central | Context7 `/websites/dagger_dev_hilt` | OK | Approved |
| `androidx.room:room-*` (`2.8.5`) | Google Maven | Context7 Room docs / `STACK.md` | OK | Approved |
| `androidx.datastore:datastore-preferences` (`1.3.0`) | Google Maven | Context7 DataStore docs / `STACK.md` | OK | Approved |
| `org.maplibre.gl:android-sdk` (`13.7.1`) | Maven Central | Context7 `/maplibre/maplibre-native` | OK | Approved |

## Architecture Patterns

### System Architecture Diagram (Phase 1 Scope)

```
┌──────────────────────────────────────────────────────────────────────┐
│                         UI LAYER (Compose M3 Dark)                   │
│                                                                      │
│   MainActivity ──▶ HomeScreen                                        │
│                     ├─ ActiveMonitorCard (if active alarms > 0)      │
│                     ├─ AlarmListItem[]   (sorted active-first)       │
│                     ├─ EmptyState        (if 0 saved alarms)         │
│                     └─ "+" FAB           (edit/create hook)          │
└──────────────────────────────────┬───────────────────────────────────┘
                                   │ StateFlow<HomeUiState>
                                   │ (collectAsStateWithLifecycle)
                                   ▼
┌──────────────────────────────────────────────────────────────────────┐
│                        VIEWMODEL LAYER                               │
│   HomeViewModel (@HiltViewModel)                                     │
│     combines AlarmRepository.observeAlarms() + MonitorStateHolder    │
└───────────────┬──────────────────────────────────┬───────────────────┘
                │                                  │
                ▼                                  ▼
┌───────────────────────────────┐    ┌─────────────────────────────────┐
│     AlarmRepository           │    │     MonitorStateHolder          │
│     (@Singleton)              │    │     (@Singleton)                │
│  ├─ Room: AlarmDao            │    │  StateFlow<MonitorState>        │
│  │   (location_alarms table)  │    │  (Idle / Monitoring / Triggered)│
│  └─ DataStore: Preferences    │    │  [Phase 3 Service writes here]  │
└───────────────────────────────┘    └─────────────────────────────────┘
```

### Recommended Project Structure

> **Important:** `01-CONTEXT.md` (D-01) locks the base package and `applicationId` to **`dev.carloslira.cheguei`** (superseding the generic `com.cheguei` placeholder in `ARCHITECTURE.md`).

```
.
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
│       ├── gradle-wrapper.jar
│       └── gradle-wrapper.properties          # distributionUrl=.../gradle-9.3.1-bin.zip
├── gradlew
├── gradlew.bat
├── local.properties                           # sdk.dir=/home/carloslira/Android/Sdk (gitignored)
├── gradle.properties                          # JVM args, androidx.useAndroidX=true (NO legacy AGP 8 flags)
├── settings.gradle.kts                        # pluginManagement + dependencyResolutionManagement (google, mavenCentral)
├── build.gradle.kts                           # alias plugins with apply false (NO kotlin-android)
└── app/
    ├── build.gradle.kts                       # AGP 9.1.1 DSL, namespace="dev.carloslira.cheguei", minSdk=26, compileSdk=36, targetSdk=36
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml            # ChegueiApp, MainActivity, MVP permissions
        │   ├── res/
        │   │   └── values/
        │   │       ├── strings.xml
        │   │       └── themes.xml             # Dark splash/window background matching Color.kt
        │   └── java/dev/carloslira/cheguei/
        │       ├── ChegueiApp.kt              # @HiltAndroidApp + MapLibre.getInstance(this)
        │       ├── MainActivity.kt            # @AndroidEntryPoint + enableEdgeToEdge + ChegueiTheme
        │       ├── di/
        │       │   ├── DatabaseModule.kt      # Room ChegueiDatabase, AlarmDao, DataStore<Preferences>
        │       │   └── RepositoryModule.kt    # @Binds AlarmRepository -> AlarmRepositoryImpl
        │       ├── data/
        │       │   ├── local/
        │       │   │   ├── ChegueiDatabase.kt # @Database(entities = [AlarmEntity::class], version = 1)
        │       │   │   ├── AlarmEntity.kt     # @Entity(tableName = "location_alarms")
        │       │   │   ├── AlarmDao.kt        # Flow<List<AlarmEntity>>, upsert, setEnabled, deleteById
        │       │   │   ├── Converters.kt      # TriggerMode <-> String TypeConverter
        │       │   │   └── PreferencesDataStore.kt
        │       │   └── repository/
        │       │       ├── AlarmRepository.kt
        │       │       └── AlarmRepositoryImpl.kt
        │       ├── domain/model/
        │       │   ├── LocationAlarm.kt
        │       │   ├── TriggerMode.kt         # enum class TriggerMode { ENTER, EXIT }
        │       │   └── MonitorState.kt        # Sealed interface: Idle, Monitoring, Triggered
        │       ├── service/
        │       │   └── MonitorStateHolder.kt  # @Singleton MutableStateFlow<MonitorState>
        │       └── ui/
        │           ├── theme/
        │           │   ├── Color.kt           # Fixed night-friendly Dark palette (D-05)
        │           │   ├── Type.kt
        │           │   └── Theme.kt           # ChegueiTheme (darkColorScheme only, dynamicColor = false)
        │           └── home/
        │               ├── HomeUiState.kt
        │               ├── HomeViewModel.kt   # @HiltViewModel
        │               ├── HomeScreen.kt      # Scaffold + ActiveMonitorCard + AlarmListItem + EmptyState + FAB
        │               └── ActiveMonitorCard.kt
        └── test/java/dev/carloslira/cheguei/
            ├── data/repository/AlarmRepositoryImplTest.kt
            ├── service/MonitorStateHolderTest.kt
            └── ui/home/HomeViewModelTest.kt
```

### Pattern 1: AGP 9.1.1 Built-in Kotlin + KSP + Hilt + Room Setup

**What:** AGP 9.1.1 includes built-in Kotlin (`2.2.10`). Applying `org.jetbrains.kotlin.android` or `kapt` causes a build error (and is blocked by `.claude/hooks/guardrails-check.sh`).
**When to use:** Root `build.gradle.kts` and `app/build.gradle.kts`.
- In `gradle.properties`, include `android.useAndroidX=true` and `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`. Do **NOT** add `android.builtInKotlin` or `android.newDsl` or `android.disallowKotlinSourceSets=false` [CITED: `agp-9-upgrade` skill].
- In `app/build.gradle.kts`, enable `buildFeatures { compose = true; buildConfig = true }` so `BuildConfig.DEBUG` is generated for Phase 4.
- Configure Room schema export cleanly via `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`.
- Configure `compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }` (matching installed JDK 17).

### Pattern 2: Multi-Active Room Persistence (`D-03`)

**What:** `AlarmEntity` maps to `location_alarms` with all `FOUND-02` columns: `id`, `label`, `address`, `latitude`, `longitude`, `radiusMeters`, `triggerMode`, `isEnabled`, `gradualVolume`, `vibrationEnabled`, `createdAt`.
**Key rules:**
- `AlarmDao.observeAllAlarms()` queries `SELECT * FROM location_alarms ORDER BY is_enabled DESC, created_at DESC` so active alarms always appear first (`HOME-02`).
- `AlarmDao.setEnabled(id: Long, enabled: Boolean)` updates **only** the targeted row (`UPDATE location_alarms SET is_enabled = :enabled WHERE id = :id`). It must **never** disable other rows (`D-03` multi-active).
- `AlarmRepository` maps `AlarmEntity` ↔ `LocationAlarm` domain model so UI/domain layers never depend on Room annotations.

### Pattern 3: `MonitorStateHolder` for Multi-Active & >30s Weak Signal (`FOUND-03`, `D-03`, `HOME-04`)

**What:** `@Singleton` class holding `MutableStateFlow<MonitorState>(MonitorState.Idle)`.
**Multi-active fields:** To satisfy `D-03` cleanly across Phases 1–4, `MonitorState.Monitoring` should model:
- `nearestAlarmId: Long`
- `nearestAlarmLabel: String`
- `activeAlarmsCount: Int`
- `remainingMeters: Float`
- `isWeakSignal: Boolean = false` (true **only** when GPS signal has been weak/lost for `> 30_000 ms`, keeping `HOME-04` calm during brief GPS dips).
- In Phase 1 (before `LocationMonitorService` is implemented in Phase 3), if the user toggles an alarm ON while `MonitorStateHolder.state` is `Idle`, `HomeViewModel` can derive a fallback active summary from the enabled `LocationAlarm` list (showing the active alarm's nickname and `"Aguardando localização..."` / `"Monitoramento pronto"`) OR `MonitorStateHolder` can expose `Idle` while `HomeUiState` renders the active card for any enabled alarm. Showing the active highlight card whenever `activeAlarms.isNotEmpty()` (using `MonitorState.Monitoring` distance when available, and a calm `"Monitorando destino"` state when `MonitorState` is `Idle`) guarantees `HOME-01` is visibly testable in Phase 1!

### Pattern 4: Fixed Night-Friendly Material 3 Dark Theme (`D-05`)

**What:** `ChegueiTheme` uses a fixed `darkColorScheme(...)` with `dynamicColor = false`.
**Recommended Token Hierarchy (Agent's Discretion):**
- Background: `#0B0F14` (deep night slate, minimal OLED glare)
- Surface / Card: `#121821` and `#19222E` (`surfaceContainer`, `surfaceContainerHigh`)
- Primary Accent: `#5EC2E6` (calm cyan-blue for active radar, FAB, active switch track)
- On-Primary: `#003546`
- Secondary / Muted Accent: `#89B4C8`
- Text Primary: `#E6EDF3`
- Text Secondary / Address Subtitle: `#93A1B3`
- Discreet Weak-Signal Warning (`HOME-04`): `#E5A93C` (warm amber, low-saturation text/icon, no harsh red alarm banner)

### Anti-Patterns to Avoid
- **Swipe-to-delete on Home:** Explicitly forbidden by `D-04`; deletion belongs strictly inside Phase 2's `AlarmEditorSheet`.
- **Raw GPS telemetry on Home (`±4 m`, lat/lng, speed):** Explicitly out of scope (`HOME-01`, `REQUIREMENTS.md`). Format distances cleanly: `< 1000 m` → `"450 m"`, `>= 1000 m` → `"1.4 km"`.
- **Immediate GPS warning banner:** `HOME-04` requires >30s of weak/lost signal before showing the discreet warning.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Local SQLite & reactive queries | Raw `SQLiteOpenHelper` + manual cursors | Room `2.8.5` (`Flow<List<AlarmEntity>>`) | Compile-time SQL checks and automatic UI reactivity on table writes. |
| Key-value preference storage | `SharedPreferences` | DataStore Preferences `1.3.0` | Non-blocking coroutines, transactional `edit {}`, no `StrictMode` disk-read violations. |
| Dependency graph & ViewModel factories | Manual service locator / `ViewModelProvider.Factory` | Hilt `2.61` (`@HiltAndroidApp`, `@HiltViewModel`) | Compile-time graph validation across `Application`, `ViewModel`, and Phase 3 `Service`. |
| Radar pulse animation | `Handler` / `ValueAnimator` | Compose `rememberInfiniteTransition` + `animateFloat` | Lifecycle-aware, 60fps declarative animation that stops automatically when off-screen. |

## Common Pitfalls

### Pitfall 1: Applying `kotlin-android` or `kapt` with AGP 9.1.1
**What goes wrong:** Gradle sync fails because AGP 9.1.1 has built-in Kotlin enabled by default and `kapt` is incompatible. `.claude/hooks/guardrails-check.sh` also blocks writes containing `org.jetbrains.kotlin.android` or `kapt`.
**How to avoid:** Use only `com.android.application`, `org.jetbrains.kotlin.plugin.compose`, `com.google.devtools.ksp`, and `com.google.dagger.hilt.android` in `app/build.gradle.kts`.

### Pitfall 2: Missing `local.properties` or `gradlew` in Greenfield Workspace
**What goes wrong:** `ANDROID_HOME` is unset in the shell, and `gradle` is not on `PATH`, so running `./gradlew` fails unless bootstrapped.
**How to avoid:**
1. Create `local.properties` with `sdk.dir=/home/carloslira/Android/Sdk` (and ensure `local.properties` is in `.gitignore`).
2. Bootstrap the Gradle `9.3.1` wrapper using the locally cached distribution:
   `~/.gradle/wrapper/dists/gradle-9.3.1-bin/*/gradle-9.3.1/bin/gradle wrapper --gradle-version 9.3.1`
   (creates `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`).

### Pitfall 3: `MapLibre.getInstance(this)` Omitted in `ChegueiApp`
**What goes wrong:** Phase 2 crashes with `MapLibreConfigurationException` if `MapLibre.getInstance(this)` is not called in `Application.onCreate()`.
**How to avoid:** Call `MapLibre.getInstance(this)` inside `ChegueiApp.onCreate()` in Phase 1.

### Pitfall 4: Package Name Drift (`com.cheguei` vs `dev.carloslira.cheguei`)
**What goes wrong:** `ARCHITECTURE.md` used `com.cheguei` as an illustrative package, while `01-CONTEXT.md` D-01 locked `dev.carloslira.cheguei`.
**How to avoid:** Use `dev.carloslira.cheguei` everywhere (`namespace`, `applicationId`, `AndroidManifest.xml`, and all Kotlin package declarations).

### Pitfall 5: `HOME-03` Tap & FAB Navigation Before Phase 2 Exists
**What goes wrong:** Tapping `+` FAB or an alarm card in Phase 1 does nothing or crashes if `AlarmEditorSheet` isn't built yet.
**How to avoid:** Wire `HomeViewModel` with `onCreateAlarmClick()` / `onEditAlarmClick(alarmId)` state events and show a clean, non-crashing placeholder sheet or `Snackbar` (e.g., *"Editor de mapa disponível na próxima etapa"*) — or a minimal stub hook cleanly replaceable by `AlarmEditorSheet` in Phase 2.

## Code Examples

### `gradle/libs.versions.toml` (Core Entries)
```toml
[versions]
agp = "9.1.1"
kotlin = "2.2.10"
ksp = "2.3.16"
composeBom = "2026.12.00"
coreKtx = "1.20.0"
activityCompose = "1.13.1"
lifecycle = "2.11.1"
hilt = "2.61"
hiltCompose = "1.4.0"
room = "2.8.5"
datastore = "1.3.0"
coroutines = "1.11.0"
maplibre = "13.7.1"
junit = "4.13.2"
mockk = "1.14.13"
turbine = "1.2.1"
```

### `ChegueiApp.kt`
```kotlin
// Source: Context7 /websites/dagger_dev_hilt & /maplibre/maplibre-native
package dev.carloslira.cheguei

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.maplibre.android.MapLibre

@HiltAndroidApp
class ChegueiApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MapLibre.getInstance(this)
    }
}
```

### `AlarmEntity.kt` (`location_alarms` table)
```kotlin
// Source: Context7 /websites/developer_android_training_data-storage_room
package dev.carloslira.cheguei.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.carloslira.cheguei.domain.model.TriggerMode

@Entity(tableName = "location_alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    @ColumnInfo(name = "radius_meters")
    val radiusMeters: Int,
    @ColumnInfo(name = "trigger_mode")
    val triggerMode: TriggerMode,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "gradual_volume")
    val gradualVolume: Boolean,
    @ColumnInfo(name = "vibration_enabled")
    val vibrationEnabled: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
```

### `MonitorStateHolder.kt`
```kotlin
package dev.carloslira.cheguei.service

import dev.carloslira.cheguei.domain.model.MonitorState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MonitorStateHolder @Inject constructor() {
    private val _state = MutableStateFlow<MonitorState>(MonitorState.Idle)
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    fun update(newState: MonitorState) {
        _state.value = newState
    }

    fun reset() {
        _state.value = MonitorState.Idle
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `org.jetbrains.kotlin.android` + `kapt` | AGP 9.1.1 built-in Kotlin + KSP `2.3.16` | AGP 9.0+ | Faster builds; `kapt` and `kotlin-android` must be omitted. |
| `LocalBroadcastManager` | `@Singleton` `StateFlow` (`MonitorStateHolder`) | Deprecated in AndroidX | Type-safe, lifecycle-safe state sharing across Service & UI. |
| `SharedPreferences` | `PreferencesDataStore` (`1.3.0`) | Jetpack DataStore | Coroutine-native, zero main-thread I/O blocking. |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | Exact library patch versions (`composeBom = 2026.12.00`, `coreKtx = 1.20.0`, `activityCompose = 1.13.1`, `lifecycle = 2.11.1`, `room = 2.8.5`, `datastore = 1.3.0`, `ksp = 2.3.16`, `hiltCompose = 1.4.0`, `mockk = 1.14.13`) resolve cleanly from Google Maven / Maven Central in this environment. | Standard Stack | If a version is not yet published or differs by a patch, `./gradlew compileDebugKotlin` will report the exact available version; adjust `libs.versions.toml` accordingly. |
| A2 | Network access to Google Maven / Maven Central is available during Wave 1 build to download dependencies not already in `~/.gradle/caches`. | Environment Availability | If offline, only cached artifacts will resolve. |

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| JDK | AGP 9.1.1 / Gradle 9.3.1 | ✓ | `17.0.21.1` (OpenJDK) | — |
| Android SDK | `compileSdk = 36`, `buildTools = 36.0.0` | ✓ | `/home/carloslira/Android/Sdk` (`android-36`, `36.0.0`) | Set `sdk.dir` in `local.properties` (since `ANDROID_HOME` is unset) |
| Gradle `9.3.1` | Build runner & wrapper generation | ✓ (cached) | `~/.gradle/wrapper/dists/gradle-9.3.1-bin` | Generate `./gradlew` from cached dist (`gradle wrapper --gradle-version 9.3.1`) |
| Claude Guardrails Hooks | Automated compile & API checks | ✓ | `.claude/hooks/guardrails-check.sh`, `compile-check.sh` | — |

**Missing dependencies with no fallback:**
- None.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (`4.13.2`) + MockK (`1.14.13`) + Turbine (`1.2.1`) + `kotlinx-coroutines-test` (`1.11.0`) + Compose UI Test (`ui-test-junit4`) |
| Config file | `app/build.gradle.kts` (`testOptions { unitTests.isIncludeAndroidResources = false }`) |
| Quick run command | `./gradlew compileDebugKotlin` |
| Unit test command | `./gradlew testDebugUnitTest` |
| Full Phase 1 gate | `./gradlew compileDebugKotlin testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| FOUND-01 | Project compiles with AGP 9.1.1, built-in Kotlin, KSP, Hilt, Compose M3 Dark | build | `./gradlew compileDebugKotlin` | ❌ Wave 0/1 |
| FOUND-02 | `AlarmRepositoryImpl` maps `AlarmEntity` fields & preserves multi-active toggles | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ❌ Wave 1 |
| FOUND-03 | `MonitorStateHolder` emits `Idle` -> `Monitoring` -> `Idle` via `StateFlow` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.MonitorStateHolderTest"` | ❌ Wave 1 |
| HOME-01 | `HomeViewModel` exposes active monitoring card state & clean distance formatting (no `±4 m`) | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ Wave 1 |
| HOME-02 | Saved alarms sorted active-first; toggling one alarm preserves others (`multi-active`) | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ Wave 1 |
| HOME-03 | Tapping card or `+` FAB dispatches create/edit intent on `HomeViewModel` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ Wave 1 |
| HOME-04 | Discreet weak-signal warning shown only when `isWeakSignal == true` (>30s) | unit / UI | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ Wave 1 |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin` (also triggered automatically on `.kt` edits by `.claude/hooks/compile-check.sh`)
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** `./gradlew compileDebugKotlin testDebugUnitTest` green before `/gsd-verify-work`

### Wave 0 Gaps
- Greenfield repository: `app/src/test/java/dev/carloslira/cheguei/...` test files and `gradle/libs.versions.toml` do not exist yet and will be scaffolded in Phase 1 Wave 1.

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline-first local app; no user accounts or login |
| V3 Session Management | no | No remote sessions |
| V4 Access Control | no | Single-user local device app; `exported="false"` for internal services/receivers |
| V5 Input Validation | yes | Trim and bound alarm `label` / `address` inputs before Room persistence |
| V6 Cryptography | no | No sensitive credentials stored; standard Room SQLite & DataStore |

### Known Threat Patterns for Local Android App

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Unintended backup of local location history | Information Disclosure | Set `android:allowBackup="false"` in `AndroidManifest.xml` (or explicit `dataExtractionRules`) |
| Exported internal Android components | Elevation of Privilege | Keep `MainActivity` as the only `android:exported="true"` launcher component in Phase 1 |
| Cleartext HTTP traffic | Tampering / Info Disclosure | Rely on Android's default `usesCleartextTraffic="false"` (API 28+) for HTTPS OpenFreeMap tiles in Phase 2 |

## Sources

### Primary (HIGH/MEDIUM confidence)
- Context7 `/websites/dagger_dev_hilt` — Hilt `2.61` with KSP (`hilt-android`, `hilt-compiler`), `@HiltAndroidApp`, `@HiltViewModel`
- Context7 `/websites/developer_android_training_data-storage_room` — `@Entity`, `@Dao`, `Flow<List<...>>`, `@Database`
- Context7 `/websites/developer_android_topic_libraries_architecture_datastore` — `preferencesDataStore`, `data.map`, `updateData` / `edit`
- Context7 `/maplibre/maplibre-native` — `MapLibre.getInstance(context)` initialization
- `.agents/skills/agp-9-upgrade/SKILL.md` & `references/ksp-kapt.md`, `references/buildconfig.md` — AGP 9 built-in Kotlin & KSP rules
- Local filesystem probes — JDK `17.0.21.1`, `/home/carloslira/Android/Sdk` (`android-36`, `build-tools/36.0.0`), `~/.gradle/wrapper/dists/gradle-9.3.1-bin`

## Metadata

**Confidence breakdown:**
- Standard stack: MEDIUM — versions aligned with `STACK.md` & Context7 docs; live Maven resolution pending first `./gradlew` run
- Architecture: HIGH — all boundaries (`dev.carloslira.cheguei`, `multi-active`, Room + DataStore + `MonitorStateHolder`) locked and verified
- Pitfalls: HIGH — verified against `.claude/hooks/guardrails-check.sh`, `agp-9-upgrade` skill, and local environment probes

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days for stable architecture/stack)
