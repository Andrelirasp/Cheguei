---
phase: 02-modal-map-editor-geo-math
plan: 02
subsystem: ui
tags: [hilt, viewmodel, stateflow, geocoder, datastore, room, junit, mockk]

# Dependency graph
requires:
  - phase: 02-modal-map-editor-geo-math
    provides: AlarmEditorUiState, stepIndexToRadius, ReverseGeocoder, and GeoUtils from 02-01
  - phase: 01-foundation-persistence-reactive-home
    provides: AlarmRepository, PreferencesDataStore, and HomeViewModel.editorTarget
provides:
  - AlarmEditorViewModel managing create/edit initialization, permission-safe location lookup, reverse geocoding, stepped radius updates, validation, save, and confirmed delete
  - HomeViewModel.onDismissEditor() hook for ModalBottomSheet dismissal
  - Unit tests in AlarmEditorViewModelTest and updated HomeViewModelTest
affects:
  - 02-03 (AlarmEditorSheet and HomeScreen ModalBottomSheet integration)

# Actuals (#2632)
actuals:
  tokens: 6001
  tasks: 2
  commits: 2
plan_head_before: 8c18c6bd1b88ccfaf3fe8e3c4595bd9d65f0c34d
plan_head_after: f42fc08d034bd4ac4258e4b83d079ca12ce4474f

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Internal constructor with permission/location provider lambdas for deterministic JVM unit testing of @HiltViewModel"
    - "Cancel-previous-job pattern for in-flight reverse geocoding on rapid map taps"
    - "In-flight guard (isSaving || isDeleting) preventing duplicate Room writes on rapid double-tap"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt

key-decisions:
  - "Gated LocationManager last-known location lookup behind ACCESS_FINE_LOCATION checkSelfPermission + SecurityException catch, defaulting to São Paulo (-23.5505, -46.6333) without prompting permission (D-01)"
  - "Retained HomeViewModel.onDismissEditorPlaceholder delegating to onDismissEditor() until Plan 02-03 updates HomeScreen"

patterns-established:
  - "Editor ViewModel owns all DataStore defaults, nickname/address sanitization, and Room persistence"

requirements-completed:
  - EDIT-02
  - EDIT-03
  - EDIT-04
  - EDIT-05

coverage:
  - id: D1
    description: "Create mode seeds 500 m radius, gradualVolume, and vibrationEnabled from PreferencesDataStore and centers on last-known location only when ACCESS_FINE_LOCATION is granted, otherwise falling back to São Paulo (-23.5505, -46.6333)"
    requirement: EDIT-03
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#openFor Create loads DataStore defaults and falls back to Sao Paulo when location is unavailable"
        status: pass
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#openFor Create uses lastKnownLocation when permission is granted"
        status: pass
    human_judgment: false
  - id: D2
    description: "Edit mode loads existing LocationAlarm by ID and pre-fills all form fields"
    requirement: EDIT-04
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#openFor Edit loads existing LocationAlarm and populates all fields"
        status: pass
    human_judgment: false
  - id: D3
    description: "Coordinate selection cancels stale geocode jobs, calls ReverseGeocoder, and clears address to empty string on null fallback"
    requirement: EDIT-02
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#onCoordinateSelected updates coordinates and clears address when ReverseGeocoder returns null"
        status: pass
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#onCoordinateSelected cancels stale in-flight geocode job on rapid taps"
        status: pass
    human_judgment: false
  - id: D4
    description: "Save validates non-blank nickname (<= 60 chars), caps address (<= 140 chars), sets isEnabled = true on create, and prevents duplicate concurrent writes"
    requirement: EDIT-05
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#onSaveClick rejects blank nickname with labelError and clears error on edit"
        status: pass
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#onSaveClick trims fields, sets isEnabled true on create, and prevents duplicate concurrent saves"
        status: pass
    human_judgment: false
  - id: D5
    description: "Delete confirmation state gates AlarmRepository.deleteById and HomeViewModel.onDismissEditor clears editorTarget"
    requirement: EDIT-05
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt#onDeleteRequest shows confirmation and onDeleteConfirm deletes alarm via repository"
        status: pass
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt#onCreateAlarmClick and onEditAlarmClick update editorTarget and dismiss clears it"
        status: pass
    human_judgment: false

# Metrics
duration: 1min
completed: 2026-12-29
status: complete
---

# Phase 02 Plan 02: AlarmEditorViewModel & HomeViewModel Hook Summary

**Hilt-injected `AlarmEditorViewModel` orchestrating permission-safe camera initialization, async reverse geocoding with cancellation, stepped radius updates, nickname/address sanitization, and confirmed delete, backed by full JVM unit tests**

## Performance

- **Duration:** 1min
- **Started:** 2026-12-29T15:43:58Z
- **Completed:** 2026-12-29T15:44:59Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments
- Implemented `AlarmEditorViewModel` supporting Create and Edit flows, DataStore defaults (`500 m` radius, `gradualVolume`, `vibrationEnabled`), and permission-safe `LocationManager` lookup with São Paulo (`-23.5505, -46.6333`) fallback.
- Added job-cancelling `ReverseGeocoder` integration, stepped radius mapping (`50 m` up to `1000 m`, `100 m` above), nickname/address validation, `isEnabled = true` default on create, concurrent-save/delete guards, and delete confirmation state.
- Added `HomeViewModel.onDismissEditor()` and verified all behaviors in `AlarmEditorViewModelTest` and `HomeViewModelTest`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement AlarmEditorViewModel and HomeViewModel.onDismissEditor** - `d0bf5ec` (feat)
2. **Task 2: Add AlarmEditorViewModelTest and update HomeViewModelTest** - `f42fc08` (test)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` - Hilt ViewModel managing alarm create/edit state, geocoding, validation, save, and delete.
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` - Added `onDismissEditor()` hook for `ModalBottomSheet`.
- `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` - Unit tests for create/edit initialization, D-01..D-05 rules, geocode cancellation, and validation.
- `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` - Extended to verify `onDismissEditor()`.

## Decisions Made
- Used an `internal constructor` on `AlarmEditorViewModel` accepting `hasLocationPermissionProvider` and `lastKnownLocationProvider` lambdas so JVM unit tests can test D-01 permission/fallback branches without Robolectric.
- Kept `HomeViewModel.onDismissEditorPlaceholder()` delegating to `onDismissEditor()` so `HomeScreen.kt` continues to compile until Plan 02-03 wires `AlarmEditorSheet`.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- `AlarmEditorViewModel` and `HomeViewModel.onDismissEditor()` are ready for `AlarmEditorSheet` and `HomeScreen` integration in Plan 02-03.

## Self-Check: PASSED

- FOUND: `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt`
- FOUND: `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt`
- FOUND: `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt`
- FOUND: `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt`
- FOUND: `d0bf5ec` (Task 1 commit)
- FOUND: `f42fc08` (Task 2 commit)

---
*Phase: 02-modal-map-editor-geo-math*
*Completed: 2026-12-29*
