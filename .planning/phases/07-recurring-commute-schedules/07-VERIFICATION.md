---
phase: 07-recurring-commute-schedules
verified: 2026-12-29T21:57:00Z
status: human_needed
score: 9/9 automated must-haves verified
covered_files:
  - ".planning/phases/07-recurring-commute-schedules/07-01-PLAN.md"
  - ".planning/phases/07-recurring-commute-schedules/07-01-SUMMARY.md"
  - ".planning/phases/07-recurring-commute-schedules/07-02-PLAN.md"
  - ".planning/phases/07-recurring-commute-schedules/07-02-SUMMARY.md"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/dev/carloslira/cheguei/MainActivity.kt"
  - "app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt"
  - "app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt"
  - "app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt"
  - "app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatter.kt"
  - "app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt"
  - "app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt"
  - "app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt"
  - "app/src/main/java/dev/carloslira/cheguei/service/ScheduleAlarmManager.kt"
  - "app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt"
  - "app/src/main/res/values/strings.xml"
covered_digest: "v4:sha256:3da34e2ba5ed015f75ed19d10aa6e775ace0a2bb10baf9cc2e38c63d13f258b8"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Schedule an alarm 2 minutes ahead on a physical Android 14+ device, background/lock the screen, and observe window start/end transitions and manual stop behavior."
    expected: "At window start, the alarm arms in Room (`isEnabled=true`, `armedBySchedule=true`) and either starts foreground monitoring or posts the high-priority tap-to-start notification ('Alarme agendado ativo — toque para iniciar GPS'). Tapping the notification opens `MainActivity` and starts monitoring. At window end, schedule-armed alarms disarm automatically, while manually stopped alarms remain disarmed."
    why_human: "Real OS `AlarmManager` wakeup, `BOOT_COMPLETED` delivery, and Android 14+ background `ForegroundServiceStartNotAllowedException` / `SecurityException` behavior without `ACCESS_BACKGROUND_LOCATION` cannot be executed on the JVM."
---

# Phase 7: Recurring Commute Schedules Verification Report

