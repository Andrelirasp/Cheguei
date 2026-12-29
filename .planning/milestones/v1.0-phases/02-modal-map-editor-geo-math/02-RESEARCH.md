# Phase 2: Modal Map Editor & Geo Math - Research

**Researched:** 2026-12-29
**Domain:** Android Jetpack Compose `ModalBottomSheet` + MapLibre Native Android SDK `13.7.1` + Spherical GeoJSON Math + Native Android `Geocoder`
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** When creating a new alarm (`+`), if `ACCESS_FINE_LOCATION` is already granted, center the MapLibre camera on the device's current/last-known position; if permission is not yet granted, open at a national default coordinate (e.g., São Paulo `-23.5505, -46.6333`) without interrupting the user with a permission dialog on editor open.
- **D-02:** Direct map tap (`onMapClick`) moves the destination pin to the tapped coordinate and triggers native `Geocoder` reverse geocoding to auto-fill the street address (with non-blocking timeout and offline coordinate fallback).
- **D-03:** Default trigger radius for new alarms is `500 m` (read/persisted via `PreferencesDataStore`). Slider spans `200 m` to `5000 m` with stepped increments: `50 m` steps up to `1000 m`, and `100 m` steps above `1000 m`.
- **D-04:** Deleting an existing alarm inside the modal editor requires a quick confirmation dialog (*"Excluir este alarme?"*) before removing it from Room, protecting tired commuters from accidental deletion.
- **D-05:** Newly created alarms default to `isEnabled = true` when saved so the user immediately activates monitoring/readiness without a redundant second toggle on Home.

### the agent's Discretion
- Exact `ModalBottomSheet` layout proportions, `MapView` height, and `requestDisallowInterceptTouchEvent(true)` touch-intercept implementation to prevent vertical sheet drag conflicts.
- Exact `FillLayer` / `LineLayer` opacity, stroke width, and pin marker visual styling on the OpenFreeMap Dark map using `ChegueiTheme` tokens.
- Optional "Minha localização" quick-center button inside the map container when `ACCESS_FINE_LOCATION` is granted.

### Deferred Ideas (OUT OF SCOPE)
None — discussion stayed within Phase 2 scope.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| EDIT-01 | User creates or edits an alarm inside a single `ModalBottomSheet` over Home hosting MapLibre `13.7.1` (`MapView` with `textureMode(true)`, OpenFreeMap Dark style, zero API key) without vertical pan gesture conflicts. | Verified `MapLibreMapOptions.createFromAttributes(context).textureMode(true)`, `Style.Builder().fromUri("https://tiles.openfreemap.org/styles/dark")`, `DisposableEffect` + `LifecycleEventObserver`, and `OnTouchListener` calling `requestDisallowInterceptTouchEvent(true)` inside `ModalBottomSheet` (`material3:1.5.0`). |
| EDIT-02 | User taps the map to place a pin and sees the street address auto-filled via native Android `Geocoder` (with non-blocking timeout and offline fallback). | Verified `MapLibreMap.addOnMapClickListener` + `Geocoder` API 33+ async `getFromLocation(lat, lng, 1, GeocodeListener)` and legacy `< 33` synchronous `getFromLocation(lat, lng, 1)` on `Dispatchers.IO` wrapped in `withTimeoutOrNull(4_000L)`. |
| EDIT-03 | User adjusts trigger radius (200m–5000m) via slider and sees the geographic meter-accurate perimeter update at 60fps using `GeoJsonSource` + 64-vertex spherical `Polygon` (`FillLayer` + `LineLayer`). | Verified `GeoUtils` spherical destination-point formula (`6_371_000.0` m Earth radius), `Polygon.fromLngLats(listOf(ring))`, `FeatureCollection.fromFeature(Feature.fromGeometry(polygon))`, and in-place `geoJsonSource.setGeoJson(featureCollection)`. |
| EDIT-04 | User enters a short nickname (e.g., "Casa", "Trabalho"), chooses *"Avise ao chegar"* (`ENTER`) or *"Avise ao sair"* (`EXIT`), and toggles *Som gradual* and *Vibração* in the same sheet. | `AlarmEditorViewModel` holds form state (`label`, `triggerMode`, `gradualVolume`, `vibrationEnabled`), enforces 60-char limit matching `AlarmRepositoryImpl` (`MAX_LABEL_LENGTH = 60`), and seeds defaults from `PreferencesDataStore`. |
| EDIT-05 | User can save or delete the alarm directly from the modal editor. | `AlarmEditorViewModel.save()` upserts to `AlarmRepository` with `isEnabled = true` on create (D-05); `AlarmEditorViewModel.delete()` deletes via `AlarmRepository.deleteById(id)` after confirmation dialog (D-04). |
</phase_requirements>

