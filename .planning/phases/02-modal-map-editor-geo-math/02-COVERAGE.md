# Phase 02 — External API & SDK Coverage Matrix

| Surface / Capability | Provider | Disposition | Reason / Phase Scope |
|----------------------|----------|-------------|----------------------|
| `MapView` (`textureMode(true)`), `Style.Builder`, `CameraUpdateFactory` | MapLibre Android SDK `13.7.1` | `INTEGRATE` | Core interactive map inside `ModalBottomSheet` (`EDIT-01`) |
| `GeoJsonSource`, `FillLayer`, `LineLayer`, `CircleLayer` (center pin dot only) | MapLibre Android SDK `13.7.1` | `INTEGRATE` | 64-vertex spherical polygon radius rendering (`EDIT-03`); `CircleLayer` NOT used for radius |
| Vector dark tiles (`https://tiles.openfreemap.org/styles/dark`) | OpenFreeMap | `INTEGRATE` | Zero-key, zero-billing dark map style (`EDIT-01`) |
| `Geocoder.getFromLocation` (API 33+ async & legacy sync) | Android Framework `Geocoder` | `INTEGRATE` | Reverse geocoding with 4s timeout & offline fallback (`EDIT-02`) |
| `Geocoder.getFromLocationName` (forward text search) | Android Framework `Geocoder` | `OPT-OUT` | Deferred to v2 (`SRCH-01`) per `REQUIREMENTS.md` |
| `FusedLocationProviderClient.lastLocation` (initial camera center) | Google Play Services Location | `INTEGRATE` | Best-effort camera centering when `ACCESS_FINE_LOCATION` already granted (`D-01`) |
| `FusedLocationProviderClient.requestLocationUpdates` (continuous tracking) | Google Play Services Location | `OPT-OUT` | Deferred to Phase 3 (`LocationMonitorService`) |
