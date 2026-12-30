# Phase 10: Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Deliver the pure-Kotlin dead-reckoning domain engine (`LOC-V2-01`) and `TriggerValidator` safety isolation (`LOC-V2-02`) without Android framework dependencies (except existing `SystemClock.elapsedRealtimeNanos` default lambda) or new Gradle dependencies.

</domain>

<decisions>
## Implementation Decisions

### Decided autonomously
- [Geo Math] Q: "Which spherical projection helpers should be added to `GeoUtils`?" → Selected: "Add pure-Kotlin `bearingDegrees(lat1, lng1, lat2, lng2)` and `destinationPoint(lat, lng, distanceMeters, bearingDegrees)` using WGS-84/Earth mean radius `6_371_000.0` m" — local pure-Kotlin functions in `GeoUtils.kt`.
- [Dead-Reckoning Kinematics] Q: "How should `DeadReckoningEstimator` extrapolate position and clamp station stops?" → Selected: "Anchor on last valid GPS `speedMps` and `bearingDegrees` (adjusted by relative yaw delta), apply ZUPT (`speedMps = 0f`) when `TYPE_LINEAR_ACCELERATION` magnitude variance over a short window falls below stationary threshold, grow `estimatedAccuracyMeters` monotonically per second/step, and expire at `MAX_DURATION_MS = 120_000L` or `MAX_DISTANCE_METERS = 2_000.0`" — self-contained pure-Kotlin state machine in `domain/location/DeadReckoningEstimator.kt`.
- [Validator Isolation] Q: "How should `TriggerValidator` separate GPS fixes from synthetic DR fixes and handle tunnel exit?" → Selected: "Add `isEstimated: Boolean = false` to `LocationFix`, track `lastAcceptedGpsFix` only for `!fix.isEstimated`, allow post-tunnel GPS recovery when `dtSeconds >= POST_TUNNEL_GAP_SECONDS` (or reset stale anchor) so `> 50 m/s` doesn't reject real GPS exit, block `TriggerMode.EXIT` when `fix.isEstimated`, and gate `TriggerMode.ENTER` on `fix.accuracyMeters <= alarm.radiusMeters * 0.4f` with `3` consecutive hits (`REQUIRED_ESTIMATED_HITS = 3`)" — backward-compatible default parameter on `LocationFix` and isolated logic in `TriggerValidator.kt`.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `GeoUtils.kt`: Pure-Kotlin `distanceMeters()` and 64-vertex polygon helpers.
- `TriggerValidator.kt`: `LocationFix`, `ValidationResult`, `MAX_SPEED_METERS_PER_SECOND = 50.0`, `REQUIRED_CONSECUTIVE_HITS = 2`.
- `PollingPolicy.kt`: Existing perimeter polling interval constants (`2-3s` near perimeter).

### Integration Points
- `GeoUtils.kt` (add `bearingDegrees`, `destinationPoint`)
- `DeadReckoningEstimator.kt` (new pure-Kotlin class in `domain/location/`)
- `TriggerValidator.kt` (add `isEstimated`, `lastAcceptedGpsFix` isolation, DR `ENTER`/`EXIT` rules, tunnel-exit recovery)

</code_context>

<specifics>
## Specific Ideas

- Ensure 3-hit synthetic `ENTER` confirmation aligns with `2-3s` perimeter polling cadence well within the `120s` cap.
- Avoid accelerometer double-integration and magnetometer heading.

</specifics>

<deferred>
## Deferred Ideas

None — Android `SensorManager`, `PARTIAL_WAKE_LOCK`, `LocationMonitorService`, and UI copy belong to Phase 11.

</deferred>