## Project Constraints (from GEMINI.md)

- **Map SDK & Style (Locked):** `org.maplibre.gl:android-sdk:13.7.1` with OpenFreeMap dark style `https://tiles.openfreemap.org/styles/dark` (zero API key, zero billing). `ChegueiApp` already calls `MapLibre.getInstance(this)` in `onCreate()` `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/ChegueiApp.kt:8-12]`.
- **Radius Rendering (Locked):** Must use `GeoJsonSource` + 64-vertex spherical `Polygon` + `FillLayer`/`LineLayer` updated via `setGeoJson()` — **NEVER** `CircleLayer` for the alarm radius (renders in screen pixels, not geographic meters).
- **ModalBottomSheet Interop (Locked via `cheguei-guardrails`):** Always configure `MapLibreMapOptions.createFromAttributes(context).textureMode(true)`, forward `ON_CREATE`/`ON_START`/`ON_RESUME`/`ON_PAUSE`/`ON_STOP`/`ON_DESTROY` via `DisposableEffect` + `LifecycleEventObserver`, call `mapView.onDestroy()` on dispose, and prevent sheet-drag hijacking via `requestDisallowInterceptTouchEvent(true)`.
- **Toolchain (Locked):** AGP `9.1.1` with built-in Kotlin `2.2.10` and KSP `2.3.16`; do **NOT** apply `org.jetbrains.kotlin.android` or `kapt`.
- **Verification Gate (from global rules):** After editing `.kt` files, run `./gradlew compileDebugKotlin` (and `./gradlew testDebugUnitTest`).

## Summary

Phase 2 builds the single `ModalBottomSheet` alarm editor over `HomeScreen` (`HomeViewModel.uiState.editorTarget` is already wired in `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt:21-74]`), the pure-Kotlin spherical geometry utility (`GeoUtils` for Haversine distance and 64-vertex GeoJSON polygons), and the non-blocking native `ReverseGeocoder` wrapper. All required dependencies (`org.maplibre.gl:android-sdk:13.7.1`, `androidx.compose.material3:1.5.0`, `hilt-android:2.61`, `kotlinx-coroutines-android:1.11.0`) are already declared in `gradle/libs.versions.toml` and `app/build.gradle.kts` — **zero new external packages are needed in Phase 2**.

The highest-risk technical area is hosting MapLibre's `MapView` inside Jetpack Compose's `ModalBottomSheet`. By inspecting `android-sdk-13.7.1.aar` and `material3-android-1.5.0.aar` directly, we confirmed the exact APIs: `MapLibreMapOptions.createFromAttributes(context).textureMode(true)` prevents black-box clipping during sheet animations, `OnTouchListener` calling `view.parent?.requestDisallowInterceptTouchEvent(true)` on `ACTION_DOWN`/`ACTION_MOVE` isolates map pan/zoom from both the `ModalBottomSheet` drag gesture and any vertical scroll container, and `GeoJsonSource.setGeoJson(FeatureCollection)` updates the 64-vertex `Polygon` in-place without recreating style layers.

The second key area is `ReverseGeocoder` reliability: `Geocoder.getFromLocation(double, double, int, GeocodeListener)` was added in API 33, while `minSdk = 26` `[VERIFIED: app/build.gradle.kts:14]` requires supporting API 26–32 via synchronous `getFromLocation(double, double, int)` on `Dispatchers.IO`. Wrapping both paths in `withTimeoutOrNull(4_000L)` and cancelling any in-flight geocode job when the user taps a new coordinate guarantees non-blocking UI and clean offline fallback to formatted coordinates.

