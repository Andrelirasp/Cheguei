# Phase 9: ScheduleReceiver Hardening - Discussion Log

**Date:** 2026-12-29
**Mode:** Smart Discuss (Autonomous)

## Area: Manual-Stop Preservation Across Reboots

| # | Question | Options | Selected |
|---|----------|---------|----------|
| 1 | Where should we record that an alarm was manually stopped/dismissed during the current schedule window so `BOOT_COMPLETED` doesn't re-arm it? | `PreferencesDataStore` map (`alarmId -> windowStartEpochMs`) [Recommended]; Room column (`MIGRATION_2_3`); Skip persistence | `PreferencesDataStore` map (`alarmId -> windowStartEpochMs`) |

## Decided autonomously

[auto] [Audio Stop] — Q: "How should `ScheduleReceiver` stop audio on multi-alarm `END`?" → Selected: "Inject `@Singleton AlarmAudioController` into `ScheduleReceiver` and call `alarmAudioController.stop()` inside `disarmAndClearTriggerIfNeeded()` when `triggered?.alarmId == alarmId`" (reversible technical — decided autonomously: local to `ScheduleReceiver.kt` and `ScheduleReceiverTest.kt`)
[auto] [Retroactive Arming] — Q: "How should `handleRescheduleAll()` handle background FGS start on Android 14+?" → Selected: "Call `alarmRepository.armBySchedule(alarm.id)` when `insideWindow && !alarm.isEnabled` and not suppressed, then reuse `tryStartMonitoringFromSchedule()` + `showScheduleTapToStartNotification()` fallback" (reversible technical — decided autonomously: reuses existing Phase 7 `LocationServiceController` and notification helpers)
