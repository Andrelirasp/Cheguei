---
phase: 07-recurring-commute-schedules
plan: 01
subsystem: schedule-engine
tags: [kotlin, room, alarmmanager, broadcastreceiver, foreground-service, unit-tests]
requires:
  - phase: 06-schema-migration-v1-v2-headphone-audio-routing
    provides: Room v2 schedule columns (schedule_enabled, schedule_days_mask, schedule_start_minutes, schedule_end_minutes, armed_by_schedule)
provides:
  - Pure-Kotlin ScheduleWindowCalculator (weekday bitmasks, overnight windows, DST-safe ZonedDateTime transitions)
  - ScheduleSummaryFormatter for discrete HomeScreen schedule summaries
  - Atomic Room armBySchedule / disarmIfArmedBySchedule / getScheduledAlarms and manual-stop clearing armed_by_schedule = 0
  - ScheduleAlarmManager with exact/inexact AlarmManager fallback
  - Hilt @AndroidEntryPoint ScheduleReceiver for transitions and BOOT_COMPLETED / time / permission rescheduling
  - Android 14+ tap-to-start notification fallback and MainActivity.onStart() foreground monitoring sync
affects: [07-02-schedule-ui]
tech-stack:
  added: []
  patterns:
    - "Internal testable constructor + @Inject @ApplicationContext constructor for ScheduleAlarmManager"
    - "Atomic armed_by_schedule flag cleared on manual setEnabled/disableAll so window-end disarming never overrides manual user stops"
    - "goAsync() + SupervisorJob + 8s timeout in ScheduleReceiver"
key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatter.kt
    - app/src/main/java/dev/carloslira/cheguei/service/ScheduleAlarmManager.kt
    - app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatterTest.kt
    - app/src/test/java/dev/carloslira/cheguei/service/ScheduleAlarmManagerTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt
    - app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt
    - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
    - app/src/main/java/dev/carloslira/cheguei/MainActivity.kt
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt
decisions:
  - "ScheduleReceiver reschedules all scheduled alarms on BOOT_COMPLETED / TIME_SET / TIMEZONE_CHANGED / MY_PACKAGE_REPLACED / SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED and disarms expired armedBySchedule alarms without re-arming manually stopped ones"
  - "ScheduleAlarmManager uses data URI cheguei://schedule/$alarmId with FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE so cancelForAlarm reliably matches any scheduled START/END PendingIntent"
requirements-completed: [SCHED-01, SCHED-02]
status: complete
commits: 2
plan_head_before: cde6ba42652a11f861a896cfc38120f97699984f
plan_head_after: 812e16baa65b4af8589e3ea513b64b3949a9a6c4
metrics:
  duration: ~6m
  completed: 2026-12-29
---

# Phase 7 Plan 01: Schedule Domain Engine & AlarmManager Core Summary

**Pure-Kotlin DST-safe `ScheduleWindowCalculator`, atomic Room `armed_by_schedule` arm/disarm, `ScheduleAlarmManager` exact/inexact scheduler, `ScheduleReceiver` boot/time handler, and Android 14+ tap-to-start FGS fallback**

## Performance

- **Duration:** ~6 min
- **Completed:** 2026-12-29
- **Tasks:** 2/2
- **Files created:** 7
- **Files modified:** 9

## Accomplishments

- Implemented `ScheduleDays` bitmask constants (`MONDAY..SUNDAY`, `WEEKDAYS_MASK`, `WEEKENDS_MASK`, `ALL_DAYS_MASK`), `ScheduleWindowCalculator` (`isInsideWindow` & `nextTransition` supporting same-day, overnight `startMinutes > endMinutes`, and DST transitions via `ZonedDateTime`), and `ScheduleSummaryFormatter` (`Seg–Sex · 07:00–09:00`).
- Updated `AlarmDao` and `AlarmRepository`/`AlarmRepositoryImpl` with `armBySchedule`, `disarmIfArmedBySchedule`, and `getScheduledAlarms`, while clearing `armed_by_schedule = 0` in `setEnabled` and `disableAll` so manual stops are never overridden at window end.
- Implemented `ScheduleAlarmManager` (`setExactAndAllowWhileIdle` when `canScheduleExactAlarms()` is true, `setAndAllowWhileIdle` fallback), `ScheduleReceiver` (`@AndroidEntryPoint`, `goAsync()`, `android:exported="false"`), `LocationServiceController.tryStartMonitoringFromSchedule()`, `MonitoringNotificationHelper.showScheduleTapToStartNotification()`, `MainActivity.onStart()` foreground sync, and `AndroidManifest.xml` permissions/receiver registration without `ACCESS_BACKGROUND_LOCATION`.
- Added JVM unit tests in `ScheduleWindowCalculatorTest`, `ScheduleSummaryFormatterTest`, `ScheduleAlarmManagerTest`, and extended `AlarmRepositoryImplTest`.

## Task Commits

1. **Task 1: Pure-Kotlin schedule math, summary formatter, and atomic Room arm/disarm path** - `7d3d59a` (feat)
2. **Task 2: AlarmManager scheduler, BOOT_COMPLETED receiver, and Android 14+ tap-to-start fallback** - `812e16b` (feat)

## Deviations from Plan

None - plan executed exactly as written.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.*" --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleAlarmManagerTest"` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — PASSED

## Self-Check: PASSED
