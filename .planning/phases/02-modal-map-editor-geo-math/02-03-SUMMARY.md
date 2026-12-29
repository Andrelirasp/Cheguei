---
phase: 02-modal-map-editor-geo-math
plan: 03
subsystem: ui
tags: [maplibre, compose, modal-bottom-sheet, geojson, geocoder, material3]

requires:
  - phase: 02-modal-map-editor-geo-math
    provides: GeoUtils 64-vertex polygon generator, ReverseGeocoder, AlarmEditorViewModel, and AlarmEditorUiState
provides:
  - MapLibreEditorView with textureMode(true), lifecycle forwarding, touch-intercept isolation, and 64-vertex GeoJsonSource + FillLayer/LineLayer
  - AlarmEditorSheet ModalBottomSheet with stepped radius slider, nickname validation, ENTER/EXIT mode chips, audio/vibration switches, save, and confirmed delete
  - HomeScreen wired to open and dismiss AlarmEditorSheet via HomeUiState.editorTarget
affects: [03-location-engine, 04-trigger-audio]

actuals:
  tokens: 7810
  tasks: 3
  commits: 3
  plan_head_before: 13a8742d47ede2f8d52f1ff135cb75901b109de0
  plan_head_after: 70b7daa47ca719038253c49a8b29d3f684344487

tech-stack:
  added: []
  patterns:
    - "MapLibre AndroidView inside Compose ModalBottomSheet with MapLibreMapOptions.textureMode(true), LifecycleEventObserver, and requestDisallowInterceptTouchEvent(true)"
    - "In-place GeoJsonSource.setGeoJson() updates via LaunchedEffect for 60fps radius slider dragging without reloading map style"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/MapLibreEditorView.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml

key-decisions:
  - "Rendered the center pin dot using CircleLayer on a dedicated pin-source while keeping the alarm radius strictly on GeoJsonSource + FillLayer/LineLayer"
  - "Animated MapLibre camera only when (latitude, longitude) changes so dragging the radius slider does not fight user pan gestures"

patterns-established:
  - "ModalBottomSheet map interop: textureMode(true) + OnTouchListener(requestDisallowInterceptTouchEvent) + isDisposed guard on async callbacks"

requirements-completed:
  - EDIT-01
  - EDIT-02
  - EDIT-03
  - EDIT-04
  - EDIT-05

coverage:
  - id: D1
    description: "MapLibreEditorView hosts MapView with textureMode(true), OpenFreeMap Dark style, lifecycle forwarding, touch isolation, and 64-vertex GeoJsonSource"
    requirement: "EDIT-01"
    verification:
      - kind: unit
        ref: "./gradlew compileDebugKotlin testDebugUnitTest assembleDebug"
        status: pass
    human_judgment: true
    rationale: "Visual rendering of OpenFreeMap Dark tiles, touch-drag isolation inside ModalBottomSheet, and smooth 60fps polygon updates require on-device visual/gesture verification"
  - id: D2
    description: "AlarmEditorSheet implements map tap geocoding status, stepped 200m-5000m radius slider, nickname validation, ENTER/EXIT chips, switches, save, and confirmed delete"
    requirement: "EDIT-04"
    verification:
      - kind: unit
        ref: "./gradlew compileDebugKotlin testDebugUnitTest assembleDebug"
        status: pass
    human_judgment: true
    rationale: "End-to-end modal sheet layout, keyboard/scroll ergonomics, and delete confirmation dialog flow require interactive UAT"
  - id: D3
    description: "HomeScreen wired to open/dismiss AlarmEditorSheet via HomeUiState.editorTarget"
    requirement: "EDIT-05"
    verification:
      - kind: unit
        ref: "./gradlew compileDebugKotlin testDebugUnitTest assembleDebug"
        status: pass
    human_judgment: false

duration: 3min
completed: 2026-12-29
status: complete
---

# Phase 2 Plan 03: Modal Map Editor UI & Home Wiring Summary

**Built `MapLibreEditorView` with `textureMode(true)` and 64-vertex GeoJSON perimeter, `AlarmEditorSheet` (`ModalBottomSheet`), and wired the editor directly into `HomeScreen`.**

## Performance

- **Duration:** 3 min
- **Started:** 2026-12-29T15:45:30Z
- **Completed:** 2026-12-29T15:48:30Z
- **Tasks:** 3
- **Files modified:** 4

## Accomplishments
- Implemented `MapLibreEditorView` using `MapLibreMapOptions.createFromAttributes(context).textureMode(true)`, keyless OpenFreeMap Dark style (`https://tiles.openfreemap.org/styles/dark`), `LifecycleEventObserver` forwarding + `onDestroy()` disposal guard, `requestDisallowInterceptTouchEvent(true)` touch isolation, and `GeoJsonSource("radius-source")` updated in place with `GeoUtils.createCirclePolygon`.
- Implemented `AlarmEditorSheet` (`ModalBottomSheet` with `skipPartiallyExpanded = true`) featuring non-blocking geocoding status/coordinate fallback, stepped radius slider (`200 m`–`5 km`), `Apelido da parada` validation, `Avise ao chegar` (`ENTER`) / `Avise ao sair` (`EXIT`) chips, `Som gradual` / `Vibração` switches, save CTA, and `Excluir este alarme?` confirmation `AlertDialog`.
- Replaced the Phase 1 snackbar placeholder in `HomeScreen` with `AlarmEditorSheet` driven by `HomeUiState.editorTarget`.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement MapLibreEditorView with textureMode, lifecycle, touch isolation, and 64-vertex GeoJsonSource** - `53949a1` (feat)
2. **Task 2: Implement AlarmEditorSheet and add Portuguese UI strings** - `2f2d6d3` (feat)
3. **Task 3: Wire AlarmEditorSheet into HomeScreen and run full Phase 2 build & unit test suite** - `70b7daa` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/MapLibreEditorView.kt` - Compose `AndroidView` hosting MapLibre `MapView` with `textureMode`, lifecycle, touch isolation, and 64-vertex `GeoJsonSource`.
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` - `ModalBottomSheet` alarm editor with map, slider, form controls, and delete confirmation dialog.
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Wired `AlarmEditorSheet` to `HomeUiState.editorTarget`.
- `app/src/main/res/values/strings.xml` - Added all Portuguese editor and dialog strings per `02-UI-SPEC.md`.

## Decisions Made
- Rendered the center pin dot with `CircleLayer` on `pin-source` while keeping the geographic radius perimeter strictly on `GeoJsonSource("radius-source")` + `FillLayer` + `LineLayer`.
- Animated the MapLibre camera only when `(latitude, longitude)` changes so dragging the radius slider stays smooth without overriding manual map panning.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Phase 2 (`Modal Map Editor & Geo Math`) is complete with all 3 plans executed and `./gradlew compileDebugKotlin testDebugUnitTest assembleDebug` passing.
- Ready for Phase 3 (`Location Engine & Background Monitoring`) to consume persisted `LocationAlarm` entries and `GeoUtils.distanceMeters`.

## Self-Check: PASSED

---
*Phase: 02-modal-map-editor-geo-math*
*Completed: 2026-12-29*
