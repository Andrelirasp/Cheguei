---
phase: 09-schedulereceiver-hardening
reviewed: 2026-12-30T02:50:00Z
depth: standard
files_reviewed: 10
files_reviewed_list:
  - app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt
  - app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt
  - app/src/test/java/dev/carloslira/cheguei/data/local/PreferencesDataStoreTest.kt
  - app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt
  - app/src/test/java/dev/carloslira/cheguei/service/ScheduleReceiverTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt
findings:
  critical: 0
  warning: 0
  info: 2
  total: 2
  necessity: 0
status: issues_found
---

# Phase 09: Code Review Report

**Reviewed:** 2026-12-30T02:50:00Z
**Depth:** standard
**Files Reviewed:** 10
**Status:** issues_found

## Summary

Reviewed all 5 production source files and 5 unit test files modified across Phase 09 (`3cbc2fe..5bfcc3d`, including `3cbc2fe` where `PreferencesDataStore.kt` and `ScheduleWindowCalculator.kt` were updated).

No critical bugs, security vulnerabilities, or DataStore/Room concurrency blockers were found:
- `ScheduleReceiver.disarmAndClearTriggerIfNeeded()` properly calls `alarmAudioController.stop()` only when `MonitorState.Triggered.alarmId == alarmId`, preventing cross-alarm audio leaks while preserving monitoring for other active alarms (`SCHED-03`).
- `ScheduleReceiver.onReceive()` bounds `goAsync()` execution with `withTimeoutOrNull(8_000L)` and `finally { pendingResult.finish() }`.
- `ScheduleWindowCalculator.activeWindowStartMillis()` correctly computes window-start epoch milliseconds across same-day and overnight (pre- and post-midnight) schedules, and returns `null` for invalid or inactive windows.
- `PreferencesDataStore` isolates suppression state per alarm (`schedule_suppressed_window_<alarmId>`) using atomic `dataStore.edit` and `data.first()`.
- `HomeViewModel.onToggleAlarm()` and `AlarmTriggerViewModel.dismissAlarm()` persist active-window suppression on manual disable/dismiss and clear it on re-enable or window exit/next `START` (`SCHED-04`).
- No necessity findings (`necessity: 0`).

Two minor informational improvements are noted below.

## Narrative Findings (AI reviewer)

## Info

### IN-01: Stale tap-to-start notification not cancelled when `tryStartMonitoringFromSchedule()` succeeds

**File:** `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt:95-98` (and `:148-155`)
**Issue:** When `locationServiceController.tryStartMonitoringFromSchedule()` returns `false`, `monitoringNotificationHelper.showScheduleTapToStartNotification(...)` is posted. When a subsequent `START` transition or `handleRescheduleAll()` succeeds (`started == true`), `cancelScheduleTapToStartNotification()` is not called, leaving any previously posted tap-to-start notification in the shade until `MainActivity` is opened or all alarms become inactive.
**Fix:** Call `monitoringNotificationHelper.cancelScheduleTapToStartNotification()` in the `if (started)` branch in both `handleScheduleTransition(START)` and `handleRescheduleAll()`.

### IN-02: Unserialized coroutines in `HomeViewModel.onToggleAlarm()` on rapid repeated taps

**File:** `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt:175-199`
**Issue:** Each `onToggleAlarm(id, enabled)` call launches a separate `viewModelScope.launch` coroutine that suspends on `alarmRepository.getById(id)`, `preferencesDataStore`, and `alarmRepository.setEnabled(id, enabled)`. Rapid consecutive toggles on the same alarm switch can interleave across suspension points and leave Room/DataStore reflecting the earlier tap.
**Fix:** Track a per-alarm `Job` (cancelling the previous toggle job for `id` before launching, or serializing toggle operations with a `Mutex`) if rapid toggle protection is desired.

---

_Reviewed: 2026-12-30T02:50:00Z_
_Reviewer: the agent (gsd-code-reviewer)_
_Depth: standard_
