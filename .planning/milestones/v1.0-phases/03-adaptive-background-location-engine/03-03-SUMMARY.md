---
phase: 03-adaptive-background-location-engine
plan: 03
subsystem: ui-permissions-battery
tags: [permissions, battery-optimization, compose, viewmodel, location-service-controller, unit-tests]
status: complete
requirements-completed: [LOC-05]
requires:
  - phase: 03-adaptive-background-location-engine
    plan: 02
    provides: LocationMonitorService, LocationServiceController, MonitoringNotificationHelper
provides:
  - Just-in-Time ACCESS_FINE_LOCATION and POST_NOTIFICATIONS (API 33+) permission rationale and launchers in HomeScreen and AlarmEditorSheet
  - Permission-denial isEnabled = false fallback (D-01) and LocationServiceController.syncMonitoring wiring
  - Discreet OEM battery optimization banner on HomeScreen with ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS and fallback (D-02)
affects: [04-01, home-ui, alarm-editor]
tech-stack:
  added: []
  patterns:
    - Just-in-Time runtime permission rationale dialog before RequestMultiplePermissions launcher
    - Lifecycle ON_RESUME refresh of PowerManager.isIgnoringBatteryOptimizations
    - Safe Settings intent launch with ActivityNotFoundException fallback to app details
key-files:
  created: []
  modified:
    - app/src/main/res/values/strings.xml
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt
key-decisions:
  - "Kept shared Compose permission helper functions (requiredMonitoringPermissions, hasMonitoringPermissions, areMonitoringPermissionsGranted, MonitoringPermissionRationaleDialog) internal in HomeScreen.kt so AlarmEditorSheet reuses them without adding unscheduled files."
  - "Checked remaining enabled alarms via firstOrNull().orEmpty() in HomeViewModel.onToggleAlarm and AlarmEditorViewModel.onSaveClick so disabling or permission-denied saving never stops LocationMonitorService while another alarm remains active."
metrics:
  duration: 2m 5s
  completed: 2026-12-29
commits: 2
plan_head_before: cae6d86bbce6265b0992eb396c577c97ca0151c4
plan_head_after: 671454890212cb4827397e23a0f1b4caa48610ce
actuals:
  tokens: 8861
  tasks: 2
  commits: 2
---

# Phase 03 Plan 03: Just-in-Time Permissions, Service Sync & OEM Battery Banner Summary

**Wired `LocationServiceController` into `HomeViewModel` and `AlarmEditorViewModel`, added Just-in-Time `ACCESS_FINE_LOCATION` / `POST_NOTIFICATIONS` (API 33+) rationale and launchers with `isEnabled = false` denial fallback, and added the discreet OEM battery optimization banner to `HomeScreen`.**

## Performance

- **Duration:** 2m 5s
- **Tasks:** 2/2 completed
- **Files created:** 0
- **Files modified:** 8

## Accomplishments

- Added `showBatteryOptimizationBanner` to `HomeUiState` and updated `HomeViewModel` to combine `PreferencesDataStore.batteryPromptDismissed` and `PowerManager.isIgnoringBatteryOptimizations()` (`refreshBatteryOptimizationStatus()`, `onDismissBatteryBanner()`), plus `LocationServiceController.syncMonitoring(...)` on `onToggleAlarm`.
- Updated `AlarmEditorViewModel.onSaveClick(permissionsGranted, onSaved)` to save alarms with `isEnabled = false` when permissions are denied (D-01) and sync `LocationServiceController` after `upsert`.
- Added calm Portuguese permission rationale and OEM battery banner strings in `strings.xml`.
- Wired Just-in-Time `MonitoringPermissionRationaleDialog` + `RequestMultiplePermissions` into `HomeScreen` (on alarm toggle ON) and `AlarmEditorSheet` (on saving an enabled/new alarm), and rendered `BatteryOptimizationBanner` on `HomeScreen` with `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` and `ACTION_APPLICATION_DETAILS_SETTINGS` fallback (D-02).

## Task Commits

1. **Task 1: Wire LocationServiceController and battery banner state into HomeViewModel and AlarmEditorViewModel** — `8d95290` (`feat(03-03): wire LocationServiceController and battery banner state into ViewModels`)
2. **Task 2: Add Just-in-Time permission rationale/launchers and OEM battery optimization banner in Compose UI** — `6714548` (`feat(03-03): add Just-in-Time permission rationale and OEM battery optimization banner`)

## Verification Results

- `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest" --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"`: `BUILD SUCCESSFUL` (17 tests, 0 failures, 0 skipped, 0 errors — `HomeViewModelTest`: 7, `AlarmEditorViewModelTest`: 10)
- `./gradlew compileDebugKotlin`: `BUILD SUCCESSFUL`
- `./gradlew testDebugUnitTest`: `BUILD SUCCESSFUL` (61 tests, 0 failures, 0 skipped, 0 errors across all 10 test suites)

## Deviations from Plan

None - plan executed exactly as written.

## Self-Check: PASSED

- Modified files verified on disk: `strings.xml`, `HomeUiState.kt`, `HomeViewModel.kt`, `HomeScreen.kt`, `AlarmEditorViewModel.kt`, `AlarmEditorSheet.kt`, `HomeViewModelTest.kt`, `AlarmEditorViewModelTest.kt`.
- Task commits verified in git history: `8d95290`, `6714548`.
