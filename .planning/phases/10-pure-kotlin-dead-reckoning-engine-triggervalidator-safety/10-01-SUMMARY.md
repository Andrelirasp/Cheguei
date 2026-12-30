---
phase: 10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety
plan: 01
subsystem: domain-location
tags: [dead-reckoning, geo-utils, trigger-validator, zupt, pure-kotlin, jvm-tests]
requires: []
provides:
  - "GeoUtils.bearingDegrees and GeoUtils.destinationPoint spherical math helpers"
  - "DeadReckoningEstimator pure-Kotlin velocity-anchored state machine with ZUPT and 120s/2000m caps"
  - "TriggerValidator DR isolation (isEstimated, 0.4R + 3-hit ENTER, EXIT suppression, post-tunnel GPS recovery)"
affects:
  - app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt
tech-stack:
  added: []
  patterns:
    - "Pure-Kotlin spherical kinematics decoupled from Android SensorManager"
    - "Sliding-window linear acceleration variance ZUPT clamping"
    - "Synthetic vs. GPS fix isolation in TriggerValidator"
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimatorTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt
decisions:
  - "Keep DeadReckoningEstimator pure-Kotlin with relative yaw deltas and ZUPT variance clamping over 2.5s window"
  - "Isolate lastAcceptedGpsFix exclusively for !fix.isEstimated and bypass >50 m/s speed-jump check after >=10s tunnel gaps or intervening DR fixes"
requirements-completed: [LOC-V2-01, LOC-V2-02]
status: complete
commits: 3
plan_head_before: bef5deed53a289d38a61613c3062d3951964e867
plan_head_after: c51cd61df45761b6ecaa192ecdf26e752a1b2be9
actuals:
  tokens: 7625
  tasks: 3
  commits: 3
duration: ~2m
completed: 2026-12-30
---

# Phase 10 Plan 01: Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety Summary

**Pure-Kotlin spherical dead-reckoning engine with ZUPT stationary clamping, 120s/2000m hard caps, and TriggerValidator synthetic-fix isolation with post-tunnel GPS recovery.**

## Performance

- **Duration:** ~2m
- **Completed:** 2026-12-30
- **Tasks:** 3
- **Files modified:** 6

## Accomplishments
- Added `GeoUtils.bearingDegrees()` and `GeoUtils.destinationPoint()` using `EARTH_RADIUS_METERS` (`6_371_000.0`) in pure Kotlin, verified with cardinal azimuth and round-trip tests in `GeoUtilsTest`.
- Implemented `DeadReckoningEstimator` with GPS velocity anchoring, relative yaw delta updates (`updateHeadingDelta`), ZUPT stationary clamping when `TYPE_LINEAR_ACCELERATION` magnitude variance over `ZUPT_WINDOW_NANOS` (`2.5s`, `MIN_ZUPT_SAMPLES = 5`) falls below `0.15`, monotonic `estimatedAccuracyMeters` growth (`0.5f` m/s drift), and permanent expiration past `MAX_DURATION_MS = 120_000L` or `MAX_DISTANCE_METERS = 2_000.0`.
- Hardened `TriggerValidator` with `LocationFix(isEstimated: Boolean = false)`, `lastAcceptedGpsFix` isolation, `TriggerMode.EXIT` suppression on estimated fixes, `0.4 * radiusMeters` + `3` consecutive hit gating for estimated `TriggerMode.ENTER`, and clean post-tunnel real GPS recovery after `>= 10s` gaps or intervening DR fixes.
- Verified full compilation and JVM unit test suite via `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Tracer slice across GeoUtils, DeadReckoningEstimator, and TriggerValidator** - `753e1c6` (`feat(10-01): wire tracer slice for GeoUtils, DeadReckoningEstimator, and TriggerValidator`)
2. **Task 2: Complete DeadReckoningEstimator kinematics and GeoUtils tests** - `b130121` (`feat(10-01): complete DeadReckoningEstimator kinematics and GeoUtils tests`)
3. **Task 3: Harden TriggerValidator for DR safety isolation and post-tunnel GPS recovery** - `c51cd61` (`feat(10-01): harden TriggerValidator for DR safety isolation and post-tunnel recovery`)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt` - Added `bearingDegrees` and `destinationPoint`
- `app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt` - New pure-Kotlin DR state machine
- `app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt` - Added `isEstimated` isolation, DR `ENTER`/`EXIT` gating, and post-tunnel recovery
- `app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt` - Added spherical projection unit tests
- `app/src/test/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimatorTest.kt` - Added kinematics, ZUPT, yaw delta, and expiration tests
- `app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt` - Added DR safety isolation and post-tunnel GPS recovery tests

## Decisions Made
- Pruned stale ZUPT samples in `DeadReckoningEstimator.step()` when `nowElapsedNanos - lastSample > ZUPT_WINDOW_NANOS` so an outdated stationary window cannot keep clamping motion indefinitely if sensor callbacks pause.
- Tracked `sawEstimatedFixSinceLastGps` in `TriggerValidator` alongside `POST_TUNNEL_GAP_SECONDS = 10.0` so real GPS recovery at tunnel exit succeeds even when DR kept running up to <10s before GPS reacquisition.

## Deviations from Plan

None - plan executed exactly as written.

## Known Stubs

None.

## Threat Flags

None - all trust boundaries (`DeadReckoningEstimator -> TriggerValidator` and post-tunnel GPS recovery) are covered by the plan's threat register mitigations (`T-10-01`, `T-10-02`, `T-10-03`).

## Self-Check: PASSED

- `GeoUtils.kt`, `DeadReckoningEstimator.kt`, `TriggerValidator.kt`, `GeoUtilsTest.kt`, `DeadReckoningEstimatorTest.kt`, `TriggerValidatorTest.kt`: FOUND
- Commits `753e1c6`, `b130121`, `c51cd61`: FOUND
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`: PASSED