**Primary recommendation:** Implement `GeoUtils` in `domain/geo/`, `ReverseGeocoder` in `ui/editor/`, `AlarmEditorViewModel` (Hilt-injected with `AlarmRepository` and `PreferencesDataStore`), `MapLibreEditorView` (`AndroidView` + `textureMode(true)` + `GeoJsonSource`), and `AlarmEditorSheet` (`ModalBottomSheet` wired to `HomeScreen` via `uiState.editorTarget`).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Haversine distance & 64-vertex spherical `Polygon` math | Domain (`domain/geo/GeoUtils.kt`) | UI (`MapLibreEditorView`) | Pure Kotlin math with zero Android dependencies; unit-tested on JVM and reused in Phase 3 `LocationMonitorService` |
| Reverse geocoding (`lat, lng` → street address) | Platform / UI Helper (`ui/editor/ReverseGeocoder.kt`) | `AlarmEditorViewModel` | Encapsulates Android `Geocoder` API 33+ vs `< 33` branching, `Dispatchers.IO`, and timeout/offline fallback |
| Editor form state, validation, save/delete orchestration | Presentation (`ui/editor/AlarmEditorViewModel.kt`) | Data (`AlarmRepository`, `PreferencesDataStore`) | Survives recomposition, enforces 60-char label rule, reads `500 m` / audio / vibration defaults, and persists to Room |
| Map rendering, gesture isolation, & sheet UI | UI (`ui/editor/MapLibreEditorView.kt`, `AlarmEditorSheet.kt`) | `HomeScreen.kt` | Renders MapLibre `13.7.1` with `textureMode(true)`, forwards lifecycle, and binds `HomeUiState.editorTarget` |

## Standard Stack

All libraries for Phase 2 are **already configured** in `gradle/libs.versions.toml` `[VERIFIED: gradle/libs.versions.toml:1-58]` and `app/build.gradle.kts` `[VERIFIED: app/build.gradle.kts:45-84]`:

### Core (Already Installed)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.maplibre.gl:android-sdk` | `13.7.1` | Vector map rendering (`MapView`, `GeoJsonSource`, `FillLayer`, `LineLayer`, `CircleLayer` for center pin dot) | Locked in `PROJECT.md`; zero API key with OpenFreeMap Dark style `[VERIFIED: gradle/libs.versions.toml:13]` |
| `androidx.compose.material3` | `1.5.0` (via Compose BOM `2026.03.01`) | `ModalBottomSheet`, `Slider`, `FilterChip`, `Switch`, `OutlinedTextField`, `AlertDialog` | Locked UI framework `[VERIFIED: gradle/libs.versions.toml:4]` |
| `com.google.dagger:hilt-android` | `2.61` | `@HiltViewModel` injection for `AlarmEditorViewModel` | Locked DI framework `[VERIFIED: gradle/libs.versions.toml:8]` |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | `1.11.0` | `suspendCancellableCoroutine`, `withTimeoutOrNull`, `Dispatchers.IO` | Locked async runtime `[VERIFIED: gradle/libs.versions.toml:12]` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `android.location.LocationManager` for initial camera last-known location (D-01) | `FusedLocationProviderClient` (`play-services-location`) | `play-services-location` is not yet in `app/build.gradle.kts` (scheduled for Phase 3); `LocationManager.getLastKnownLocation` works with zero new dependencies and falls back cleanly to São Paulo (`-23.5505, -46.6333`). |
| `CircleLayer` (3–6dp) for center pin dot | `SymbolLayer` with bitmap icon | `CircleLayer` with `circleRadius(7f)` + `circleStrokeWidth(2.5f)` renders a crisp, zero-asset center dot at the pin coordinate without bitmap density/loading boilerplate. (**Never** use `CircleLayer` for the alarm radius!) |

**Installation:** No new Gradle dependencies required for Phase 2.

## Package Legitimacy Audit

No new external packages are introduced in Phase 2. `org.maplibre.gl:android-sdk:13.7.1` is already declared in `gradle/libs.versions.toml` and resolved in the local Gradle cache (`android-sdk-13.7.1.aar` + `android-sdk-geojson-6.0.1.jar`) `[VERIFIED: ~/.gradle/caches/modules-2/files-2.1/org.maplibre.gl/android-sdk/13.7.1]`.

## Architecture Patterns

### System Architecture Diagram

