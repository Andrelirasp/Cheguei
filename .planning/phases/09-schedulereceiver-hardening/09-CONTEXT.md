# Phase 9: ScheduleReceiver Hardening - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Close the two `ScheduleReceiver` edge cases identified in the v1.1 milestone audit:

1. `SCHED-03`: Explicitly stop `AlarmAudioController` when a scheduled alarm's `END` transition disarms a currently triggered alarm in multi-alarm setups where `LocationMonitorService` stays alive and `AlarmTriggerActivity` is not open.
2. `SCHED-04`: Retroactively arm eligible `scheduleEnabled` alarms in `handleRescheduleAll()` (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`) when inside an active schedule window, using the Android 14+ tap-to-start notification fallback when background FGS start is blocked, while preserving prior manual stops/dismissals for the current window.

</domain>

<decisions>
## Implementation Decisions

### Manual-Stop Preservation Across Reboots

- Persist per-alarm manual-stop suppression in `PreferencesDataStore` (`alarmId -> windowStartEpochMs`) — **Reversibility:** costly — coordinates writes across `HomeViewModel` (manual toggle off), `AlarmTriggerViewModel` (manual dismiss), and `ScheduleReceiver` (`START` / `handleRescheduleAll()`), while avoiding a Room v2→v3 schema migration.

### Decided autonomously

- [Audio Stop] Q: "How should `ScheduleReceiver` stop audio on multi-alarm `END`?" → Selected: "Inject `@Singleton AlarmAudioController` into `ScheduleReceiver` and call `alarmAudioController.stop()` inside `disarmAndClearTriggerIfNeeded()` when `triggered?.alarmId == alarmId`" — local to `ScheduleReceiver.kt` and `ScheduleReceiverTest.kt`.
- [Retroactive Arming] Q: "How should `handleRescheduleAll()` handle background FGS start on Android 14+?" → Selected: "Call `alarmRepository.armBySchedule(alarm.id)` when `insideWindow && !alarm.isEnabled` and not suppressed, then reuse `tryStartMonitoringFromSchedule()` + `showScheduleTapToStartNotification()` fallback" — reuses existing Phase 7 `LocationServiceController` and notification helpers.

</decisions>

<code_context>

## Existing Code Insights

### Reusable Assets

- `ScheduleReceiver.kt`: `@AndroidEntryPoint BroadcastReceiver` with `handleScheduleTransition()`, `handleRescheduleAll()`, and `disarmAndClearTriggerIfNeeded()`.
- `AlarmAudioController.kt`: `@Singleton` managing `MediaPlayer` + `VibratorManager` with `stop()`.
- `PreferencesDataStore.kt`: Existing `DataStore<Preferences>` wrapper in `data/local/`.
- `ScheduleWindowCalculator.kt`: Evaluates `isInsideWindow()` and `nextTransition()`.

### Established Patterns

- `AlarmDao.setEnabled()` clears `armed_by_schedule = 0`; `disarmIfArmedBySchedule(id)` only disarms when `armed_by_schedule = 1`.
- `LocationServiceController.tryStartMonitoringFromSchedule()` catches `SecurityException` / `IllegalStateException` on Android 14+ and returns `false` so `MonitoringNotificationHelper.showScheduleTapToStartNotification()` can be posted.

### Integration Points

- `ScheduleReceiver.kt` (inject `AlarmAudioController`, `PreferencesDataStore`)
- `HomeViewModel.kt` / `AlarmTriggerViewModel.kt` (record/clear manual-stop window suppression)
- `ScheduleReceiverTest.kt` (verify multi-alarm `END` audio stop & retroactive boot arming / suppression)

</code_context>

<specifics>
## Specific Ideas

- Respect Android 14+ background FGS restriction during retroactive arming (`armedBySchedule = true` + high-priority tap-to-start notification).
- Keep manual user stops/dismissals immune from retroactive re-arming during the same schedule window.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
