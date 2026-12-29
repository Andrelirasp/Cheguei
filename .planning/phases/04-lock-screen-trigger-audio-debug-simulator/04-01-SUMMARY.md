---
phase: 04-lock-screen-trigger-audio-debug-simulator
plan: 01
subsystem: service-audio-notifications
tags: [android, audio, vibrator, notification, full-screen-intent, foreground-service]
requires:
  - phase: 03-background-location-engine-foreground-service
    provides: LocationMonitorService, MonitorStateHolder, MonitoringNotificationHelper, TriggerValidator
provides:
  - Singleton AlarmAudioController with USAGE_ALARM 6s fade-in and VibratorManager/Vibrator waveform
  - Silent IMPORTANCE_HIGH arrival_alarm_channel with setFullScreenIntent targeting AlarmTriggerActivity
  - LocationMonitorService trigger bridge starting audio/notification without premature Room disablement
affects: [04-02-PLAN, 04-03-PLAN]
tech-stack:
  added: []
  patterns: [injectable-hardware-drivers-for-jvm-tdd, silent-channel-id-migration, deferred-room-disable-on-dismiss]
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt
    - app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
    - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
    - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt
key-decisions:
  - "Migrated arrival notification channel from arrival_channel to silent arrival_alarm_channel and deleted legacy channel so OS-cached channel sound never overlaps AlarmAudioController"
  - "Deferred alarmRepository.setEnabled(id, false) out of LocationMonitorService.handleLocation() to SlideToDismiss so the foreground service remains alive until user dismissal"
  - "Tracked triggeredAlarmIds in LocationMonitorService and guarded updateMonitoringFromCurrentLocation against MonitorState.Triggered to prevent re-triggering or state clobbering while awaiting dismissal"
patterns-established:
  - "AlarmAudioController wraps MediaPlayer and VibratorManager/Vibrator behind internal interfaces for deterministic StandardTestDispatcher unit testing"
requirements-completed: [TRIG-01, TRIG-03]
duration: 2m
completed: 2026-12-29
status: complete
commits: 3
plan_head_before: b0d552db77d294c49ee06d27823c8cca97aac801
plan_head_after: f280628853d47eb332dec47e7c85be31b89ece3b
actuals:
  tokens: 11398
  tasks: 3
  commits: 3
---

# Phase 4 Plan 1: Audio Engine, Silent FullScreenIntent & Service Trigger Bridge Summary

**`AlarmAudioController` (`USAGE_ALARM` + 6s fade-in + `VibratorManager` waveform), silent `arrival_alarm_channel` with `FullScreenIntent`, and `LocationMonitorService` trigger bridge keeping triggered alarms enabled until `SlideToDismiss`.**

## Performance

- **Duration:** 2m
- **Started:** 2026-12-29T16:36:13Z
- **Completed:** 2026-12-29T16:38:37Z
- **Tasks:** 3
- **Files modified:** 7

## Accomplishments
- Created `@Singleton AlarmAudioController` playing `RingtoneManager.TYPE_ALARM` (with `TYPE_RINGTONE` and `TYPE_NOTIFICATION` fallbacks) on `AudioAttributes.USAGE_ALARM` + `AUDIOFOCUS_GAIN_TRANSIENT`, ramping `0.1f -> 1.0f` in 30 steps over 6,000 ms, and driving `VibratorManager`/`Vibrator` rhythmic waveforms.
- Upgraded `MonitoringNotificationHelper` to delete legacy `arrival_channel` and create silent `IMPORTANCE_HIGH` `arrival_alarm_channel` (`setSound(null, null)`, `enableVibration(false)`) with `FLAG_IMMUTABLE` `PendingIntent` targeting `AlarmTriggerActivity` via `setFullScreenIntent(..., true)`.
- Added `triggerMode: TriggerMode = TriggerMode.ENTER` to `MonitorState.Triggered` and exit-mode notification strings in `strings.xml`.
- Wired `LocationMonitorService` to start `AlarmAudioController`, update `MonitorStateHolder` to `MonitorState.Triggered`, and post the `FullScreenIntent` notification while tracking `triggeredAlarmIds` and deferring Room disablement to `SlideToDismiss`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Create AlarmAudioController with USAGE_ALARM fade-in, VibratorManager waveform, and unit tests** - `1a43a91` (feat)
2. **Task 2: Upgrade MonitoringNotificationHelper to silent arrival_alarm_channel with FullScreenIntent** - `bd196ac` (feat)
3. **Task 3: Wire LocationMonitorService trigger bridge to AlarmAudioController and silent FullScreenIntent** - `f280628` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` - Singleton `USAGE_ALARM` MediaPlayer fade-in and `VibratorManager`/`Vibrator` controller
- `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` - Unit tests for 6s fade-in curve, immediate full-volume mode, stop cleanup, and restart behavior
- `app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt` - Added `triggerMode` to `MonitorState.Triggered`
- `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` - Silent `arrival_alarm_channel`, legacy channel cleanup, `showArrivalAlarmNotification`, and `cancelArrivalNotification`
- `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` - Trigger bridge to `AlarmAudioController` & `MonitoringNotificationHelper` with `triggeredAlarmIds` tracking
- `app/src/main/res/values/strings.xml` - Added exit-mode arrival notification title/body strings
- `app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt` - Tests for channel ID migration and missing-manager safety

## Decisions Made
- Added `val manager = notificationManager ?: return` early guard in `MonitoringNotificationHelper.showArrivalAlarmNotification` so JVM unit tests without Android resources and edge-case contexts without `NotificationManager` fail safely without constructing `PendingIntent`s.
- Added `hasActiveSession` guard in `AlarmAudioController.start()` so initial start does not redundantly invoke `vibrator.cancel()` before starting the waveform.

## Deviations from Plan

None - plan executed as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `AlarmAudioController` and `MonitoringNotificationHelper.showArrivalAlarmNotification` / `cancelArrivalNotification` are ready for Wave 2 (`04-02-PLAN.md`: `AlarmTriggerActivity`, `SlideToDismiss`, `AlarmTriggerViewModel`, and Android 14+ `canUseFullScreenIntent()` Home banner).
- Full debug compilation (`./gradlew compileDebugKotlin`) and unit test suite (`./gradlew testDebugUnitTest`) pass.

## Self-Check: PASSED
- Verified all 7 created/modified files exist on disk.
- Verified commits `1a43a91`, `bd196ac`, and `f280628` are ancestors of `HEAD`.
- Verified `./gradlew compileDebugKotlin` and `./gradlew testDebugUnitTest` exited with code 0.
