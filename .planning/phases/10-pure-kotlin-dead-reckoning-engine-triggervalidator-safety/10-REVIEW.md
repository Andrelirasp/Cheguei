---
phase: 10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety
reviewed: 2026-12-30T02:57:00Z
depth: standard
files_reviewed: 6
files_reviewed_list:
  - app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt
  - app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt
  - app/src/test/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimatorTest.kt
  - app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt
findings:
  critical: 0
  warning: 3
  info: 1
  total: 4
  necessity: 0
status: issues_found
---

# Phase 10: Code Review Report

**Reviewed:** 2026-12-30T02:57:00Z
**Depth:** standard
**Files Reviewed:** 6
**Status:** issues_found

## Summary

Reviewed the Phase 10 pure-Kotlin dead-reckoning engine, spherical projection helpers, `TriggerValidator` DR safety isolation, and their JVM unit tests (`753e1c6..c51cd61`).

The core spherical kinematics (`GeoUtils.bearingDegrees`, `GeoUtils.destinationPoint`), ZUPT stationary clamping over the 2.5s linear-acceleration variance window, 120s / 2000m expiration caps, and `TriggerValidator` synthetic-fix isolation (`0.4R` + 3-hit `ENTER`, `EXIT` suppression, and post-tunnel GPS recovery) are well-structured and verified by unit tests (`./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` passes).

No critical/blocker issues were found. Three edge-case robustness warnings and one informational math guard were identified around IEEE-754 `NaN`/non-finite input handling and non-monotonic `step()` timestamps.

## Narrative Findings (AI reviewer)

## Warnings

### WR-01: Non-finite (`NaN`/`Infinity`) inputs in `DeadReckoningEstimator.anchor()` bypass `coerceAtLeast` and poison estimator state

**File:** `app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt:43-64`
**Issue:** In Kotlin, `Float.NaN.coerceAtLeast(0f)` and `Float.NaN.coerceAtLeast(1f)` evaluate to `Float.NaN` because `NaN < x` is `false`. Additionally, `anchor()` does not validate `GeoUtils.isValidCoordinate(lat, lng)` or `bearingDegrees.isFinite()`. If anchored with `speedMps = Float.NaN`, `stepMeters` becomes `Double.NaN`, which bypasses `distanceTraveledMeters + stepMeters > MAX_DISTANCE_METERS` (`NaN > 2000.0` is `false`) and emits `LocationFix` with `accuracyMeters = Float.NaN`. Non-finite coordinates or bearings similarly propagate `NaN` through `GeoUtils.destinationPoint()`.
**Fix:**
```kotlin
fun anchor(
    lat: Double,
    lng: Double,
    accuracyMeters: Float,
    speedMps: Float,
    bearingDegrees: Double,
    elapsedRealtimeNanos: Long,
) {
    if (
        !GeoUtils.isValidCoordinate(lat, lng) ||
        !accuracyMeters.isFinite() ||
        !speedMps.isFinite() ||
        !bearingDegrees.isFinite()
    ) {
        reset()
        return
    }
    isAnchored = true
    currentLat = lat
    currentLng = lng
    anchorElapsedNanos = elapsedRealtimeNanos
    lastStepElapsedNanos = elapsedRealtimeNanos
    baseAccuracyMeters = accuracyMeters.coerceAtLeast(1f)
    currentAccuracyMeters = baseAccuracyMeters
    anchoredSpeedMps = speedMps.coerceAtLeast(0f)
    currentBearingDegrees = normalizeBearing(bearingDegrees)
    distanceTraveledMeters = 0.0
    isExpired = false
    accelSamples.clear()
    isZuptStationary = false
}
```

### WR-02: Non-monotonic `step()` timestamp moves `lastStepElapsedNanos` backward and double-counts distance

**File:** `app/src/main/java/dev/carloslira/cheguei/domain/location/DeadReckoningEstimator.kt:125,143`
**Issue:** In `step(nowElapsedNanos)`, `dtSeconds` clamps negative deltas with `(nowElapsedNanos - lastStepElapsedNanos).coerceAtLeast(0L)` when `anchorElapsedNanos <= nowElapsedNanos < lastStepElapsedNanos`, so the current step does not move backward. However, line 143 unconditionally assigns `lastStepElapsedNanos = nowElapsedNanos`, moving the reference clock backward. On the next forward step `t3 > t2 > t1`, `dtSeconds` integrates `(t3 - t1)` instead of `(t3 - t2)`, double-counting distance traveled during `[t1, t2]`.
**Fix:**
```kotlin
lastStepElapsedNanos = maxOf(lastStepElapsedNanos, nowElapsedNanos)
```

### WR-03: `TriggerValidator.evaluate()` accepts `NaN` `accuracyMeters` and non-finite coordinates

**File:** `app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt:50-53`
**Issue:** The guard `if (!fix.hasAccuracy || fix.accuracyMeters <= 0f || fix.accuracyMeters > MAX_ACCURACY_METERS)` evaluates to `false` when `fix.accuracyMeters` is `Float.NaN`, because all IEEE-754 comparisons against `NaN` return `false`. Likewise, `fix.latitude` and `fix.longitude` are not validated with `GeoUtils.isValidCoordinate()`. A `NaN` real GPS fix bypasses accuracy rejection, bypasses the `speedMps > MAX_SPEED_METERS_PER_SECOND` check (`NaN > 50.0` is `false`), and overwrites `lastAcceptedGpsFix` with `NaN` coordinates—causing the next valid GPS fix within `< 10s` to compute `distanceMeters = NaN` and bypass speed-jump protection.
**Fix:**
```kotlin
if (!GeoUtils.isValidCoordinate(fix.latitude, fix.longitude)) {
    return ValidationResult.Rejected
}

if (!fix.hasAccuracy || !fix.accuracyMeters.isFinite() || fix.accuracyMeters <= 0f || fix.accuracyMeters > MAX_ACCURACY_METERS) {
    return ValidationResult.Rejected
}
```

## Info

### IN-01: `GeoUtils.destinationPoint()` does not guard `Double.NaN` or non-finite inputs

**File:** `app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt:82-88`
**Issue:** `if (distanceMeters <= 0.0) return lat to lng` evaluates to `false` when `distanceMeters` is `Double.NaN`, propagating `NaN` through spherical trigonometry.
**Fix:** Guard with `if (!distanceMeters.isFinite() || distanceMeters <= 0.0 || !isValidCoordinate(lat, lng) || !bearingDegrees.isFinite()) return lat to lng`.

---

_Reviewed: 2026-12-30T02:57:00Z_
_Reviewer: the agent (gsd-code-reviewer)_
_Depth: standard_