```
HomeScreen (observes HomeUiState.editorTarget)
  │
  ▼ (editorTarget != null)
AlarmEditorSheet (ModalBottomSheet, skipPartiallyExpanded = true)
  ├──▶ MapLibreEditorView (AndroidView + MapView(textureMode = true))
  │       ├── OnTouchListener ──▶ parent.requestDisallowInterceptTouchEvent(true)
  │       ├── OnMapClickListener ──▶ ViewModel.onCoordinateSelected(lat, lng)
  │       └── GeoJsonSource("radius-source").setGeoJson(64-vertex Polygon)
  │
  ├──▶ AlarmEditorViewModel (@HiltViewModel)
  │       ├── GeoUtils.createCirclePolygon(lat, lng, radiusMeters, 64)
  │       ├── ReverseGeocoder.reverseGeocode(lat, lng) [4s timeout, offline fallback]
  │       ├── PreferencesDataStore (defaultRadiusMeters=500, gradualVolume, vibration)
  │       └── AlarmRepository (upsert / deleteById) ──▶ Room (location_alarms)
  │
  └──▶ Delete Confirmation AlertDialog ("Excluir este alarme?")
```

### Recommended Project Structure
```
app/src/main/java/dev/carloslira/cheguei/
├── domain/
│   └── geo/
│       └── GeoUtils.kt                 # Haversine distance + 64-vertex spherical ring/Polygon
└── ui/
    └── editor/
        ├── AlarmEditorUiState.kt       # Immutable editor form state + stepped radius helper
        ├── AlarmEditorViewModel.kt     # @HiltViewModel managing create/edit, geocoding, save/delete
        ├── AlarmEditorSheet.kt         # Material 3 ModalBottomSheet + form controls + delete dialog
        ├── MapLibreEditorView.kt       # AndroidView + LifecycleEventObserver + touch intercept + GeoJSON
        └── ReverseGeocoder.kt          # Suspend API 33+ GeocodeListener & <33 IO fallback
```

### Pattern 1: `GeoUtils` — Haversine Distance & 64-Vertex Spherical Polygon
**What:** Pure Kotlin object using Earth mean radius `6_371_000.0` meters (`EARTH_RADIUS_METERS`).
- `distanceMeters(lat1, lng1, lat2, lng2): Float` — Haversine formula, reused in Phase 3 by `LocationMonitorService`.
- `createCircleCoordinates(centerLat, centerLng, radiusMeters, vertices = 64): List<Pair<Double, Double>>` — computes `(lng, lat)` pairs along a spherical cap using the great-circle destination formula, closing the ring (`vertices + 1` points where `ring.last() == ring.first()`, per RFC 7946 GeoJSON Polygon ring requirement). Separating coordinate generation (`List<Pair<Double, Double>>` or `Point`) from MapLibre `Polygon.fromLngLats` makes the math 100% testable on the JVM without Android/MapLibre native `.so` libraries.
- `createCirclePolygon(centerLat, centerLng, radiusMeters, vertices = 64): Polygon` — maps those coordinates to `org.maplibre.geojson.Point.fromLngLat(lng, lat)` and returns `Polygon.fromLngLats(listOf(points))` `[VERIFIED: android-sdk-geojson-6.0.1.jar]`.

### Pattern 2: `MapLibreEditorView` — `ModalBottomSheet` Interop
**What:** Embeds `MapView` inside `AndroidView` with four mandatory guards:
1. **Texture Mode:** `MapLibreMapOptions.createFromAttributes(context).textureMode(true)` passed to `MapView(context, options)` `[VERIFIED: android-sdk-13.7.1.aar]`.
2. **Lifecycle Forwarding:** `DisposableEffect(lifecycleOwner, mapView)` attaches a `LifecycleEventObserver` forwarding `ON_CREATE` (`mapView.onCreate(null)`), `ON_START`, `ON_RESUME`, `ON_PAUSE`, `ON_STOP`, `ON_DESTROY`, and `onDispose { lifecycleOwner.lifecycle.removeObserver(observer); mapView.onDestroy() }`.
3. **Touch Interception:** `mapView.setOnTouchListener { view, event -> ... }` calls `view.parent?.requestDisallowInterceptTouchEvent(true)` on `MotionEvent.ACTION_DOWN` and `MotionEvent.ACTION_MOVE`, and `false` on `MotionEvent.ACTION_UP` and `MotionEvent.ACTION_CANCEL`, returning `false` so MapLibre handles pan/zoom/tap. Additionally, pass `sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)` so the sheet opens fully and doesn't fight partial expansion.
4. **In-Place GeoJSON Updates:** On `Style.OnStyleLoaded`, add `GeoJsonSource("radius-source")`, `FillLayer("radius-fill", "radius-source")`, `LineLayer("radius-outline", "radius-source")`, plus `GeoJsonSource("pin-source")` and `CircleLayer("pin-dot", "pin-source")` (7f radius dot for the center pin ONLY — never for the alarm radius). On subsequent `(lat, lng, radiusMeters)` recompositions, update `style.getSourceAs<GeoJsonSource>("radius-source")?.setGeoJson(FeatureCollection.fromFeature(Feature.fromGeometry(polygon)))` without reloading the style `[VERIFIED: android-sdk-13.7.1.aar]`.

