---
phase: 01-foundation-persistence-reactive-home
plan: 05
subsystem: ui
tags: [compose, material3, hilt, viewmodel, stateflow, turbine, mockk]

requires:
  - phase: 01-foundation-persistence-reactive-home
    provides: AlarmRepository, MonitorStateHolder, LocationAlarm, MonitorState, ChegueiTheme (01-01..01-04)
provides:
  - HomeUiState, ActiveMonitorBanner, EditorTarget, and formatDistance helper
  - Hilt HomeViewModel combining AlarmRepository.observeAlarms() and MonitorStateHolder.state
  - ActiveMonitorCard with animated concentric radar pulse and >30s weak-signal warning
  - Reactive Material 3 Dark Mode HomeScreen with active-first list, empty state, and + FAB
affects: [02-maplibre-modal-editor, 03-location-engine]

actuals:
  tokens: 7705
  tasks: 3
  commits: 2
plan_head_before: dfd20edaddea1bee5a75e560145611746865f35f
plan_head_after: 70b9af4c1f511c778c265a91e4a787ebca68df87

tech-stack:
  added: []
  patterns:
    - "Unidirectional Compose state via HomeViewModel.uiState collected with collectAsStateWithLifecycle()"
    - "Pre-Phase 3 fallback ActiveMonitorBanner derived from enabled Room alarms when MonitorState is Idle"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/ActiveMonitorCard.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml

key-decisions:
  - "HomeViewModel derives a fallback ActiveMonitorBanner from enabled Room alarms with remainingDistanceText = null when MonitorStateHolder is Idle prior to Phase 3"

patterns-established:
  - "Clean distance formatting via formatDistance(meters) with no raw ± telemetry"
  - "No swipe-to-delete on HomeScreen; deletion remains inside Phase 2 modal editor (D-04)"

requirements-completed: [HOME-01, HOME-02, HOME-03, HOME-04]

coverage:
  - id: D1
    description: "HomeViewModel combines AlarmRepository and MonitorStateHolder into HomeUiState with clean distance formatting and multi-active toggle delegation"
    requirement: HOME-01
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "HomeScreen renders active-first LazyColumn with Switch toggle preserving multi-active alarms and calm empty state when no alarms exist"
    requirement: HOME-02
    verification:
      - kind: automated_ui
        ref: "./gradlew compileDebugKotlin testDebugUnitTest"
        status: pass
    human_judgment: true
    rationale: "Visual layout, radar pulse animation smoothness, and dark mode contrast on device require human inspection"
  - id: D3
    description: "Tapping + FAB or any saved alarm card dispatches EditorTarget.Create / EditorTarget.Edit on HomeViewModel"
    requirement: HOME-03
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt"
        status: pass
    human_judgment: false
  - id: D4
    description: "ActiveMonitorCard displays discreet >30s weak-signal warning only when MonitorState.Monitoring.isWeakSignal is true"
    requirement: HOME-04
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt"
        status: pass
    human_judgment: false

duration: 2min
completed: 2026-12-29
status: complete
---

# Phase 1 Plan 05: HomeViewModel & Reactive HomeScreen Summary

**Implemented `HomeViewModel`, `HomeUiState`, animated `ActiveMonitorCard`, and reactive Material 3 Dark Mode `HomeScreen` with passing unit tests and full Phase 1 build verification.**

## Performance

- **Duration:** 2 min
- **Started:** 2026-12-29T15:16:52Z
- **Completed:** 2026-12-29T15:18:14Z
- **Tasks:** 3
- **Files modified:** 6

## Accomplishments
- Created `HomeUiState.kt` with `ActiveMonitorBanner`, `EditorTarget`, and `formatDistance(meters)` (`"450 m"` / `"1.4 km"`).
- Created `@HiltViewModel HomeViewModel` combining `AlarmRepository.observeAlarms()`, `MonitorStateHolder.state`, and editor target intents, verified by 5 unit tests in `HomeViewModelTest`.
- Built `ActiveMonitorCard` with `rememberInfiniteTransition` concentric radar pulse rings, nearest active destination nickname, optional `+N outros` badge, and discreet `>30s` weak-signal warning gated on `banner.isWeakSignal`.
- Updated `HomeScreen` with `ChegueiTheme` color tokens, active-first `LazyColumn`, multi-active `Switch` toggles, calm empty state, and `+` FAB / card tap hooks ready for Phase 2's `AlarmEditorSheet`.
- Verified the entire Phase 1 `:app` module compiles and passes all unit tests (`./gradlew compileDebugKotlin testDebugUnitTest`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement HomeUiState, HomeViewModel, and HomeViewModelTest** - `ac5ec29` (feat)
2. **Task 2: Build ActiveMonitorCard and calm HomeScreen with radar pulse, empty state, and + FAB** - `70b9af4` (feat)
3. **Task 3: Run full Phase 1 compilation and unit test suite** - verified with no additional file changes

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` - Immutable UI state, editor target sealed interface, and `formatDistance` helper
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` - Hilt ViewModel combining Room alarms and `MonitorStateHolder`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/ActiveMonitorCard.kt` - Animated radar pulse card with weak-signal warning
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Reactive Dark Mode Home screen with active-first list, empty state, and `+` FAB
- `app/src/main/res/values/strings.xml` - Portuguese commuter-friendly UI strings
- `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` - JVM unit tests for `HomeViewModel` and `formatDistance`

## Decisions Made
- Derived a pre-Phase 3 fallback `ActiveMonitorBanner` from enabled Room alarms when `MonitorStateHolder.state` is `Idle`, displaying `"Monitoramento pronto"` instead of fake coordinates.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 1 (`01-01` through `01-05`) is complete and all unit tests pass.
- Ready for Phase 2 (`ModalBottomSheet` + MapLibre `MapView` + 64-vertex GeoJSON radius + `Geocoder`) wired to `HomeViewModel.onCreateAlarmClick()` / `onEditAlarmClick()`.

## Self-Check: PASSED
- All 6 created/modified files verified on disk.
- Commits `ac5ec29` and `70b9af4` verified in `HEAD`.
- `./gradlew compileDebugKotlin testDebugUnitTest` exited 0.

---
*Phase: 01-foundation-persistence-reactive-home*
*Completed: 2026-12-29*
