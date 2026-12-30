---
phase: 10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety
fixed_at: 2026-12-30T02:58:00Z
review_path: .planning/phases/10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety/10-REVIEW.md
iteration: 1
findings_in_scope: 4
fixed: 4
skipped: 0
status: all_fixed
---

# Phase 10: Code Review Fix Report

**Fixed at:** 2026-12-30T02:58:00Z
**Source review:** `.planning/phases/10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety/10-REVIEW.md`
**Iteration:** 1
**Verification environment:** Main checkout (`/home/carloslira/Projetos/Cheguei`) — `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` passed (`BUILD SUCCESSFUL`).

**Summary:**
- Findings in scope: 4 (`WR-01`, `WR-02`, `WR-03`, `IN-01`)
- Fixed: 4
- Skipped: 0

## Fixed Issues

### WR-01: Non-finite (`NaN`/`Infinity`) inputs in `DeadReckoningEstimator.anchor()` bypass `coerceAtLeast` and poison estimator state

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt`, `app/src/test/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimatorTest.kt`
**Commit:** `3559445`
**Applied fix:** Added upfront guard validating `GeoUtils.isValidCoordinate(lat, lng)`, `accuracyMeters.isFinite()`, `speedMps.isFinite()`, and `bearingDegrees.isFinite()`, calling `reset()` and returning early on invalid inputs. Added regression unit test.

### WR-02: Non-monotonic `step()` timestamp moves `lastStepElapsedNanos` backward and double-counts distance

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt`, `app/src/test/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimatorTest.kt`
**Commit:** `3559445`
**Applied fix:** Changed `lastStepElapsedNanos = nowElapsedNanos` to `lastStepElapsedNanos = maxOf(lastStepElapsedNanos, nowElapsedNanos)` so out-of-order timestamps never move the reference clock backward. Added regression unit test.

### WR-03: `TriggerValidator.evaluate()` accepts `NaN` `accuracyMeters` and non-finite coordinates

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt`, `app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt`
**Commit:** `3559445`
**Applied fix:** Added `GeoUtils.isValidCoordinate(fix.latitude, fix.longitude)` and `!fix.accuracyMeters.isFinite()` rejection checks at the top of `evaluate()`. Added regression unit test verifying `lastAcceptedGpsFix` is not poisoned.

### IN-01: `GeoUtils.destinationPoint()` does not guard `Double.NaN` or non-finite inputs

**Files modified:** `app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt`, `app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt`
**Commit:** `3559445`
**Applied fix:** Guarded `!distanceMeters.isFinite() || distanceMeters <= 0.0 || !isValidCoordinate(lat, lng) || !bearingDegrees.isFinite()` to return `lat to lng` without propagating `NaN` through spherical math. Added regression unit test.

---

_Fixed: 2026-12-30T02:58:00Z_
_Fixer: the agent (gsd-code-fixer)_
_Iteration: 1_