### Pattern 3: `ReverseGeocoder` — API 33+ Async vs Legacy `< 33` Blocking
**What:** Injectable `@Singleton` class taking `@ApplicationContext private val context: Context` (plus an optional `Geocoder` factory or `isPresent` check for unit testing):
- Check `Geocoder.isPresent()` first; if `false`, immediately return `null`.
- Wrap the lookup in `withTimeoutOrNull(4_000L)`:
  - **API 33+ (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU`):** Use `suspendCancellableCoroutine` with `geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener { override fun onGeocode(addresses: MutableList<Address>) ... override fun onError(errorMessage: String?) ... })` `[VERIFIED: android-36/android.jar]`.
  - **API 26–32 (`< TIRAMISU`):** Run `@Suppress("DEPRECATION") geocoder.getFromLocation(lat, lng, 1)` inside `withContext(Dispatchers.IO)` catching `IOException` / `IllegalArgumentException`.
- Format `Address` concisely for commuter readability: prefer `thoroughfare` + `subThoroughfare` + `subLocality` (e.g., `"Av. Paulista, 1000 — Bela Vista"`), falling back to `getAddressLine(0)` if `thoroughfare` is null.
- In `AlarmEditorViewModel`, cancel any previous `geocodeJob` before launching a new one so rapid map taps never race or overwrite newer coordinates.

### Pattern 4: Stepped Radius Slider (D-03)
**What:** D-03 specifies `200 m` to `5000 m` with `50 m` steps up to `1000 m` and `100 m` steps above `1000 m`.
- Since Jetpack Compose `Slider` uses uniform `steps` over a linear range, a clean, exact solution is to map an integer step index `0..56` to meters:
  - Steps `0..16`: `200 + index * 50` (`200, 250, ..., 1000` — 17 values)
  - Steps `17..56`: `1000 + (index - 16) * 100` (`1100, 1200, ..., 5000` — 40 values)
  - Total: 57 discrete valid values (`index in 0..56`), `valueRange = 0f..56f`, `steps = 55`.
- Helper functions `radiusToStepIndex(meters: Int): Float` and `stepIndexToRadius(index: Float): Int` are pure Kotlin and trivially unit-tested!

### Anti-Patterns to Avoid
- **Using `CircleLayer` for the alarm radius:** Renders in screen pixels instead of geographic meters; fails `EDIT-03` and `cheguei-guardrails`.
- **Reloading `map.setStyle(...)` on radius slider drag:** Causes flicker and drops 60fps. Always update `GeoJsonSource.setGeoJson(...)` in place.
- **Blocking `Save` on `Geocoder`:** Offline commuters must be able to save an alarm using the coordinate fallback even when `Geocoder` times out or fails.
- **Missing `mapView.onDestroy()` on `ModalBottomSheet` close:** Leaks native GL/texture resources every time the user opens and closes the editor.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Vector map tiles & dark styling | Custom tile downloader or Google Maps | MapLibre `13.7.1` + `https://tiles.openfreemap.org/styles/dark` | Zero API key, zero billing, hardware-accelerated vector rendering |
| GeoJSON serialization | Manual JSON string concatenation | `org.maplibre.geojson.Polygon.fromLngLats(...)` + `Feature.fromGeometry(...)` + `FeatureCollection.fromFeature(...)` | Already bundled with `maplibre-android:13.7.1` (`android-sdk-geojson:6.0.1`), type-safe, zero escaping bugs |
| Reverse geocoding HTTP client | Custom Nominatim/Photon Retrofit client | Native `android.location.Geocoder` | Zero API keys, zero rate-limit headers, built into Android |

