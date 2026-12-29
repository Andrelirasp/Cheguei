# Phase 02 — External API & SDK Coverage Matrix

| Capability | Decision | Reason |
|---|---|---|
| MapLibre Android SDK 13.7.1 MapView & Style | INTEGRATE | Core interactive map inside ModalBottomSheet (EDIT-01) |
| MapLibre GeoJsonSource, FillLayer & LineLayer | INTEGRATE | 64-vertex spherical polygon radius rendering (EDIT-03) |
| OpenFreeMap Dark Style | INTEGRATE | Zero-key, zero-billing dark vector tiles (EDIT-01) |
| Android Geocoder.getFromLocation | INTEGRATE | Reverse geocoding with 4s timeout and offline fallback (EDIT-02) |
| Android Geocoder.getFromLocationName | OPT-OUT | Deferred to v2 (SRCH-01) per REQUIREMENTS.md |
| FusedLocationProviderClient.lastLocation | INTEGRATE | Best-effort initial camera centering when permission already granted (D-01) |
| FusedLocationProviderClient.requestLocationUpdates | OPT-OUT | Deferred to Phase 3 (LocationMonitorService) |
