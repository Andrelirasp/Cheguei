# Phase 2: Modal Map Editor & Geo Math - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Deliver the single `ModalBottomSheet` alarm editor over `HomeScreen` hosting MapLibre `13.7.1` (`MapView` with `textureMode(true)` and OpenFreeMap Dark style `https://tiles.openfreemap.org/styles/dark`), 64-vertex spherical `Polygon` radius rendering via `GeoJsonSource` + `FillLayer`/`LineLayer`, native Android `Geocoder` reverse geocoding with timeout and offline fallback, radius slider (`200m`–`5000m`), trigger mode (`ENTER` / `EXIT`), gradual volume & vibration toggles, and alarm save/delete persistence in Room.

Background location monitoring (`LocationMonitorService`) belongs to Phase 3; lock-screen trigger (`AlarmTriggerActivity`) and audio belong to Phase 4.

</domain>

<decisions>
## Implementation Decisions

### Map Camera & Pin Placement
- **D-01:** When creating a new alarm (`+`), if `ACCESS_FINE_LOCATION` is already granted, center the MapLibre camera on the device's current/last-known position; if permission is not yet granted, open at a national default coordinate (e.g., São Paulo `-23.5505, -46.6333`) without interrupting the user with a permission dialog on editor open.
- **D-02:** Direct map tap (`onMapClick`) moves the destination pin to the tapped coordinate and triggers native `Geocoder` reverse geocoding to auto-fill the street address (with non-blocking timeout and offline coordinate fallback).

### Radius Slider & Defaults
- **D-03:** Default trigger radius for new alarms is `500 m` (read/persisted via `PreferencesDataStore`). Slider spans `200 m` to `5000 m` with stepped increments: `50 m` steps up to `1000 m`, and `100 m` steps above `1000 m`.

### Save & Delete Behavior
- **D-04:** Deleting an existing alarm inside the modal editor requires a quick confirmation dialog (*"Excluir este alarme?"*) before removing it from Room, protecting tired commuters from accidental deletion.
- **D-05:** Newly created alarms default to `isEnabled = true` when saved so the user immediately activates monitoring/readiness without a redundant second toggle on Home.

### Agent's Discretion
- Exact `ModalBottomSheet` layout proportions, `MapView` height, and `requestDisallowInterceptTouchEvent(true)` touch-intercept implementation to prevent vertical sheet drag conflicts.
- Exact `FillLayer` / `LineLayer` opacity, stroke width, and pin marker visual styling on the OpenFreeMap Dark map using `ChegueiTheme` tokens.
- Optional "Minha localização" quick-center button inside the map container when `ACCESS_FINE_LOCATION` is granted.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Scope & Guardrails
- `.planning/PROJECT.md` — Core value, locked constraints (MapLibre `13.7.1`, OpenFreeMap Dark `https://tiles.openfreemap.org/styles/dark`, `GeoJsonSource` + 64-vertex spherical `Polygon`, NEVER `CircleLayer`)
- `.planning/REQUIREMENTS.md` — Phase 2 requirements (`EDIT-01`..`EDIT-05`)
- `.agents/skills/cheguei-guardrails/SKILL.md` — Enforced architectural invariants (`textureMode(true)`, `DisposableEffect` + `LifecycleEventObserver`, `requestDisallowInterceptTouchEvent(true)`)

### Research & Prior Phase Artifacts
- `.planning/research/STACK.md` — MapLibre Native `13.7.1`, Play Services Location `21.4.0`, Coroutines Play Services `1.11.0`
- `.planning/research/ARCHITECTURE.md` — `GeoUtils` (64-vertex spherical polygon + Haversine), `ReverseGeocoder`, `AlarmEditorSheet`, `AlarmEditorViewModel`
- `.planning/phases/01-foundation-persistence-reactive-home/01-05-SUMMARY.md` — Existing `HomeViewModel.editorTarget` hook and `HomeScreen` integration point

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `dev.carloslira.cheguei.ChegueiApp` already calls `MapLibre.getInstance(this)` in `onCreate()`.
- `dev.carloslira.cheguei.ui.home.HomeViewModel` already exposes `HomeUiState.editorTarget` (`EditorTarget.Create` / `EditorTarget.Edit(alarmId)`) ready to drive `ModalBottomSheet` in Phase 2.
- `dev.carloslira.cheguei.data.repository.AlarmRepository` and `PreferencesDataStore` (`defaultRadiusMeters`, `gradualVolumeDefault`, `vibrationDefault`) are implemented and tested.
- User uploaded an official app icon asset at `.gemini/antigravity/brain/80dd3ed2-1760-46bb-afdb-a62a78b1adc6/.user_uploaded/media_1798558370168_3044e74a.jpg` (available if launcher icon polish is included).

</code_context>

<deferred>
## Deferred Ideas

None — discussion stayed within Phase 2 scope.

</deferred>

---
*Phase: 02-modal-map-editor-geo-math*
*Context gathered: 2026-12-29*
