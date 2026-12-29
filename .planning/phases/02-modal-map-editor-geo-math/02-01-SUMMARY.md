---
phase: 02-modal-map-editor-geo-math
plan: 01
subsystem: geo
tags: [maplibre, geojson, haversine, geocoder, kotlin, coroutines, tdd]

# Dependency graph
requires:
  - phase: 01-foundation-persistence-reactive-home
    provides: Domain models (LocationAlarm, TriggerMode), PreferencesDataStore, and MapLibre 13.7.1 dependency
provides:
  - GeoUtils Haversine distance and 64-vertex spherical GeoJSON Polygon generator
  - AlarmEditorUiState immutable form state and D-03 stepped radius mapping (200m..5000m)
  - ReverseGeocoder non-blocking native Android Geocoder wrapper with 4s timeout and offline fallback
affects: [02-02, 02-03, 03-location-engine]

# Actuals
actuals:
  tokens: 4759
  tasks: 2
  commits: 2
commits: 2
plan_head_before: 7ee0f606019c7be1b268fdd6a18b1fcb55c556d1
plan_head_after: fe11d6731d03e50af3af3059f517af9b99fafea2

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Pure-Kotlin spherical geometry decoupled from Android framework for JVM unit testing"
    - "Stepped slider index mapping (0..16 -> 50m steps, 16..56 -> 100m steps) for non-uniform Slider intervals"
    - "API-level branching for Android Geocoder (API 33+ GeocodeListener vs <33 Dispatchers.IO) inside withTimeoutOrNull(4_000L)"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/data/geo/ReverseGeocoder.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt
    - app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt
  modified: []

key-decisions:
  - "Mapped non-uniform D-03 slider steps (50m up to 1000m, 100m above 1000m) via discrete step indices 0..56 in stepIndexToRadius/radiusToStepIndex"
  - "Exposed internal constructor on ReverseGeocoder for deterministic JVM testing of isPresent, exceptions, and 4s timeout without Robolectric"

patterns-established:
  - "GeoJson Ring Closure: 64-vertex spherical circle produces 65 (lng, lat) points with first == last"
  - "Cancellation Safety: rethrow CancellationException before catching platform Geocoder exceptions inside withTimeoutOrNull"

requirements-completed:
  - EDIT-02
  - EDIT-03

coverage:
  - id: D1
    description: "GeoUtils Haversine distance and 64-vertex spherical GeoJSON Polygon generator"
    requirement: "EDIT-03"
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt"
        status: pass
    human_judgment: false
  - id: D2
    description: "AlarmEditorUiState and D-03 stepped radius mapping (200..1000 in 50m steps, 1000..5000 in 100m steps)"
    requirement: "EDIT-03"
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt#stepIndexToRadius and radiusToStepIndex round-trip D-03 steps"
        status: pass
    human_judgment: false
  - id: D3
    description: "Non-blocking ReverseGeocoder with 4s timeout, address formatting, and offline fallback"
    requirement: "EDIT-02"
    verification:
      - kind: unit
        ref: "app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt"
        status: pass
    human_judgment: false

# Metrics
duration: 1 min
completed: 2026-12-29
status: complete
---

# Phase 02 Plan 01: Geo Math, Editor State & Reverse Geocoder Summary

**64-vertex spherical GeoJSON polygon math, Haversine distance, D-03 stepped radius mapping (200m–5000m), and non-blocking native `ReverseGeocoder` with 4-second timeout and offline fallback**

## Performance

- **Duration:** 1 min
- **Started:** 2026-12-29T15:42:17Z
- **Completed:** 2026-12-29T15:43:23Z
- **Tasks:** 2
- **Files modified:** 5

## Accomplishments
- Implemented `GeoUtils` with Haversine `distanceMeters`, spherical great-circle `createCircleCoordinates`, and `createCirclePolygon` producing a closed 65-point `org.maplibre.geojson.Polygon` in `(longitude, latitude)` order.
- Implemented `AlarmEditorUiState` with validation bounds (`MAX_LABEL_LENGTH = 60`, `MAX_ADDRESS_LENGTH = 140`, `200..5000` m radius) and pure `stepIndexToRadius`/`radiusToStepIndex` helpers matching D-03.
- Implemented `@Singleton ReverseGeocoder` with API 33+ `GeocodeListener` and `< 33` `Dispatchers.IO` lookup wrapped in `withTimeoutOrNull(4_000L)`, concise commuter address formatting capped at 140 chars, and clean `null` fallback when offline or unavailable.

## Task Commits

Each task was committed atomically:

1. **Task 1: End-to-end spherical geo math and stepped radius state** - `198b3f7` (feat)
2. **Task 2: Implement non-blocking ReverseGeocoder with 4s timeout and offline fallback** - `fe11d67` (feat)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/domain/geo/GeoUtils.kt` - Haversine distance and 64-vertex spherical GeoJSON `Polygon` builder
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` - Immutable editor UI state, bounds constants, and D-03 stepped radius helpers
- `app/src/main/java/dev/carloslira/cheguei/data/geo/ReverseGeocoder.kt` - Non-blocking native Android `Geocoder` wrapper with 4s timeout and address formatter
- `app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt` - Unit tests for Haversine, 65-point closed ring accuracy across latitudes, and stepped slider round-trips
- `app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt` - Unit tests for `isPresent`, exception swallowing, 4s timeout, and address formatting/capping

## Decisions Made
- Mapped non-uniform D-03 slider steps (`50 m` up to `1000 m`, `100 m` above `1000 m`) via discrete step indices `0..56` in `stepIndexToRadius` / `radiusToStepIndex` so Compose `Slider` renders evenly spaced detents.
- Exposed an `internal` constructor on `ReverseGeocoder` alongside the `@Inject` constructor so `isPresent`, exceptions, and `withTimeoutOrNull(4_000L)` are verified deterministically on the JVM without Robolectric.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `GeoUtils`, `AlarmEditorUiState`, and `ReverseGeocoder` are ready for `AlarmEditorViewModel` and `MapLibreEditorView` in `02-02` and `02-03`.
- No blockers or concerns.

## Self-Check: PASSED

- Verified files exist: `GeoUtils.kt`, `AlarmEditorUiState.kt`, `ReverseGeocoder.kt`, `GeoUtilsTest.kt`, `ReverseGeocoderTest.kt`.
- Verified commits exist in HEAD history: `198b3f7`, `fe11d67`.
- Verified `./gradlew compileDebugKotlin testDebugUnitTest --tests "dev.carloslira.cheguei.domain.geo.GeoUtilsTest" --tests "dev.carloslira.cheguei.data.geo.ReverseGeocoderTest"` exited 0.
