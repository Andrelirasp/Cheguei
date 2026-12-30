---
phase: 09-schedulereceiver-hardening
plan: 01
subsystem: service
tags: [schedule-receiver, alarm-audio, datastore, workarounds, android-14-fgs, unit-tests]
requires:
  - phase: 07-scheduled-alarms
    provides: ScheduleReceiver, ScheduleWindowCalculator, ScheduleAlarmManager, LocationServiceController
provides:
  - Explicit AlarmAudioController.stop() in ScheduleReceiver.disarmAndClearTriggerIfNeeded() for multi-alarm END silencing (SCHED-03)
  - Per-alarm manual-stop window suppression in PreferencesDataStore (set/get/clearScheduleSuppressedWindowStart)
  - ScheduleWindowCalculator.activeWindowStartMillis() for same-day and overnight schedule windows
  - Retroactive mid-window armBySchedule() with Android 14+ tap-to-start notification fallback and suppression preservation in ScheduleReceiver.handleRescheduleAll() (SCHED-04)
  - Manual toggle-off / dismiss suppression recording in HomeViewModel and AlarmTriggerViewModel
affects:
  - ScheduleReceiver
  - HomeViewModel
  - AlarmTriggerViewModel
  - PreferencesDataStore
  - ScheduleWindowCalculator
tech-stack:
  added: []
  patterns:
    - Per-alarm DataStore Long key (`schedule_suppressed_window_<alarmId>`) for manual-stop window suppression without Room schema migration
    - Clock lambda injection (`clock: () -> ZonedDateTime`) in ScheduleReceiver, HomeViewModel, and AlarmTriggerViewModel for deterministic JVM unit testing
key-files:
  created:
    - app/src/test/java/dev/carloslira/cheguei/data/local/PreferencesDataStoreTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt
    - app/src/test/java/dev/carloslira/cheguei/service/ScheduleReceiverTest.kt
key-decisions:
  - "Injected @Singleton AlarmAudioController into ScheduleReceiver and called alarmAudioController.stop() inside disarmAndClearTriggerIfNeeded() only when triggered?.alarmId == alarmId."
  - "Persisted per-alarm manual-stop suppression as windowStartEpochMs in PreferencesDataStore instead of adding a Room v2->v3 column."
requirements-completed:
  - SCHED-03
  - SCHED-04
status: complete
commits: 3
plan_head_before: 8a1e95137b3186d2d0722f8c955b849e31d66a83
plan_head_after: 5bfcc3dc8876d293fd623e3dd98b23e95d8d7599
actuals:
  tokens: 9812
  tasks: 3
  commits: 3
metrics:
  duration: 2m 11s
  completed: 2026-12-30T02:48:16Z
---

# Phase 09 Plan 01: ScheduleReceiver Hardening Summary

**Explicit multi-alarm `END` audio silencing (`SCHED-03`) and retroactive mid-window boot/time-change arming with DataStore manual-stop suppression (`SCHED-04`).**

## Performance

- **Duration:** 2m 11s
- **Started:** 2026-12-30T02:46:05Z
- **Completed:** 2026-12-30T02:48:16Z
- **Tasks:** 3
- **Files modified:** 10 (9 modified, 1 created)

## Accomplishments

- **Multi-alarm `END` audio silencing (`SCHED-03`):** Injected `AlarmAudioController` into `ScheduleReceiver` and invoked `alarmAudioController.stop()` inside `disarmAndClearTriggerIfNeeded(alarmId)` when `MonitorState.Triggered` matches `alarmId`, silencing audio even when another alarm keeps `LocationMonitorService` running and `AlarmTriggerActivity` is closed.
- **Window start & suppression persistence (`SCHED-04`):** Added `ScheduleWindowCalculator.activeWindowStartMillis()` (supporting same-day and post-midnight overnight windows) and `PreferencesDataStore` helpers (`setScheduleSuppressedWindowStart`, `getScheduleSuppressedWindowStart`, `clearScheduleSuppressedWindowStart`) with zero Room schema changes.
- **Manual-stop preservation & retroactive arming (`SCHED-04`):** Wired `HomeViewModel.onToggleAlarm()` and `AlarmTriggerViewModel.dismissAlarm()` to record/clear active `windowStartEpochMs`, and updated `ScheduleReceiver.handleRescheduleAll()` to retroactively call `armBySchedule(id)` for eligible mid-window alarms (with `tryStartMonitoringFromSchedule()` + `showScheduleTapToStartNotification()` Android 14+ fallback) while skipping alarms suppressed for the current window and clearing stale suppressions on `START` or window exit.
- **JVM unit test coverage:** Added unit tests across `ScheduleWindowCalculatorTest`, `PreferencesDataStoreTest`, `HomeViewModelTest`, `AlarmTriggerViewModelTest`, and `ScheduleReceiverTest`, verified with `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`.

## Task Commits

1. **Task 1 (tracer):** `3cbc2fe` — `feat(09-01): stop AlarmAudioController on multi-alarm END and add suppression foundation`
2. **Task 2:** `2543f6e` — `feat(09-01): wire SCHED-04 manual-stop suppression and retroactive mid-window arming`
3. **Task 3:** `5bfcc3d` — `test(09-01): add unit tests for SCHED-03/SCHED-04 hardening`

## Files Created/Modified

- `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt` — `AlarmAudioController.stop()` on matching `END`, `START` suppression clear, and retroactive `armBySchedule()` with suppression check & Android 14+ tap-to-start fallback in `handleRescheduleAll()`.
- `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt` — Added `activeWindowStartMillis()`.
- `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` — Added `setScheduleSuppressedWindowStart`, `getScheduleSuppressedWindowStart`, `clearScheduleSuppressedWindowStart`.
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` — Recorded/cleared active window suppression on `onToggleAlarm()`.
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt` — Recorded active window suppression on `dismissAlarm()`.
- `app/src/test/java/dev/carloslira/cheguei/data/local/PreferencesDataStoreTest.kt` — Created unit tests for per-alarm suppression persistence and isolation.
- `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt` — Added `activeWindowStartMillis()` tests.
- `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — Added `onToggleAlarm()` suppression tests.
- `app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt` — Added `dismissAlarm()` suppression tests.
- `app/src/test/java/dev/carloslira/cheguei/service/ScheduleReceiverTest.kt` — Added multi-alarm `END` audio stop, retroactive arming, tap-to-start fallback, and suppression preservation tests.

## Decisions Made

- Used `PreferencesDataStore` (`schedule_suppressed_window_<alarmId>`) rather than a Room schema migration to persist manual-stop suppression across reboots.
- Injected `clock: () -> ZonedDateTime` into `ScheduleReceiver`, `HomeViewModel`, and `AlarmTriggerViewModel` for deterministic JVM tests without wall-clock flakiness.

## Deviations from Plan

None - plan executed as written.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` — PASSED (33 tasks executed, exit code 0).

## Self-Check: PASSED

- All 10 created/modified files exist on disk.
- All 3 task commits (`3cbc2fe`, `2543f6e`, `5bfcc3d`) are present in `HEAD` history.