## Common Pitfalls

### Pitfall 1: MapLibre `Point.fromLngLat(longitude, latitude)` Argument Order
**What goes wrong:** Passing `(latitude, longitude)` to `Point.fromLngLat` places the polygon in the wrong hemisphere (e.g., Antarctica/Indian Ocean instead of Brazil).
**Why it happens:** Android `Location` and `LatLng` use `(lat, lng)` order, whereas GeoJSON (RFC 7946) and `Point.fromLngLat(double longitude, double latitude)` use `(lng, lat)` order `[VERIFIED: android-sdk-geojson-6.0.1.jar]`.
**How to avoid:** Explicitly name parameters or document `Point.fromLngLat(longitude = lng, latitude = lat)` and verify coordinates in `GeoUtilsTest` (e.g., polygon around `-23.5505, -46.6333` has points near `longitude ≈ -46.6333`, `latitude ≈ -23.5505`).

### Pitfall 2: `MapView` Black Box or Clipping inside `ModalBottomSheet`
**What goes wrong:** `MapView` defaults to `GLSurfaceView`, which punches a hole through the window and clips/blacks out during `ModalBottomSheet` slide-in/slide-out animations.
**Why it happens:** `GLSurfaceView` renders on a separate hardware surface behind the Compose window.
**How to avoid:** Always initialize `MapView` with `MapLibreMapOptions.createFromAttributes(context).textureMode(true)` `[VERIFIED: Context7 /maplibre/maplibre-native]`.

### Pitfall 3: `ModalBottomSheet` Stealing Vertical Map Pan Gestures
**What goes wrong:** Dragging down on the map collapses or dismisses the `ModalBottomSheet` instead of panning the map.
**Why it happens:** Compose's `ModalBottomSheet` and any parent `verticalScroll` intercept vertical drag gestures before child AndroidViews.
**How to avoid:** Attach `mapView.setOnTouchListener` calling `view.parent?.requestDisallowInterceptTouchEvent(true)` on `ACTION_DOWN`/`ACTION_MOVE` and `false` on `ACTION_UP`/`ACTION_CANCEL` (returning `false`).

### Pitfall 4: `AlarmRepositoryImpl` Sanitization Exception on Blank Label
**What goes wrong:** Calling `alarmRepository.upsert(alarm)` with a blank label throws `IllegalArgumentException("Alarm label must not be blank")` `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt:27]`.
**Why it happens:** `AlarmRepositoryImpl` enforces `require(sanitizedLabel.isNotEmpty())` and `take(60)`.
**How to avoid:** Validate `label.trim().isNotEmpty()` in `AlarmEditorViewModel.save()` before calling `upsert`, surfacing the inline error state from `02-UI-SPEC.md` (`"Digite um apelido curto (até 60 caracteres) para salvar este alarme."`).

### Pitfall 5: `MapView` `getMapAsync` Callback Firing After Sheet Disposal
**What goes wrong:** User opens the sheet and immediately closes it before `getMapAsync` or `setStyle` completes, causing NPE or calls on a destroyed `MapView`.
**Why it happens:** `getMapAsync` and `setStyle` are asynchronous.
**How to avoid:** Track a `isDisposed` flag in `DisposableEffect` `onDispose` and guard `getMapAsync` / `setStyle` callbacks before mutating `MapLibreMap` or `Style`.

## Code Examples

Verified signatures from `android-sdk-13.7.1.aar`, `android-sdk-geojson-6.0.1.jar`, and `android-36/android.jar`:

### 1. 64-Vertex Spherical Polygon + In-Place `GeoJsonSource` Update
```kotlin
// Source: android-sdk-geojson-6.0.1.jar & android-sdk-13.7.1.aar
val points = GeoUtils.createCircleCoordinates(lat, lng, radiusMeters, vertices = 64)
    .map { (lon, latitude) -> Point.fromLngLat(lon, latitude) }
val polygon = Polygon.fromLngLats(listOf(points))
val featureCollection = FeatureCollection.fromFeature(Feature.fromGeometry(polygon))

style.getSourceAs<GeoJsonSource>(RADIUS_SOURCE_ID)?.setGeoJson(featureCollection)
```

