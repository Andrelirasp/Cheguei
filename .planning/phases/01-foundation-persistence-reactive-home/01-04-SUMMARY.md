---
phase: 01-foundation-persistence-reactive-home
plan: 04
subsystem: database
tags: [datastore, repository, hilt, stateflow, mockk, turbine]

requires:
  - phase: 01-foundation-persistence-reactive-home
    provides: Room AlarmDao/AlarmEntity, DataStore<Preferences> provider, LocationAlarm and MonitorState domain models (01-03)
provides:
  - PreferencesDataStore for user preferences (default radius, battery prompt dismissal, volume/vibration defaults)
  - AlarmRepository interface and AlarmRepositoryImpl with label/address sanitization and multi-active toggling
  - Hilt RepositoryModule binding AlarmRepository
  - "@Singleton MonitorStateHolder exposing StateFlow<MonitorState>"
affects: [01-05, 02-maplibre-modal-editor, 03-location-engine]

actuals:
  tokens: 4093
  tasks: 2
  commits: 2
plan_head_before: 36985f1daca71767838afa57bef73992e20864cd
plan_head_after: 5d8c0f2a88ccb7616491b06a7a32246cd7fb1a5c
commits: 2

tech-stack:
  added: []
  patterns:
    - "Repository boundary sanitization (trim + UTF-16 take(60)/take(200) + non-blank label requirement)"
    - "Singleton StateFlow holder (MonitorStateHolder) replacing deprecated LocalBroadcastManager"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt
    - app/src/main/java/dev/carloslira/cheguei/di/RepositoryModule.kt
    - app/src/main/java/dev/carloslira/cheguei/service/MonitorStateHolder.kt
    - app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt
    - app/src/test/java/dev/carloslira/cheguei/service/MonitorStateHolderTest.kt
  modified: []

key-decisions:
  - "Enforced label (<= 60 chars, non-blank) and address (<= 200 chars) sanitization inside AlarmRepositoryImpl.upsert before Room persistence"
  - "Bound AlarmRepository to AlarmRepositoryImpl via @Binds in RepositoryModule"

patterns-established:
  - "Repository input sanitization: trim and bound user/geocoder strings at the repository boundary before persistence"
  - "StateFlow state bridge: @Singleton MonitorStateHolder exposes asStateFlow() with update() and reset()"

requirements-completed: [FOUND-02, FOUND-03]

coverage:
  - id: D1
    description: "AlarmRepositoryImpl trims and bounds label (<= 60 chars, rejecting blank) and address (<= 200 chars) and delegates multi-active setEnabled without disabling other alarms"
    requirement: FOUND-02
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "PreferencesDataStore persists defaultRadiusMeters, batteryPromptDismissed, gradualVolumeDefault, and vibrationDefault via DataStore Preferences"
    requirement: FOUND-02
    verification:
      - kind: unit
        ref: "./gradlew testDebugUnitTest --tests dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"
        status: pass
    human_judgment: false
  - id: D3
    description: "Singleton MonitorStateHolder exposes reactive StateFlow<MonitorState> (Idle, Monitoring, Triggered) without LocalBroadcastManager"
    requirement: FOUND-03
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/service/MonitorStateHolderTest.kt"
        status: pass
    human_judgment: false

duration: 2min
completed: 2026-12-29
status: complete
---

# Phase 1 Plan 04: Repository, DataStore Preferences & MonitorStateHolder Summary

**Implemented sanitized `AlarmRepositoryImpl`, `PreferencesDataStore`, Hilt `RepositoryModule`, and `@Singleton MonitorStateHolder` with passing JVM unit tests.**

## Performance

- **Duration:** 2 min
- **Started:** 2026-12-29T15:14:52Z
- **Completed:** 2026-12-29T15:16:17Z
- **Tasks:** 2
- **Files modified:** 7

## Accomplishments
- Implemented `PreferencesDataStore` wrapping `DataStore<Preferences>` with typed flows and suspend setters for `defaultRadiusMeters` (default 500), `batteryPromptDismissed`, `gradualVolumeDefault`, and `vibrationDefault`.
- Implemented `AlarmRepository` and `AlarmRepositoryImpl` with entity/domain mapping, UTF-16 trimming/bounding (`label <= 60` non-blank, `address <= 200`), and multi-active `setEnabled` delegation, bound via `RepositoryModule`.
- Implemented `@Singleton MonitorStateHolder` exposing `StateFlow<MonitorState>` (`Idle`, `Monitoring`, `Triggered`) with `update()` and `reset()`.
- Verified both `AlarmRepositoryImplTest` and `MonitorStateHolderTest` via `./gradlew testDebugUnitTest`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement PreferencesDataStore, AlarmRepositoryImpl with input sanitization, and unit tests** - `9f44734` (feat)
2. **Task 2: Implement @Singleton MonitorStateHolder and MonitorStateHolderTest** - `5d8c0f2` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` - Typed DataStore Preferences wrapper
- `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt` - Alarm persistence interface
- `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` - Sanitized repository implementation and mappers
- `app/src/main/java/dev/carloslira/cheguei/di/RepositoryModule.kt` - Hilt `@Binds` module for `AlarmRepository`
- `app/src/main/java/dev/carloslira/cheguei/service/MonitorStateHolder.kt` - `@Singleton` `StateFlow<MonitorState>` holder
- `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` - MockK + Coroutines unit tests for repository
- `app/src/test/java/dev/carloslira/cheguei/service/MonitorStateHolderTest.kt` - Turbine unit tests for `MonitorStateHolder`

## Decisions Made
- Enforced `label` (`<= 60` chars, non-blank) and `address` (`<= 200` chars) sanitization inside `AlarmRepositoryImpl.upsert` before Room persistence.
- Bound `AlarmRepository` to `AlarmRepositoryImpl` via `@Binds` in `RepositoryModule`.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Repository, DataStore preferences, and `MonitorStateHolder` are ready for `HomeViewModel` and `HomeScreen` in `01-05-PLAN.md`.

## Self-Check: PASSED
- All 7 created files verified on disk.
- Commits `9f44734` and `5d8c0f2` verified in `HEAD`.
- `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest" --tests "dev.carloslira.cheguei.service.MonitorStateHolderTest"` exited 0.

---
*Phase: 01-foundation-persistence-reactive-home*
*Completed: 2026-12-29*
