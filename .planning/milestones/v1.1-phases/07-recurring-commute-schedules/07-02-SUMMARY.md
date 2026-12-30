---
phase: 07-recurring-commute-schedules
plan: 02
subsystem: schedule-ui
tags: [kotlin, compose, material3, timepicker, viewmodel, unit-tests]
requires:
  - phase: 07-recurring-commute-schedules
    plan: 01
    provides: ScheduleWindowCalculator, ScheduleSummaryFormatter, ScheduleAlarmManager
provides:
  - AlarmEditorUiState scheduleDaysError/scheduleTimeError flags and 07:00-09:00 default constants
  - AlarmEditorViewModel schedule toggles, presets, validation, immediate/deferred arming, and ScheduleAlarmManager sync on save/delete
  - AlarmEditorSheet expandable schedule section with FilterChip presets, 7 weekday chips, Material 3 TimePicker dialog, and inline validation
  - HomeScreen discrete schedule summary on AlarmListItem when scheduleEnabled is true
affects: []
tech-stack:
  added: []
  patterns:
    - "Internal constructor with injectable clock lambda in AlarmEditorViewModel for deterministic schedule window unit tests"
    - "Material 3 AlertDialog + TimePicker(is24Hour = true) wrapper matching Dark Mode surfaceContainerHigh"
key-files:
  created: []
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt
decisions:
  - "AlarmEditorSheet checks schedule validation errors before triggering the monitoring permission rationale dialog so users fix invalid schedule inputs first"
  - "ScheduleTimePickerDialog wraps Material 3 TimePicker(is24Hour = true) inside AlertDialog(containerColor = surfaceContainerHigh) for consistent Dark Mode styling"
requirements-completed: [SCHED-01]
status: complete
commits: 2
plan_head_before: 812e16baa65b4af8589e3ea513b64b3949a9a6c4
plan_head_after: 7b304875955958bf922435b0fb50734e61b8bbe4
metrics:
  duration: ~5m
  completed: 2026-12-29
---

# Phase 7 Plan 02: Schedule Editor UI & Home Card Summary

**Recurring commute schedule controls, inline validation, Material 3 24h TimePicker, immediate/deferred arming, and discrete HomeScreen card summary**

## Performance

- **Duration:** ~5 min
- **Completed:** 2026-12-29
- **Tasks:** 2/2
- **Files created:** 0
- **Files modified:** 6

## Accomplishments

- Extended `AlarmEditorUiState` with `scheduleDaysError`, `scheduleTimeError`, `DEFAULT_SCHEDULE_START_MINUTES` (`420`), and `DEFAULT_SCHEDULE_END_MINUTES` (`540`).
- Updated `AlarmEditorViewModel` with schedule mutators (`onScheduleEnabledChanged`, `onScheduleDayToggled`, `onSchedulePresetSelected`, `onScheduleStartMinutesChanged`, `onScheduleEndMinutesChanged`), weekday/time validation, `ScheduleWindowCalculator.isInsideWindow()` immediate vs. deferred arming on save, and `ScheduleAlarmManager` scheduling/cancellation on save and delete.
- Added 6 unit tests in `AlarmEditorViewModelTest` covering `07:00–09:00` default initialization, empty-days and equal-time validation, inside-window immediate arming, outside-window deferred saving, and delete cancellation.
- Updated `AlarmEditorSheet` with *"Repetir por horário"* switch, `AnimatedVisibility` schedule section, *Seg–Sex* / *Fins de semana* `FilterChip` presets, 7 weekday toggle chips (`S T Q Q S S D`), `Início` / `Fim` buttons opening a Material 3 24-hour `TimePicker` dialog, overnight hint, and inline validation errors.
- Updated `HomeScreen` `AlarmListItem` to display `formatScheduleSummary()` below the radius line when `alarm.scheduleEnabled` is `true`, and added Portuguese strings to `strings.xml`.

## Task Commits

1. **Task 1: AlarmEditorViewModel schedule state, validation, immediate/deferred arming, and ScheduleAlarmManager sync** - `6c6af2f` (feat)
2. **Task 2: AlarmEditorSheet schedule controls with TimePickerDialog and HomeScreen schedule summary** - `7b30487` (feat)

## Deviations from Plan

None - plan executed exactly as written.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — PASSED

## Self-Check: PASSED
