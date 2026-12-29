---
phase: 01-foundation-persistence-reactive-home
plan: 03
subsystem: database
tags: [room-2.8.5, hilt-2.61, datastore-1.3.0, ksp-2.3.16, domain-models, sqlite]

requires:
  - phase: 01-02
    provides: "ChegueiApp (@HiltAndroidApp), app/build.gradle.kts with Room KSP schemaLocation, and compileSdk 36 aligned libs.versions.toml"
provides:
  - "Pure-Kotlin domain models: TriggerMode (ENTER/EXIT), LocationAlarm, and MonitorState (Idle, Monitoring, Triggered)"
  - "Room location_alarms table schema (AlarmEntity, Converters, ChegueiDatabase v1) with exported schema 1.json"
  - "AlarmDao with active-first reactive query (is_enabled DESC, created_at DESC, id DESC) and targeted setEnabled"
  - "Hilt DatabaseModule providing ChegueiDatabase, AlarmDao, and DataStore<Preferences>"
affects:
  - 01-04-PLAN.md
  - 01-05-PLAN.md
  - 02-maplibre-modal-editor
  - 03-location-engine

actuals:
  tokens: 2614
  tasks: 2
  commits: 2
plan_head_before: fbe3dfea2cba48222bcad9a629e54b7c61c8d4cc
plan_head_after: 3be85b9cdd6f55c827d8c62ec804fe7b646f1019

tech-stack:
  added:
    - "Room 2.8.5 (@Entity, @Dao, @Database, @TypeConverter, KSP schema export)"
    - "DataStore Preferences 1.3.0 (PreferenceDataStoreFactory)"
  patterns:
    - "Pure-Kotlin domain models decoupled from Room entity annotations"
    - "Deterministic active-first DAO ordering: ORDER BY is_enabled DESC, created_at DESC, id DESC"
    - "Multi-active targeted toggle: UPDATE location_alarms SET is_enabled = :enabled WHERE id = :id (D-03)"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/model/TriggerMode.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/Converters.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt
    - app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt
    - app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/1.json
  modified: []

key-decisions:
  - "Added deterministic id DESC tie-breaker to AlarmDao.observeAllAlarms() (is_enabled DESC, created_at DESC, id DESC) so equal timestamps sort consistently"
  - "Tracked exported Room schema 1.json in app/schemas/ for future migration verification"

patterns-established:
  - "Room queries use parameterized bindings exclusively (no raw SQL concatenation)"
  - "DataStore<Preferences> backed by cheguei_preferences.preferences_pb provided via Hilt @Singleton"

requirements-completed:
  - FOUND-02

coverage:
  - id: D1
    description: "Pure-Kotlin domain models (TriggerMode, LocationAlarm, MonitorState) compile with multi-active Monitoring fields."
    requirement: FOUND-02
    verification:
      - kind: other
        ref: "./gradlew compileDebugKotlin"
        status: pass
    human_judgment: false
  - id: D2
    description: "Room location_alarms schema, active-first AlarmDao, ChegueiDatabase with exported schema 1.json, and Hilt DatabaseModule compile cleanly."
    requirement: FOUND-02
    verification:
      - kind: other
        ref: "./gradlew compileDebugKotlin"
        status: pass
    human_judgment: false

duration: 1min
completed: 2026-12-29
status: complete
---

# Phase 1 Plan 3: Domain Models & Room Persistence Summary

**Pure-Kotlin domain models (`TriggerMode`, `LocationAlarm`, `MonitorState`), Room `location_alarms` schema with exported `1.json`, active-first `AlarmDao`, and Hilt `DatabaseModule` providing Room and `DataStore<Preferences>`**

## Performance

- **Duration:** 1 min
- **Started:** 2026-12-29T15:13:20Z
- **Completed:** 2026-12-29T15:14:09Z
- **Tasks:** 2
- **Files modified:** 9 (created)

## Accomplishments
- Defined `TriggerMode` (`ENTER`/`EXIT`), `LocationAlarm`, and `MonitorState` (`Idle`, `Monitoring` with `nearestAlarmId`, `nearestAlarmLabel`, `activeAlarmsCount`, `remainingMeters`, `isWeakSignal`, and `Triggered`).
- Implemented Room `AlarmEntity` (`location_alarms`), `Converters` (`TriggerMode` <-> `String`), `AlarmDao` (`observeAllAlarms()` ordered `is_enabled DESC, created_at DESC, id DESC`, `getById`, `upsert`, targeted `setEnabled`, `deleteById`), and `ChegueiDatabase` (v1, `exportSchema = true`).
- Implemented Hilt `@Singleton` `DatabaseModule` providing `ChegueiDatabase`, `AlarmDao`, and `DataStore<Preferences>` (`cheguei_preferences.preferences_pb`), verified via KSP schema generation (`1.json`) and `./gradlew compileDebugKotlin`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Define domain models TriggerMode, LocationAlarm, and MonitorState** - `4c475b2` (feat)
2. **Task 2: Implement Room location_alarms entity, DAO, ChegueiDatabase, and Hilt DatabaseModule** - `3be85b9` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/domain/model/TriggerMode.kt` - `ENTER`/`EXIT` trigger enum
- `app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt` - Pure-Kotlin alarm domain model
- `app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt` - Sealed interface for monitoring state (`Idle`, `Monitoring`, `Triggered`)
- `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt` - Room entity for `location_alarms` table
- `app/src/main/java/dev/carloslira/cheguei/data/local/Converters.kt` - Room `TypeConverter` for `TriggerMode`
- `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` - Reactive Room DAO with active-first query and targeted `setEnabled`
- `app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt` - Room database v1 with schema export
- `app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt` - Hilt `@Singleton` providers for Room and DataStore
- `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/1.json` - Exported Room v1 schema

## Decisions Made
- Added `id DESC` tie-breaker to `AlarmDao.observeAllAlarms()` (`ORDER BY is_enabled DESC, created_at DESC, id DESC`) for deterministic ordering on equal timestamps.
- Committed exported Room schema `1.json` so future schema migrations have a tracked baseline.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Room schema, DAO, domain models, and Hilt `DatabaseModule` are ready for `01-04-PLAN.md` (`PreferencesDataStore`, `AlarmRepositoryImpl`, `MonitorStateHolder`, `RepositoryModule`) and `01-05-PLAN.md` (`HomeViewModel` & `HomeScreen`).

---
*Phase: 01-foundation-persistence-reactive-home*
*Completed: 2026-12-29*

## Self-Check: PASSED
- All 9 created files verified present on disk.
- Task commits `4c475b2` and `3be85b9` verified in `HEAD`.
