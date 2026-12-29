---
name: cheguei-guardrails
description: Enforces Cheguei's locked Android, MapLibre, ForegroundService, and FullScreenIntent architectural constraints across all phases.
user-invocable: false
---

# Cheguei Architectural Guardrails

Apply these non-negotiable constraints whenever generating, editing, or reviewing Android code in **Cheguei**:

## 1. MapLibre & Radius Rendering
- **SDK & Style (Locked):** `org.maplibre.gl:android-sdk:13.7.1` with OpenFreeMap Dark style `https://tiles.openfreemap.org/styles/dark` (zero API key, zero billing).
- **Initialization:** Call `MapLibre.getInstance(this)` in `ChegueiApp.onCreate()` before any `MapView` is inflated.
- **ModalBottomSheet Interop:**
  - Always configure `MapLibreMapOptions.createFromAttributes(context).textureMode(true)` so `MapView` does not clip or render black boxes during Compose `ModalBottomSheet` animations.
  - Forward `onStart`, `onResume`, `onPause`, `onStop`, and `onDestroy` via `DisposableEffect` + `LifecycleEventObserver`, and call `mapView.onDestroy()` on sheet disposal.
  - Prevent sheet-drag hijacking with `OnTouchListener` calling `view.parent?.requestDisallowInterceptTouchEvent(true)` on `ACTION_DOWN` / `ACTION_MOVE` and `false` on `ACTION_UP` / `ACTION_CANCEL` (or `sheetGesturesEnabled = false`).
- **Geographic Radius (NEVER `CircleLayer`):**
  - `CircleLayer` renders in screen pixels, NOT geographic meters.
  - Always use a `GeoJsonSource` (`radius-source`) + 64-vertex spherical `Polygon` + `FillLayer` + `LineLayer`, updated in place via `geoJsonSource.setGeoJson(polygon)`.

## 2. Location Engine & Background Monitoring
- **NEVER `GeofencingClient`:** Suffers 2–5 minute Doze/OEM delays.
- **NEVER `LocalBroadcastManager`:** Deprecated. Use `@Singleton MonitorStateHolder` exposing `StateFlow<MonitorState>`.
- **Permissions (MVP Locked):** Request only `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, and `VIBRATE`. Do **NOT** add `ACCESS_BACKGROUND_LOCATION`.
- **Foreground Service:** Start `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) only from foreground UI actions, and call `startForeground(...)` within 5 seconds.
- **Trigger Validation:** Check monotonic freshness via `location.elapsedRealtimeNanos`, enforce `accuracy <= 100f && accuracy <= radiusMeters / 2f`, and require **2 consecutive valid hits** before triggering.

## 3. Lock-Screen Trigger & Audio
- **NotificationChannel:** Call `setSound(null, null)` on the alarm channel so the system notification chime never overlaps with `AlarmAudioController`.
- **Audio Routing:** Use `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION` + `AUDIOFOCUS_GAIN_TRANSIENT` with a 5–8s fade-in (`0.1f -> target`) and `VibratorManager` waveform.
- **Full-Screen Intent:** Check `NotificationManager.canUseFullScreenIntent()` on Android 14+ and provide a fallback link to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.

## 4. Toolchain (AGP 9.1.1)
- Do **NOT** apply `org.jetbrains.kotlin.android` or `kapt` (`org.jetbrains.kotlin.kapt`). AGP 9.1.1 provides built-in Kotlin (`2.2.10`); use KSP (`2.3.16`) for Hilt and Room.