**Phase Goal:** Automate daily commute protection with recurring weekday and time-window schedules that reliably arm and disarm alarms without overriding manual user stops.
**Verified:** 2026-12-29T21:57:00Z
**Status:** human_needed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | User can configure recurring weekdays (`Seg–Dom`, including *Seg–Sex* and *Fins de semana* presets) and a start/end time window for any alarm in `AlarmEditorSheet`, persisted in Room v2. (ROADMAP SC1 / Plan 07-02) | ✓ VERIFIED | `AlarmEditorSheet.kt` lines 430–442 & 600–780 implement *"Repetir por horário"* switch, `FilterChip` presets, 7 weekday chips (`S T Q Q S S D`), and Material 3 `TimePicker` dialogs (`is24Hour = true`). `AlarmEditorViewModel.kt` persists via `alarmRepository.upsert(alarm)`. `AlarmEditorViewModelTest` (20/20 passed). |
| 2 | `ScheduleWindowCalculator` evaluates same-day and overnight (`startMinutes > endMinutes`) windows accurately across weekday bitmasks and DST transitions. (Plan 07-01) | ✓ VERIFIED | `ScheduleWindowCalculator.kt` handles same-day, overnight (`now.minusDays(1).dayOfWeek`), and `ZonedDateTime` DST-safe transitions; `ScheduleWindowCalculatorTest` passes 6/6 tests. |
| 3 | Manual alarm stop/toggle/disable clears `armed_by_schedule = 0` in Room so window-end disarming never overrides manual user stops. (ROADMAP SC3 / Plan 07-01) | ✓ VERIFIED | `AlarmDao.kt` sets `armed_by_schedule = 0` in `setEnabled()` and `disableAll()`; `disarmIfArmedBySchedule(id)` filters `WHERE id = :id AND armed_by_schedule = 1`. `AlarmRepositoryImplTest` passes 7/7 tests. |
| 4 | `ScheduleAlarmManager` schedules the next START or END transition via `setExactAndAllowWhileIdle()` when `canScheduleExactAlarms()` is true, falling back to `setAndAllowWhileIdle()` otherwise. (ROADMAP SC2 / Plan 07-01) | ✓ VERIFIED | `ScheduleAlarmManager.kt` checks `canScheduleExactAlarms()` on API 31+, uses `FLAG_UPDATE_CURRENT \| FLAG_IMMUTABLE`, and `ScheduleAlarmManagerTest` passes 4/4 tests. |
| 5 | `ScheduleReceiver` reschedules active schedules on `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, and `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`. (ROADMAP SC2 / Plan 07-01) | ✓ VERIFIED | `ScheduleReceiver.kt` (`@AndroidEntryPoint`, `goAsync()`, 8s timeout) handles all 5 broadcasts in `handleRescheduleAll()`; `AndroidManifest.xml` registers `<receiver android:name=".service.ScheduleReceiver" android:exported="false">` with matching intent-filter and no `ACCESS_BACKGROUND_LOCATION`. |
| 6 | On Android 14+ when background location FGS start throws `SecurityException` or `IllegalStateException`, the alarm remains armed in Room and posts a high-priority tap-to-start notification launching `MainActivity`. (ROADMAP SC2 / Plan 07-01) | ✓ VERIFIED | `LocationServiceController.tryStartMonitoringFromSchedule()` catches `SecurityException` & `IllegalStateException` (tested in `ScheduleAlarmManagerTest`); `ScheduleReceiver` calls `monitoringNotificationHelper.showScheduleTapToStartNotification(alarm.label)`; `MainActivity.onStart()` cancels it and syncs monitoring. Real-device OS FGS restriction requires human UAT. |
| 7 | Editor disallows `startMinutes == endMinutes` and empty weekday selection when `scheduleEnabled` is true, displaying clear inline validation messages while allowing overnight windows (`22:00–02:00`). (Plan 07-02) | ✓ VERIFIED | `AlarmEditorViewModel.onSaveClick()` sets `scheduleDaysError` / `scheduleTimeError`; `AlarmEditorSheet.kt` renders inline errors and `editor_schedule_overnight_hint`; verified by `AlarmEditorViewModelTest`. |
| 8 | Saving a scheduled alarm while inside its active window arms it immediately (`isEnabled = true`, `armedBySchedule = true`) and starts monitoring; saving outside the window saves it disarmed (`isEnabled = false`, `armedBySchedule = false`) and schedules the next `AlarmManager` transition. (Plan 07-02) | ✓ VERIFIED | `AlarmEditorViewModel.kt` lines 342–373 & `AlarmEditorViewModelTest` verify inside/outside window saving and `scheduleAlarmManager.scheduleForAlarm(savedAlarm)`. |
| 9 | `HomeScreen` displays a discrete schedule summary (e.g. `"Seg–Sex · 07:00–09:00"`) on alarm cards when `scheduleEnabled` is true. (Plan 07-02) | ✓ VERIFIED | `HomeScreen.kt` lines 516–527 render `formatScheduleSummary(...)` when `alarm.scheduleEnabled` is true; `ScheduleSummaryFormatterTest` passes 2/2 tests. |

**Score:** 9/9 automated must-haves verified (real-device `AlarmManager` / Android 14+ FGS UAT pending)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt` | Weekday bitmasks (`ScheduleDays`), `isInsideWindow()`, `nextTransition()` | ✓ VERIFIED | Exists, 106 lines, substantive, imported & used in `ScheduleAlarmManager`, `ScheduleReceiver`, `AlarmEditorViewModel`. |
| `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatter.kt` | `formatMinutes()`, `formatScheduleSummary()` | ✓ VERIFIED | Exists, 37 lines, substantive, imported & used in `AlarmEditorSheet`, `HomeScreen`. |
| `app/src/main/java/dev/carloslira/cheguei/service/ScheduleAlarmManager.kt` | `AlarmManager` exact/inexact scheduling & cancellation | ✓ VERIFIED | Exists, 114 lines, substantive, injected & used in `ScheduleReceiver`, `AlarmEditorViewModel`. |
| `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt` | `@AndroidEntryPoint BroadcastReceiver` for transitions & boot/time | ✓ VERIFIED | Exists, 140 lines, substantive, registered in `AndroidManifest.xml` with `android:exported="false"`. |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` | Schedule validation flags & `07:00–09:00` defaults | ✓ VERIFIED | Exists, 87 lines, substantive, used in `AlarmEditorViewModel` & `AlarmEditorSheet`. |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` | Schedule mutators, validation, immediate/deferred arming | ✓ VERIFIED | Exists, 472 lines, substantive, wired to `AlarmRepository`, `ScheduleAlarmManager`, `ScheduleWindowCalculator`. |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` | Expandable schedule section, presets, weekday chips, `TimePickerDialog` | ✓ VERIFIED | Exists, 822 lines, substantive, wired to `AlarmEditorViewModel`. |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | Discrete schedule summary on `AlarmListItem` | ✓ VERIFIED | Exists, 627 lines, substantive, calls `formatScheduleSummary()`. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `ScheduleReceiver.kt` | `AlarmRepository` | `armBySchedule` / `disarmIfArmedBySchedule` / `getScheduledAlarms` | ✓ WIRED | Verified in `ScheduleReceiver.kt` lines 76, 85, 100, 115. |
| `ScheduleReceiver.kt` | `LocationServiceController` & `MonitoringNotificationHelper` | `tryStartMonitoringFromSchedule()` + tap-to-start fallback | ✓ WIRED | Verified in `ScheduleReceiver.kt` lines 77–80, 121–126. |
| `MainActivity.kt` | `LocationServiceController` & `MonitoringNotificationHelper` | `onStart()` cancels tap-to-start notification & calls `syncMonitoring(hasEnabledAlarms)` | ✓ WIRED | Verified in `MainActivity.kt` lines 46–55. |
| `AlarmEditorViewModel.kt` | `ScheduleWindowCalculator` | `isInsideWindow()` on save | ✓ WIRED | Verified in `AlarmEditorViewModel.kt` lines 344–350. |
| `AlarmEditorViewModel.kt` | `ScheduleAlarmManager` | `scheduleForAlarm(savedAlarm)` on save & `cancelForAlarm(alarmId)` on delete | ✓ WIRED | Verified in `AlarmEditorViewModel.kt` lines 380, 412. |
| `HomeScreen.kt` | `ScheduleSummaryFormatter` | `formatScheduleSummary()` inside `AlarmListItem` | ✓ WIRED | Verified in `HomeScreen.kt` lines 519–523. |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full debug Kotlin compilation & full unit test suite | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | `BUILD SUCCESSFUL in 13s` — **98/98 tests passed** (0 failures, 0 errors, 0 skipped): `ScheduleWindowCalculatorTest` (6/6), `ScheduleSummaryFormatterTest` (2/2), `ScheduleAlarmManagerTest` (4/4), `AlarmRepositoryImplTest` (7/7), `AlarmEditorViewModelTest` (20/20), plus existing 59 tests | ✓ PASS |
| Manifest guardrail check | `grep -rn "ACCESS_BACKGROUND_LOCATION" app/src/main/AndroidManifest.xml` | `NO_ACCESS_BACKGROUND_LOCATION`; `ScheduleReceiver` has `android:exported="false"` | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| `SCHED-01` | 07-01, 07-02 | Recurring weekdays (`Seg–Dom`, *Seg–Sex* / *Fins de semana* presets) and start/end time window per alarm in `AlarmEditorSheet`, persisted in Room v2 + summary on `HomeScreen` | ✓ SATISFIED | Implemented in `AlarmEditorSheet`, `AlarmEditorViewModel`, `ScheduleWindowCalculator`, `ScheduleSummaryFormatter`, `HomeScreen`; unit tests green. |
| `SCHED-02` | 07-01 | `AlarmManager` (`setExactAndAllowWhileIdle` / `setAndAllowWhileIdle` fallback) + `BOOT_COMPLETED` scheduling; Android 14+ tap-to-start notification fallback; window-end disarms only `armedBySchedule` alarms | ✓ SATISFIED (automated) / ? NEEDS HUMAN (real-device wakeup & Android 14+ FGS) | Implemented in `ScheduleAlarmManager`, `ScheduleReceiver`, `LocationServiceController`, `MonitoringNotificationHelper`, `AlarmDao`; unit tests green; real-device UAT pending. |

### Anti-Patterns Found

None. Scanned all Phase 7 created and modified files for `TBD`, `FIXME`, `XXX`, `TODO`, `HACK`, `PLACEHOLDER` — 0 matches found.

### Human Verification Required

### 1. Real-Device `AlarmManager` Window Transitions & Android 14+ Background FGS Tap-to-Start Fallback

**Test:** On a physical Android 14+ device without `ACCESS_BACKGROUND_LOCATION`, configure a recurring schedule starting 2 minutes in the future, background the app and lock the screen. Verify window start behavior, tap the notification if shown, then test both: (a) letting the window reach its end time naturally, and (b) manually disabling the alarm mid-window and letting the window reach its end time.
**Expected:**
- At window start, the alarm arms in Room (`isEnabled=true`, `armedBySchedule=true`) and either starts `LocationMonitorService` or posts the high-priority tap-to-start notification (*"Alarme agendado ativo — toque para iniciar GPS"*).
- Tapping the notification opens `MainActivity` and starts foreground monitoring.
- At window end, schedule-armed alarms disarm automatically; manually stopped alarms stay disarmed.
**Why human:** Real OS `AlarmManager` wakeup, `BOOT_COMPLETED` delivery, and Android 14+ background `ForegroundService` restrictions cannot be exercised on the JVM.

---

_Verified: 2026-12-29T21:57:00Z_
_Verifier: the agent (gsd-verifier)_
