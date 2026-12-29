---
phase: 03-adaptive-background-location-engine
plan: 01
subsystem: location-engine
tags: [play-services-location, polling-policy, trigger-validator, room, unit-tests]
status: complete
requirements-completed: [LOC-01, LOC-02, LOC-03]
requires:
  - phase: 01-foundation-persistence-reactive-home
    provides: Room AlarmDao, AlarmRepository, LocationAlarm model
  - phase: 02-modal-map-editor-geo-math
    provides: GeoUtils.distanceMeters
provides:
  - play-services-location 21.4.0 and kotlinx-coroutines-play-services 1.11.0 dependencies
  - AlarmRepository.disableAll() for atomic deactivation of active alarms
  - PollingPolicy and PollingTier for distance-adaptive polling with 200m upward hysteresis
  - TriggerValidator for monotonic freshness, accuracy, speed, and 2-hit ENTER/EXIT confirmation
affects: [03-02, 03-03, location-monitor-service]
tech-stack:
  added:
    - com.google.android.gms:play-services-location:21.4.0
    - org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0
  patterns:
    - Pure-Kotlin domain location policy and validator decoupled from Android Location for JVM unit tests
    - Monotonic elapsedRealtimeNanos freshness validation and per-alarm hit counters
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/location/PollingPolicy.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt
  modified:
    - gradle/libs.versions.toml
    - app/build.gradle.kts
    - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt
key-decisions:
  - "Applied 200m upward hysteresis on PollingPolicy (1,200m NEAR->MEDIUM, 5,200m MEDIUM->FAR) to prevent boundary oscillation."
  - "Decoupled TriggerValidator via LocationFix and injected monotonic clock lambda so all freshness, accuracy, speed, and 2-hit rules run on JVM."
metrics:
  duration: 2m 25s
  completed: 2026-12-29
commits: 2
plan_head_before: e0389a46e35ba1c58ecbec90870d73e406b319be
plan_head_after: 0e1e480ba5f904c2b218548ea056cee02d2e62b0
actuals:
  tokens: 5949
  tasks: 2
  commits: 2
---

# Phase 03 Plan 01: Location Dependencies, Atomic Disable, PollingPolicy & TriggerValidator Summary

**Wired Play Services Location `21.4.0`, atomic `AlarmRepository.disableAll()`, distance-adaptive `PollingPolicy` with 200m upward hysteresis, and pure-Kotlin `TriggerValidator` with monotonic freshness, accuracy, speed, and 2-hit `ENTER`/`EXIT` confirmation.**

## Performance

- **Duration:** 2m 25s
- **Tasks:** 2/2 completed
- **Files created:** 4
- **Files modified:** 5

## Accomplishments

- Added `play-services-location:21.4.0` and `kotlinx-coroutines-play-services:1.11.0` to `gradle/libs.versions.toml` and `app/build.gradle.kts`, compiling cleanly under AGP 9.1.1.
- Added atomic `disableAll()` to `AlarmDao`, `AlarmRepository`, and `AlarmRepositoryImpl` so the monitoring notification's stop action can disable all active alarms in Room in one query.
- Implemented `PollingTier` (`FAR`: 45s/30s balanced, `MEDIUM`: 12s/10s high accuracy, `NEAR`: 2.5s/2s high accuracy) and `PollingPolicy` with `ENTER`/`EXIT` perimeter-edge distance and 200m upward hysteresis (`PollingPolicyTest`: 7/7 passed).
- Implemented `TriggerValidator`, `LocationFix`, and `ValidationResult` enforcing monotonic age (`<= 15s` via `elapsedRealtimeNanos`), global/per-alarm accuracy (`<= 100f` and `<= radiusMeters / 2f`), impossible speed (`<= 50 m/s`), and 2 consecutive valid hits per alarm (`TriggerValidatorTest`: 8/8 passed).

## Task Commits

1. **Task 1: Add Play Services Location dependency, AlarmRepository.disableAll(), and adaptive PollingPolicy** — `a6aeff4` (`feat(03-01): add location dependencies, AlarmRepository.disableAll, and PollingPolicy`)
2. **Task 2: Implement pure-Kotlin TriggerValidator with freshness, accuracy, speed, and 2-hit confirmation** — `0e1e480` (`feat(03-01): implement TriggerValidator with freshness, accuracy, speed, and 2-hit confirmation`)

## Verification Results

- `./gradlew compileDebugKotlin`: `BUILD SUCCESSFUL`
- `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.*"`: `BUILD SUCCESSFUL`
  - `PollingPolicyTest`: 7 tests, 0 failures, 0 skipped, 0 errors
  - `TriggerValidatorTest`: 8 tests, 0 failures, 0 skipped, 0 errors

## Deviations from Plan

None - plan executed exactly as written.

## Self-Check: PASSED

- Created files verified on disk: `PollingPolicy.kt`, `TriggerValidator.kt`, `PollingPolicyTest.kt`, `TriggerValidatorTest.kt`.
- Task commits verified in git history: `a6aeff4`, `0e1e480`.
