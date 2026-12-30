# Phase 10: Pure-Kotlin Dead-Reckoning Engine & TriggerValidator Safety - Discussion Log

**Date:** 2026-12-29
**Mode:** Smart Discuss (Autonomous — all reversible technical choices)

## Decided autonomously

[auto] [Geo Math] — Q: "Which spherical projection helpers should be added to 'GeoUtils'?" → Selected: "Add pure-Kotlin 'bearingDegrees(lat1, lng1, lat2, lng2)' and 'destinationPoint(lat, lng, distanceMeters, bearingDegrees)' using Earth mean radius 6_371_000.0 m" (reversible technical — decided autonomously: local pure-Kotlin functions in GeoUtils.kt)
[auto] [Dead-Reckoning Kinematics] — Q: "How should 'DeadReckoningEstimator' extrapolate position and clamp station stops?" → Selected: "Anchor on last valid GPS speedMps and bearingDegrees (adjusted by relative yaw delta), apply ZUPT clamping from TYPE_LINEAR_ACCELERATION variance, grow estimatedAccuracyMeters monotonically, and expire at 120s / 2000m" (reversible technical — decided autonomously: self-contained pure-Kotlin state machine in domain/location/DeadReckoningEstimator.kt)
[auto] [Validator Isolation] — Q: "How should 'TriggerValidator' separate GPS fixes from synthetic DR fixes and handle tunnel exit?" → Selected: "Add 'isEstimated: Boolean = false' to LocationFix, track lastAcceptedGpsFix only for real GPS, allow post-tunnel GPS recovery, block EXIT during DR, and gate ENTER on accuracy <= 0.4 * radiusMeters with 3 hits" (reversible technical — decided autonomously: backward-compatible default parameter and isolated logic in TriggerValidator.kt)