### 2. `MapView` with `textureMode(true)` & OpenFreeMap Dark Style
```kotlin
// Source: android-sdk-13.7.1.aar & Context7 /maplibre/maplibre-native
val options = MapLibreMapOptions.createFromAttributes(context).textureMode(true)
val mapView = MapView(context, options).apply {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                view.parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                view.parent?.requestDisallowInterceptTouchEvent(false)
        }
        false
    }
}

mapView.getMapAsync { map ->
    map.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), zoomForRadius(radiusMeters)))
    map.setStyle(
        Style.Builder()
            .fromUri("https://tiles.openfreemap.org/styles/dark")
            .withSource(GeoJsonSource(RADIUS_SOURCE_ID, radiusFeatureCollection))
            .withLayer(
                FillLayer(RADIUS_FILL_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
                    PropertyFactory.fillColor("#5EC2E6"),
                    PropertyFactory.fillOpacity(0.18f),
                )
            )
            .withLayer(
                LineLayer(RADIUS_LINE_LAYER_ID, RADIUS_SOURCE_ID).withProperties(
                    PropertyFactory.lineColor("#5EC2E6"),
                    PropertyFactory.lineOpacity(0.85f),
                    PropertyFactory.lineWidth(2.5f),
                )
            )
    )
}
```

### 3. Native `Geocoder` API 33+ vs `< 33`
```kotlin
// Source: android-36/android.jar
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
    suspendCancellableCoroutine { cont ->
        geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address>) {
                if (cont.isActive) cont.resume(addresses.firstOrNull())
            }
            override fun onError(errorMessage: String?) {
                if (cont.isActive) cont.resume(null)
            }
        })
    }
} else {
    withContext(Dispatchers.IO) {
        try {
            @Suppress("DEPRECATION")
            geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
        } catch (_: Exception) {
            null
        }
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `Geocoder.getFromLocation(lat, lng, max)` on IO thread | `Geocoder.getFromLocation(lat, lng, max, GeocodeListener)` on API 33+ | Android 13 (API 33) | Non-blocking callback on API 33+; keep `< 33` IO fallback for `minSdk 26` |
| Mapbox / Google Maps SDK | MapLibre Native `13.7.1` + OpenFreeMap | Project decision | Zero API key, zero billing, BSD-licensed vector tiles |

## Assumptions Log

All technical claims in this research were verified directly against `gradle/libs.versions.toml`, `app/build.gradle.kts`, `android-sdk-13.7.1.aar`, `android-sdk-geojson-6.0.1.jar`, `material3-android-1.5.0.aar`, `android-36/android.jar`, and Context7 `/maplibre/maplibre-native`.

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| *(none)* | — | — | — |

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle Wrapper (`./gradlew`) | Build & JVM unit tests | ✓ | `9.3.1` | — |
| Android SDK 36 (`android.jar`) | Compile & `Geocoder` APIs | ✓ | `API 36` | — |
| MapLibre AAR (`13.7.1`) | Map rendering & GeoJSON | ✓ | `13.7.1` | — |
| Compose Material 3 (`1.5.0`) | `ModalBottomSheet` | ✓ | `1.5.0` | — |

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + MockK `1.14.13` + Turbine `1.2.1` + `kotlinx-coroutines-test` `1.11.0` |
| Config file | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| Quick run command | `./gradlew compileDebugKotlin testDebugUnitTest` |
| Full suite command | `./gradlew compileDebugKotlin testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EDIT-01 | Sheet opens/closes via `HomeViewModel.editorTarget`; `MapView` uses `textureMode(true)` & touch intercept | unit + manual UI | `./gradlew testDebugUnitTest --tests "*.HomeViewModelTest"` | ✅ `HomeViewModelTest.kt` (extend for `editorTarget` sheet wiring) |
| EDIT-02 | `ReverseGeocoder` formats `Address`, handles API 33+ / `< 33` & timeout/offline fallback; `AlarmEditorViewModel` updates coordinate & address on map tap | unit | `./gradlew testDebugUnitTest --tests "*.ReverseGeocoderTest" --tests "*.AlarmEditorViewModelTest"` | ❌ Wave 0 |
| EDIT-03 | `GeoUtils` generates 64-vertex closed spherical ring with accurate meter radius & Haversine distance; stepped slider `200..1000` (`50m`) & `1000..5000` (`100m`) | unit | `./gradlew testDebugUnitTest --tests "*.GeoUtilsTest" --tests "*.AlarmEditorViewModelTest"` | ❌ Wave 0 |
| EDIT-04 | `AlarmEditorViewModel` validates blank / `>60` char nickname, switches `ENTER`/`EXIT`, toggles `gradualVolume`/`vibrationEnabled`, loads `PreferencesDataStore` defaults | unit | `./gradlew testDebugUnitTest --tests "*.AlarmEditorViewModelTest"` | ❌ Wave 0 |
| EDIT-05 | `AlarmEditorViewModel.save()` persists with `isEnabled = true` on create; `delete()` calls `AlarmRepository.deleteById(id)` after confirmation | unit | `./gradlew testDebugUnitTest --tests "*.AlarmEditorViewModelTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin testDebugUnitTest`
- **Per wave merge:** `./gradlew compileDebugKotlin testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd-verify-work`, plus manual device/emulator check for `MapView` `textureMode(true)` pan/zoom inside `ModalBottomSheet` (cannot be verified on headless JVM).

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt` — covers Haversine distance, 64-vertex closed ring (`65` points, first == last), and spherical radius accuracy across latitudes (`EDIT-03`)
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/editor/ReverseGeocoderTest.kt` — covers `Address` formatting, `Geocoder.isPresent() == false` fallback, and timeout/exception fallback (`EDIT-02`)
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` — covers create/edit prefill, `PreferencesDataStore` `500m` default, stepped slider mapping (`50m`/`100m`), nickname validation (`<= 60` chars, non-blank), `isEnabled = true` on save, and `deleteById` (`EDIT-02`, `EDIT-03`, `EDIT-04`, `EDIT-05`)

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline local-only app with no user accounts |
| V3 Session Management | no | No network sessions |
| V4 Access Control | no | Single-user local Room database |
| V5 Input Validation | yes | `AlarmEditorViewModel` + `AlarmRepositoryImpl` trim & cap `label` (1..60 chars) and `address` (<= 200 chars); radius clamped to `200..5000` m |
| V6 Cryptography | no | No secrets or API keys used (OpenFreeMap is keyless) |

### Known Threat Patterns for Android / MapLibre Stack

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Excessive/malformed user input in alarm nickname/address | Tampering | Trim, length-cap (`60` / `200`), and reject blank labels before Room `upsert` |
| Missing `ACCESS_FINE_LOCATION` crash on `LocationManager.getLastKnownLocation` | Denial of Service | Gate `LocationManager` call strictly behind `ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED` + `try/catch (SecurityException)` |

## Sources

### Primary (HIGH confidence)
- `android-sdk-13.7.1.aar` & `android-sdk-geojson-6.0.1.jar` (inspected via `javap`) — `MapLibreMapOptions.textureMode`, `MapView`, `GeoJsonSource`, `FillLayer`, `LineLayer`, `CircleLayer`, `Style.Builder`, `CameraUpdateFactory`, `LatLng`, `Polygon.fromLngLats`, `Feature.fromGeometry`, `FeatureCollection.fromFeature`, `Point.fromLngLat`
- `material3-android-1.5.0.aar` (inspected via `javap`) — `ModalBottomSheet` & `rememberModalBottomSheetState`
- `android-36/android.jar` (inspected via `javap`) — `Geocoder.isPresent`, `Geocoder.getFromLocation`, `Geocoder.GeocodeListener`, `Address`, `LocationManager`
- Context7 `/maplibre/maplibre-native` — `textureMode`, `GeoJsonSource`, `FillLayer`, `LineLayer`, `Style.Builder`

### Secondary (MEDIUM confidence)
- Project canonical files: `02-CONTEXT.md`, `02-UI-SPEC.md`, `ARCHITECTURE.md`, `cheguei-guardrails/SKILL.md`, `HomeViewModel.kt`, `AlarmRepositoryImpl.kt`, `PreferencesDataStore.kt`

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — all libraries already in `libs.versions.toml` and verified in local Gradle cache
- Architecture: HIGH — MapLibre `13.7.1`, Material 3 `1.5.0`, and Android SDK 36 APIs verified via `javap` and Context7
- Pitfalls: HIGH — verified against `AlarmRepositoryImpl.kt` validation rules and MapLibre/Compose `ModalBottomSheet` lifecycle/gesture behavior

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days — all dependencies locked)
