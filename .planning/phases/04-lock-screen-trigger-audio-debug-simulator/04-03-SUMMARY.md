---
phase: 04-lock-screen-trigger-audio-debug-simulator
plan: 03
subsystem: debug-simulator
tags: [android, compose, debug, mock-location, buildconfig]
requires:
  - phase: 04-lock-screen-trigger-audio-debug-simulator
    plan: 02
    provides: Foreground MonitorState.Triggered observer and AlarmTriggerActivity
provides:
  - BuildConfig.DEBUG-only MockRouteSimulator with stepped ENTER/EXIT waypoint generation and coordinate validation
  - LocationMonitorService ACTION_INJECT_MOCK_LOCATION hook gated behind BuildConfig.DEBUG
  - DebugSimulatorSheet ModalBottomSheet and discreet HomeScreen debug AssistChip gated behind BuildConfig.DEBUG
affects: []
tech-stack:
  added: []
  patterns: [buildconfig-debug-gating, stepped-mock-route-with-validator-reset]
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml
key-decisions:
  - "Gated ACTION_INJECT_MOCK_LOCATION in LocationMonitorService, MockRouteSimulator injection methods, HomeScreen debug AssistChip, and DebugSimulatorSheet with BuildConfig.DEBUG so release builds strip all debug simulation paths"
  - "Reset TriggerValidator on teleport jumps while keeping resetValidator=false on the final step so the real 2-consecutive-hit rule is exercised end-to-end"
patterns-established:
  - "Spherical northward offset helper using GeoUtils.EARTH_RADIUS_METERS for deterministic mock route distances"
requirements-completed: [TRIG-05]
duration: 1m 26s
completed: 2026-12-29
status: complete
commits: 2
plan_head_before: a3aa45284328b775fc1649e4aa6641b42449a187
plan_head_after: a5713b54ee50dea524eff1c638cea43dea6fbc25
actuals:
  tokens: 7176
  tasks: 2
  commits: 2
---

# Phase 4 Plan 3: Debug Mock Route Simulator & Home Debug Chip Summary

**`BuildConfig.DEBUG`-only `MockRouteSimulator`, `LocationMonitorService.ACTION_INJECT_MOCK_LOCATION` bridge, and `DebugSimulatorSheet` launched from a discreet `HomeScreen` debug chip.**

## Performance

- **Duration:** 1m 26s
- **Started:** 2026-12-29T16:41:57Z
- **Completed:** 2026-12-29T16:43:23Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments
- Created `MockRouteSimulator` generating 4-step `ENTER` (`2 km -> 800 m -> inside 1/2 -> inside 2/2`) and `EXIT` (`inside -> 0.8 * radius -> outside 1/2 -> outside 2/2`) approaches with coordinate bounds validation (`MockRouteSimulatorTest`).
- Added `ACTION_INJECT_MOCK_LOCATION` handling in `LocationMonitorService` gated strictly by `BuildConfig.DEBUG`, validating coordinates, optionally resetting `TriggerValidator` on teleport steps, and preserving the 2-hit trigger rule on the final two fixes.
- Created `DebugSimulatorSheet` (`ModalBottomSheet`) for active alarm selection, stepped simulation with live progress text, and manual lat/lng injection, wired to a discreet `BuildConfig.DEBUG` `AssistChip` in `HomeScreen`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create MockRouteSimulator and LocationMonitorService ACTION_INJECT_MOCK_LOCATION bridge** - `8995cc3` (feat)
2. **Task 2: Add BuildConfig.DEBUG simulator chip and DebugSimulatorSheet to HomeScreen** - `a5713b5` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt` - Stepped `ENTER`/`EXIT` waypoint generator and `BuildConfig.DEBUG`-gated service injector
- `app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt` - Debug-only `ModalBottomSheet` for alarm selection, stepped simulation, and manual coordinate injection
- `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` - Added `ACTION_INJECT_MOCK_LOCATION` and `handleMockLocationIntent` behind `BuildConfig.DEBUG`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Added `BuildConfig.DEBUG` `AssistChip` in top bar and `DebugSimulatorSheet` trigger
- `app/src/main/res/values/strings.xml` - Added PT-BR debug simulator strings
- `app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt` - Unit tests for `ENTER`/`EXIT` stepped routes and `isValidCoordinate`

## Decisions Made
- Gated all mock location UI and service entry points with `BuildConfig.DEBUG` (mitigating `T-04-05`).
- Validated finite latitude/longitude bounds (`-90..90`, `-180..180`) in both `DebugSimulatorSheet` and `LocationMonitorService.handleMockLocationIntent` via `MockRouteSimulator.isValidCoordinate` (mitigating `T-04-06`).

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 4 is complete (`04-01`, `04-02`, `04-03` all executed).
- `./gradlew compileDebugKotlin`, `./gradlew testDebugUnitTest`, and `./gradlew assembleDebug` all pass.

## Self-Check: PASSED
- Verified all 6 created/modified files exist on disk.
- Verified commits `8995cc3` and `a5713b5` are ancestors of `HEAD`.
- Verified `./gradlew compileDebugKotlin`, `./gradlew testDebugUnitTest`, and `./gradlew assembleDebug` exited with code 0.
