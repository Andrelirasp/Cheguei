---
phase: 04-lock-screen-trigger-audio-debug-simulator
plan: 02
subsystem: ui-lock-screen-trigger
tags: [android, compose, lock-screen, full-screen-intent, slide-to-dismiss, hilt]
requires:
  - phase: 04-lock-screen-trigger-audio-debug-simulator
    plan: 01
    provides: AlarmAudioController, silent arrival_alarm_channel, MonitorState.Triggered with triggerMode
provides:
  - Lock-screen AlarmTriggerActivity with setShowWhenLocked, setTurnScreenOn, FLAG_KEEP_SCREEN_ON, and android:exported=false
  - Minimalist AlarmTriggerScreen with animated radar pulse, Entrada/Saída badge, BackHandler lock, and SlideToDismiss >= 85%
  - AlarmTriggerViewModel orchestrating audio stop, notification cancel, Room disablement, service sync, and MonitorStateHolder reset
  - Foreground MonitorState.Triggered observer and Android 14+ canUseFullScreenIntent() banner on HomeScreen
affects: [04-03-PLAN]
tech-stack:
  added: []
  patterns: [slide-to-dismiss-threshold-helper, lock-screen-activity-flags, fsi-permission-banner]
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/trigger/SlideToDismiss.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerScreen.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerActivity.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt
  modified:
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/values/strings.xml
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
key-decisions:
  - "Validated alarmId > 0L in AlarmTriggerActivity.parseTriggerArgs and set android:exported=\"false\" in AndroidManifest.xml to prevent intent spoofing or malformed dismissal calls"
  - "Combined permission flows into BannerPermissions in HomeViewModel to keep combine() type-safe while observing both battery optimization and canUseFullScreenIntent()"
patterns-established:
  - "Pure threshold helper isDismissThresholdReached() extracted from SlideToDismiss for deterministic JVM unit testing"
requirements-completed: [TRIG-01, TRIG-02, TRIG-04]
duration: 2m
completed: 2026-12-29
status: complete
commits: 3
plan_head_before: 094b254cb46178eab1cfa8dd669c43151fc01d59
plan_head_after: a3aa45284328b775fc1649e4aa6641b42449a187
actuals:
  tokens: 11235
  tasks: 3
  commits: 3
---

# Phase 4 Plan 2: Lock-Screen Trigger UI, SlideToDismiss & Home FSI Banner Summary

**Lock-screen `AlarmTriggerActivity`, sleepy-safe `AlarmTriggerScreen` with `>= 85%` `SlideToDismiss` and `BackHandler` lock, `AlarmTriggerViewModel` dismissal orchestration, and foreground `MonitorState.Triggered` / Android 14+ `canUseFullScreenIntent()` Home integration.**

## Performance

- **Duration:** 2m 20s
- **Started:** 2026-12-29T16:39:08Z
- **Completed:** 2026-12-29T16:41:28Z
- **Tasks:** 3
- **Files modified:** 12

## Accomplishments
- Built `SlideToDismiss` with `DISMISS_THRESHOLD = 0.85f`, spring snap-back below threshold, and pure `isDismissThresholdReached()` helper verified by `SlideToDismissTest`.
- Built `@HiltViewModel AlarmTriggerViewModel` to stop `AlarmAudioController`, cancel the arrival notification, disable the triggered alarm in Room, sync `LocationServiceController` against remaining active alarms, and reset `MonitorStateHolder` (`AlarmTriggerViewModelTest`).
- Built `AlarmTriggerScreen` (radar pulse, `Entrada`/`Saída` badge, large destination label, `BackHandler` lock, no secondary buttons) and `AlarmTriggerActivity` (`setShowWhenLocked(true)`, `setTurnScreenOn(true)`, `FLAG_KEEP_SCREEN_ON`, `android:exported="false"`).
- Wired `HomeScreen` and `HomeViewModel` to launch `AlarmTriggerActivity` when `MonitorState.Triggered` is observed in foreground and display a discreet `FullScreenIntentBanner` on Android 14+ when `canUseFullScreenIntent()` is `false`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create SlideToDismiss Composable and AlarmTriggerViewModel with unit tests** - `8f6baee` (feat)
2. **Task 2: Create AlarmTriggerScreen, AlarmTriggerActivity, and AndroidManifest registration** - `9f23154` (feat)
3. **Task 3: Add foreground MonitorState.Triggered observer and Android 14+ FullScreenIntent banner to Home** - `a3aa452` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/SlideToDismiss.kt` - Horizontal drag slider with `>= 85%` threshold and spring snap-back
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt` - Dismissal orchestration for audio, notification, Room, service, and state
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerScreen.kt` - Ultra-minimalist dark-mode trigger UI with `BackHandler` lock
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerActivity.kt` - Lock-screen Activity with `singleTop` and safe extra parsing
- `app/src/main/AndroidManifest.xml` - Registered `AlarmTriggerActivity` with `android:exported="false"` and `showOnLockScreen="true"`
- `app/src/main/res/values/strings.xml` - Added PT-BR trigger screen and FSI banner strings
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` - Added `showFullScreenIntentBanner` and `triggeredAlarm`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` - Added `canUseFullScreenIntentProvider`, `refreshPermissionAndBatteryStatus()`, and `triggeredAlarm` projection
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Added foreground `LaunchedEffect(uiState.triggeredAlarm)` launcher and `FullScreenIntentBanner`
- `app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt` - Unit tests for 85% threshold math
- `app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt` - Unit tests for dismissal cleanup with/without remaining active alarms
- `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` - Added tests for `showFullScreenIntentBanner` and `triggeredAlarm`

## Decisions Made
- Validated `alarmId > 0L` in `AlarmTriggerActivity.parseTriggerArgs` and kept `android:exported="false"` to mitigate IPC spoofing/tampering (`T-04-03`, `T-04-04`).
- Consolidated permission flows into `BannerPermissions` in `HomeViewModel` to preserve type-safe `combine()` over 4 flows.

## Deviations from Plan

None - plan executed as written.

## Issues Encountered

- Initial `triggeredAlarm` test in `HomeViewModelTest` expected two `Idle` emissions before `Triggered`; `StateFlow` conflates equal `HomeUiState()` values, so the test was updated to assert `triggeredAlarm == null` on the single initial emission before updating `MonitorStateHolder`.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `04-03-PLAN.md` (`MockRouteSimulator` in `BuildConfig.DEBUG`) can now trigger alarms end-to-end through `LocationMonitorService`, `AlarmAudioController`, `MonitoringNotificationHelper`, and `AlarmTriggerActivity`.
- `./gradlew compileDebugKotlin` and `./gradlew testDebugUnitTest` (74 tests) pass.

## Self-Check: PASSED
- Verified all 12 created/modified files exist on disk.
- Verified commits `8f6baee`, `9f23154`, and `a3aa452` are ancestors of `HEAD`.
- Verified `./gradlew compileDebugKotlin` and `./gradlew testDebugUnitTest` (74 tests) exited with code 0.
