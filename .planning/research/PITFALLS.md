# Pitfalls Research

**Domain:** Android Location-Based Alarm App (Kotlin, Jetpack Compose, MapLibre, ForegroundService, FullScreenIntent)
**Researched:** 2026-12-29
**Confidence:** HIGH

## Critical Pitfalls

### Pitfall 1: MapLibre `MapView` Lifecycle Leak & `SurfaceView` Z-Order Glitch Inside `ModalBottomSheet`

**What goes wrong:**
1. **Native GL memory leak / crash:** When `MapView` is hosted inside a Compose `ModalBottomSheet`, the sheet opens and closes while the parent `Activity` remains `RESUMED`. Developers who only wire `LifecycleEventObserver` to `LocalLifecycleOwner.current` never call `mapView.onStop()` or `mapView.onDestroy()` when the sheet is dismissed, leaking native OpenGL textures and `FileSource` connections on every open/close cycle until an `OutOfMemoryError` or native crash occurs.
2. **Sheet animation clipping / black-box artifact:** By default, `MapView` renders onto a `SurfaceView`, which punches a hole through the window hierarchy. Inside a `ModalBottomSheet` (which renders in a separate `Dialog` window with rounded top corners and slide-in/slide-out animations), `SurfaceView` lags behind the sheet translation, bleeds over rounded corners, or renders as a black rectangle during transitions.
3. **Initialization crash:** Calling `MapView(context)` before `MapLibre.getInstance(context)` runs throws an immediate runtime exception.

**Why it happens:**
`MapView` was designed for `Activity`/`Fragment` lifecycles, not transient Compose overlays (`ModalBottomSheet`), and defaults to `SurfaceView` for raw performance.

**How to avoid:**
- Call `MapLibre.getInstance(this)` in `Application.onCreate()` (Phase 1/2).
- Configure `MapView` with `MapLibreMapOptions.createFromAttributes(context).textureMode(true)` so it uses `TextureView`, which composites cleanly inside `ModalBottomSheet` animations and rounded corners.
- Combine `LifecycleEventObserver` (handling `ON_START`, `ON_RESUME`, `ON_PAUSE`, `ON_STOP` for app backgrounding) with `DisposableEffect(mapView)` (`onDispose { mapView.onPause(); mapView.onStop(); mapView.onDestroy() }`) so dismissal of the sheet deterministically tears down the native map.
- Forward `onLowMemory()` via `ComponentCallbacks2` if needed, or keep `MapView` scoped strictly to the sheet's composition.

**Warning signs:**
- Opening and closing the map editor 5–10 times causes noticeable frame drops, growing native heap in Android Studio Profiler, or `GLThread` crashes.
- Black rectangle or map content bleeding outside the bottom sheet's rounded corners during slide animation.

**Phase to address:**
Phase 2 (Modal Editor + MapLibre)

---

### Pitfall 2: `ModalBottomSheet` Stealing Vertical Map Pan Gestures

**What goes wrong:**
When the user drags downward or upward on the embedded MapLibre `MapView` to pan the map, the `ModalBottomSheet` intercepts the vertical drag and collapses/dismisses the sheet instead of panning the map.

**Why it happens:**
Compose's `ModalBottomSheet` wraps its content in a `draggable` / `nestedScroll` pointer-input handler. Because `MapView` is an Android `View` hosted inside `AndroidView`, Compose's parent gesture detector can intercept vertical pointer movement before `MapView`'s `MapGestureDetector` consumes it.

**How to avoid:**
- Attach a touch listener on `MapView` inside `AndroidView`'s `factory` that calls `v.parent?.requestDisallowInterceptTouchEvent(true)` on `MotionEvent.ACTION_DOWN` and `MotionEvent.ACTION_MOVE`, and `false` on `ACTION_UP` / `ACTION_CANCEL` (returning `false` so `MapView` still handles the event).
- On Material 3 `ModalBottomSheet` (M3 1.4.0+), also consider `sheetGesturesEnabled = false` when the map is the primary focus, providing an explicit close/cancel button and drag handle outside the map container so users never accidentally dismiss their edited alarm while panning.

**Warning signs:**
- Panning north/south on the map causes the bottom sheet to wobble or slide down.
- Pinch-to-zoom works, but single-finger vertical pan triggers sheet dismissal.

**Phase to address:**
Phase 2 (Modal Editor + MapLibre)

---

### Pitfall 3: Using `CircleLayer` Instead of a GeoJSON Polygon for Geographic Radius

**What goes wrong:**
Using MapLibre's `CircleLayer` (`circleRadius(...)`) to visualize the alarm trigger radius (e.g., 1000 m) renders a circle measured in **screen pixels**, not **geographic meters**. When the user zooms out to see their city, the circle covers an entire neighborhood; when they zoom in to a street, it shrinks to a few meters.

**Why it happens:**
In Mapbox/MapLibre style specs, `CircleLayer` is a screen-space point-sprite layer meant for dots/clusters, not geographic areas.

**How to avoid:**
- Generate a 64-vertex spherical `Polygon` around the pin `(lat, lng)` for `radiusMeters` using spherical Earth math (`R = 6_371_000.0` m, adjusting longitude delta by `cos(lat)`), closing the ring by repeating the first vertex.
- Feed it into a `GeoJsonSource` and render with `FillLayer` (translucent fill) + `LineLayer` (crisp perimeter stroke).
- On slider drag, update the existing `GeoJsonSource` in place via `geoJsonSource.setGeoJson(feature)` rather than removing/re-adding layers on every frame.

**Warning signs:**
- Changing map zoom level causes the radius circle to cover different streets/blocks on the map.

**Phase to address:**
Phase 2 (Modal Editor + MapLibre)

---

### Pitfall 4: Android 14/15+ `ForegroundServiceStartNotAllowedException` & 5-Second Timeout

**What goes wrong:**
On Android 14 (API 34) and Android 15 (API 35), starting `LocationMonitorService` (`foregroundServiceType="location"`) crashes with `ForegroundServiceStartNotAllowedException` or `SecurityException` if:
1. It is started from a background context (e.g., `BOOT_COMPLETED` receiver, background `WorkManager`, or after the user revokes `ACCESS_FINE_LOCATION` while backgrounded).
2. `startForeground(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)` is not called within 5 seconds of `startForegroundService()`.
3. `POST_NOTIFICATIONS` (Android 13+) is denied, causing the user to never see the persistent notification (or the service to run silently without user visibility, though `startForeground` itself still requires a valid notification).

**Why it happens:**
Android 14+ enforces strict "while-in-use" permission checks for `FOREGROUND_SERVICE_LOCATION` and blocks location foreground services started from background states, even when general background-start exemptions exist.

**How to avoid:**
- Declare `<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />`, `<uses-permission android:name="android.permission.FOREGROUND_SERVICE_LOCATION" />`, and `android:foregroundServiceType="location"` on `<service>` in `AndroidManifest.xml`.
- Only start `LocationMonitorService` from a user-initiated foreground UI action (tapping the alarm toggle in `HomeScreen` or saving an active alarm) **after** verifying `ACCESS_FINE_LOCATION` is granted. Do **not** auto-start a location FGS from `BOOT_COMPLETED`.
- Call `startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)` as the very first step in `onStartCommand()` (and in `onCreate()` if needed), wrapped in `try { ... } catch (e: ForegroundServiceStartNotAllowedException)` with graceful state recovery in `MonitorStateHolder` (marking monitoring inactive instead of crashing).
- Check `POST_NOTIFICATIONS` before starting monitoring so the persistent notification is visible to the user.

**Warning signs:**
- Crash reports on Android 14/15 with `ForegroundServiceStartNotAllowedException` or `RemoteServiceException: Context.startForegroundService() did not then call Service.startForeground()`.

**Phase to address:**
Phase 3 (Location Engine)

---

### Pitfall 5: GPS Jumps, Stale Cached Fixes, and Subway/Tunnel False Triggers

**What goes wrong:**
1. **Stale fix on startup:** `FusedLocationProviderClient` immediately emits a cached location from 5 minutes ago (e.g., from another app or before the user boarded the bus), falsely triggering an `EXIT` or `ENTER` alarm before a real fix arrives.
2. **Cell/Wi-Fi jump:** Inside a tunnel, underground metro, or urban canyon, GPS drops out and `FusedLocationProviderClient` falls back to coarse cell-tower/Wi-Fi triangulation with `accuracy = 800f–2500f`, or produces a single wild multipath spike inside the target radius, waking the user 5 km early.

**Why it happens:**
`FusedLocationProviderClient` blends GNSS, Wi-Fi, and cell towers and prioritizes fast initial delivery over strict accuracy unless filtered. `location.time` uses wall-clock time, which is unreliable if the user's clock/timezone shifts.

**How to avoid:**
- **Monotonic freshness check:** Reject any `Location` whose age exceeds a threshold (e.g., > 15s) using `SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos()`, **never** `System.currentTimeMillis() - location.time`.
- **Dual accuracy gate:** Reject fixes where `!location.hasAccuracy() || location.accuracy <= 0f || location.accuracy > 100f || location.accuracy > (radiusMeters / 2f)`. A 150 m accuracy circle cannot reliably trigger a 200 m alarm.
- **Consecutive-hit hysteresis:** Require **2 consecutive valid fixes** inside the trigger zone (`ENTER`) before firing the alarm (eliminates single-frame multipath spikes).
- **Speed/teleportation sanity check:** Discard impossible jumps (e.g., calculated speed > 70 m/s / ~250 km/h between consecutive fixes, unless it's the very first valid fix).
- **Weak-signal UX:** Track `lastValidFixElapsedMs`; only surface a calm "Sinal de GPS fraco" indicator if no valid fix arrives for > 30s.

**Warning signs:**
- Alarm fires immediately upon toggling ON, or fires randomly while passing through a tunnel/underpass far from the destination.

**Phase to address:**
Phase 3 (Location Engine)

---

### Pitfall 6: OEM Battery Killers (HyperOS/MIUI, One UI) & Play Store Battery Exemption Policy

**What goes wrong:**
Even with a valid `ForegroundService` and persistent notification, Xiaomi HyperOS/MIUI (*PowerKeeper*), Samsung One UI (*Device Care / Sleeping Apps*), and Oppo/Realme (*ColorOS*) silently freeze or kill background location polling after 5–15 minutes with the screen off. Conversely, adding `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` and firing `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` blindly can trigger **Google Play Store rejection** if not justified as a core-functionality exemption.

**Why it happens:**
OEMs enforce proprietary background-kill daemons independent of AOSP Doze. Meanwhile, Google Play restricts `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` to narrow core-functionality categories.

**How to avoid:**
- Check `PowerManager.isIgnoringBatteryOptimizations(packageName)` to detect whether the app is restricted.
- Prefer the Play-Store-safe `Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)` (which opens the system battery optimization list without requiring the restricted `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` manifest permission) or, if targeting sideload/portfolio or justified Play Console declaration, clearly scope it.
- Detect OEM via `Build.MANUFACTURER` (`xiaomi`, `redmi`, `poco`, `samsung`, `oppo`, `vivo`) and show a concise, non-intrusive onboarding/banner card with exact, human-readable steps (e.g., Xiaomi: *Economia de bateria → Sem restrições* + *Início automático*; Samsung: *Bateria → Sem restrições* / *Apps que nunca suspendem*).
- Use `PARTIAL_WAKE_LOCK` only briefly during trigger evaluation/alarm firing if needed—never hold a permanent wake lock during normal polling.

**Warning signs:**
- Monitoring works on a Pixel/emulator with screen off, but stops receiving location updates after 10 minutes on a Xiaomi or Samsung device.

**Phase to address:**
Phase 3 (Location Engine) & Phase 4 (Battery Optimization Onboarding)

---

### Pitfall 7: Android 14/15+ `USE_FULL_SCREEN_INTENT` Revocation & Lock-Screen Wakeup Failures

**What goes wrong:**
On Android 14+, `USE_FULL_SCREEN_INTENT` is **no longer auto-granted** to apps unless Google Play approves them under the *Alarm* or *Calling* core-functionality declaration—and even then, users can revoke it in Settings. If `canUseFullScreenIntent()` is `false`, calling `setFullScreenIntent()` silently degrades to a heads-up notification that does **not** wake a locked screen. Additionally, on Android 8.1+, forgetting `setShowWhenLocked(true)` and `setTurnScreenOn(true)` (or `KeyguardManager.requestDismissKeyguard()` when needed) leaves `AlarmTriggerActivity` hidden behind the lock screen.

**Why it happens:**
Android 14 locked down full-screen intents to curb adware/phishing abuse. Developers who only test on emulators (where `USE_FULL_SCREEN_INTENT` may be granted via ADB/debug install) miss the revoked state on real Play Store installs.

**How to avoid:**
- Declare `<uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />` in `AndroidManifest.xml` and plan for the Play Console *Full-screen intent* declaration (core alarm functionality).
- Check `NotificationManager.canUseFullScreenIntent()` (API 34+) during onboarding/before arming an alarm; if `false`, prompt the user and open `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` with `package:${context.packageName}`.
- In `AlarmTriggerActivity.onCreate()`, call `setShowWhenLocked(true)` and `setTurnScreenOn(true)` (API 27+) plus `window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)`.
- Use a dedicated `NotificationChannel` with `NotificationManager.IMPORTANCE_HIGH`, `setCategory(NotificationCompat.CATEGORY_ALARM)`, `setVisibility(NotificationCompat.VISIBILITY_PUBLIC)`, and `setFullScreenIntent(pendingIntent, true)`. Note: Do **not** attach sound to the `NotificationChannel` if `AlarmAudioController` plays the fade-in audio manually—otherwise the system plays a loud default chime simultaneously with your `0.1f` fade-in!

**Warning signs:**
- When the phone is locked, the alarm sound plays (or only vibrates), but the screen stays dark and `AlarmTriggerActivity` is not visible until the user unlocks the phone.
- Two sounds play at once when the alarm triggers (notification channel default sound + `AlarmAudioController`).

**Phase to address:**
Phase 4 (Trigger & Audio)

---

### Pitfall 8: `AudioAttributes.USAGE_ALARM` Routing, Audio Focus, and Silent/DND Traps

**What goes wrong:**
1. **Media volume instead of alarm volume:** Playing audio with default `MediaPlayer` attributes (`USAGE_MEDIA`) means the alarm is **silent** when the user has media muted or DND enabled.
2. **Bluetooth earbud vs speaker trap:** `USAGE_ALARM` routing across Bluetooth headphones varies by OEM: Samsung devices often force or duplicate `USAGE_ALARM` through the phone speaker, whereas Pixel/stock Android may route `USAGE_ALARM` to connected Bluetooth earbuds—which can fall out of a sleeping commuter's ear.
3. **Audio focus & fade-in:** Starting `MediaPlayer` at `1.0f` volume jolts the user and other commuters; failing to request `AudioFocus` (`AUDIOFOCUS_GAIN_TRANSIENT`) leaves background podcasts/music playing underneath the alarm.

**Why it happens:**
Android's `AudioPolicyManager` decides physical output routing per OEM, and `MediaPlayer` defaults to `USAGE_MEDIA` unless explicitly configured.

**How to avoid:**
- Configure `MediaPlayer` / `AudioTrack` with:
  ```kotlin
  AudioAttributes.Builder()
      .setUsage(AudioAttributes.USAGE_ALARM)
      .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
      .build()
  ```
- Request `AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)` with the same `AudioAttributes` before starting playback, and abandon focus on dismiss.
- Start `MediaPlayer.setVolume(0.1f, 0.1f)` and ramp smoothly to `1.0f` over 5–8 seconds on a coroutine/handler loop (cancelled cleanly on dismiss).
- For vibration, branch on `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` (`VibratorManager`) vs legacy `Vibrator`, using `VibrationEffect.createWaveform(timings, amplitudes, 0)` with `AudioAttributes.USAGE_ALARM` so vibration also bypasses standard ringer mute.
- Document in v2 backlog: explicit speaker-only override (`AudioTrack.setPreferredDevice(TYPE_BUILT_IN_SPEAKER)`) vs headphone-only mode (currently out of scope for MVP).

**Warning signs:**
- Alarm is inaudible when phone is on Silent/Vibrate or DND.
- Podcast/music continues playing at full volume alongside the alarm chime.

**Phase to address:**
Phase 4 (Trigger & Audio)

---

### Pitfall 9: `Geocoder` Misbehaving Offline and on Android 13+ (API 33)

**What goes wrong:**
1. **`isPresent()` false confidence:** `Geocoder.isPresent()` returns `true` even when the device is completely offline (airplane mode, underground subway) or when Google Play Services backend is unreachable, because it only checks for the framework stub.
2. **UI thread block / crash on API < 33 vs callback drop on API 33+:** Calling synchronous `getFromLocation()` on the main thread causes ANRs/dropped frames; using the new API 33+ `GeocodeListener` without a timeout or network check can hang a loading spinner indefinitely when offline.

**Why it happens:**
Android's native `Geocoder` is backed by a network call to Google's geocoding service, not an on-device database, despite Cheguei being an offline-first app.

**How to avoid:**
- Wrap `Geocoder` in a coroutine with `Dispatchers.IO` (for API < 33) and `suspendCancellableCoroutine` + `withTimeoutOrNull(3_000L)` (for API 33+ `GeocodeListener`).
- Treat reverse geocoding as **strictly best-effort enhancement**: if offline, timed out, or `onError()` fires, immediately fall back to a formatted coordinate label or user-entered nickname (`"Local selecionado"`) so the user can **always** save and arm an alarm offline.

**Warning signs:**
- Tapping the map in airplane mode leaves the address field spinning forever or throws `IOException: grpc failed` / `Service not Available`.

**Phase to address:**
Phase 2 (Modal Editor + MapLibre)

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Using `CircleLayer` for radius preview | 5 lines of code instead of spherical math | Radius is in screen pixels, completely wrong at any zoom level | **Never** |
| Using `GeofencingClient` instead of `ForegroundService` | No persistent notification needed | 2–5 min Doze delays; missed stops on fast transit | **Never** |
| Holding a permanent `PARTIAL_WAKE_LOCK` in `LocationMonitorService` | Prevents CPU sleep | Massive battery drain, Play Vitals excessive-wake-lock flags | **Never** |
| Hardcoding `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` dialog on first launch | Quick OEM workaround | Play Store rejection risk + user alarm fatigue on onboarding | **Never** (use `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` + contextual card) |
| Skipping `SlideToDismiss` for a simple "Stop" button | Faster to implement in Phase 4 | Sleepy commuters accidentally tap "Stop" while pulling phone from pocket and miss their stop | **Never** for MVP |
| Relying on `Geocoder` without timeout/fallback | Simpler ViewModel | Broken alarm creation offline or in subway tunnels | **Never** |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| **MapLibre Android (`13.7.1`)** | Instantiating `MapView` before `MapLibre.getInstance(context)` | Call `MapLibre.getInstance(this)` in `Application.onCreate()` |
| **OpenFreeMap Dark Style** | Assuming tiles load offline without caching/fallback | Handle `onDidFailLoadingMap` gracefully; map still allows pin placement & polygon rendering even if tiles fail offline |
| **`FusedLocationProviderClient`** | Using `Priority.PRIORITY_HIGH_ACCURACY` at 1s interval regardless of distance | Use `PollingPolicy` (>5 km: `BALANCED_POWER_ACCURACY` 30–60s; 1–5 km: `HIGH_ACCURACY` 10–15s; <1 km: `HIGH_ACCURACY` 2–3s) |
| **NotificationChannel + `AlarmAudioController`** | Leaving default notification sound enabled on the `IMPORTANCE_HIGH` channel | Call `setSound(null, null)` on the alarm `NotificationChannel` so `AlarmAudioController` has sole control over gradual fade-in audio |
| **Room (`AlarmEntity`) + `ForegroundService`** | Storing active monitoring state only in `Service` memory | Persist `isEnabled` in Room (`AlarmDao`) and expose live runtime state via singleton `MonitorStateHolder` (`StateFlow<MonitorState>`) |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| Recreating `GeoJsonSource` & `FillLayer` on every slider `onValueChange` tick | Janky slider, flickering polygon, GL thread stalls | Create `GeoJsonSource` + `FillLayer`/`LineLayer` once on `onStyleLoaded`; only call `source.setGeoJson(polygon)` on slider updates | Immediately on mid-range devices during slider drag |
| Continuous `HIGH_ACCURACY` GPS polling when user is 30 km away | 15–25% battery drain per hour, hot phone in pocket | Enforce `PollingPolicy` tiering based on remaining distance | Any commute > 20 minutes |
| Running `Geocoder` on every tiny map drag without debounce | Rate-limited by Play Services, wasted network/CPU | Trigger `Geocoder` only on tap-to-place or debounced (`400ms`) pin settle | Rapid map tapping/panning |

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| Exporting `LocationMonitorService` or `AlarmTriggerActivity` (`android:exported="true"`) | External apps can spoof intents to start/stop monitoring or trigger fake alarms | Set `android:exported="false"` on `LocationMonitorService` and `AlarmTriggerActivity` |
| Leaving `BuildConfig.DEBUG` mock-location injection reachable in release builds | Users or malicious apps could inject fake coordinates in production | Gate mock route simulator strictly behind `if (BuildConfig.DEBUG)` and never declare `ACCESS_MOCK_LOCATION` in release manifest |
| Logging raw user coordinates (`lat, lng`) or street addresses in release Logcat | PII/location history leaked via system logs | Strip/disable debug coordinate logging in release builds (`BuildConfig.DEBUG` guard) |

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Alarm rings at 100% volume instantly | Embarrassing/startling in quiet buses or trains | Gradual fade-in from `0.1f` to `1.0f` over 5–8 seconds |
| Easy tap-to-dismiss button on lock screen | Half-asleep user accidentally silences alarm and misses stop | Require deliberate horizontal `SlideToDismiss` gesture |
| Showing raw GPS accuracy (`±4.2 m`) or technical error codes on Home | Anxiety and cognitive clutter for tired commuters | Calm status copy ("Monitorando · Casa · 1,2 km"); only show gentle GPS warning if no valid fix for > 30s |
| Blocking alarm save when offline (`Geocoder` fails) | User cannot set an alarm inside a subway station | Save immediately with user nickname or fallback coordinate label |

## "Looks Done But Isn't" Checklist

- [ ] **MapLibre in `ModalBottomSheet`:** Tested opening, panning vertically, dragging slider, and closing 10x in a row — no sheet-collapse conflict, no black `SurfaceView` flicker, no GL leak.
- [ ] **64-Vertex Polygon:** Verified by zooming from city level (zoom 10) to street level (zoom 17) — polygon scales geographically with streets, unlike `CircleLayer`.
- [ ] **Android 14/15 `ForegroundService`:** Tested starting monitoring, denying `POST_NOTIFICATIONS`, and revoking `ACCESS_FINE_LOCATION` while backgrounded — zero `ForegroundServiceStartNotAllowedException` crashes.
- [ ] **Lock-Screen `FullScreenIntent`:** Tested on a **locked** physical device with screen off, both with `canUseFullScreenIntent() == true` and `false` (revoked in Settings).
- [ ] **Silent / DND Audio & Vibration:** Tested with ringer muted, media volume at 0%, and Do Not Disturb active — `AlarmAudioController` fades in via alarm stream and `VibratorManager` pulses rhythmically.
- [ ] **Offline Alarm Creation:** Tested in Airplane Mode — map pin placement, 64-vertex radius, and Room persistence succeed without `Geocoder` hanging or crashing.
- [ ] **GPS Jump Resilience:** Verified `TriggerValidator` rejects stale fixes (`elapsedRealtimeNanos`), `accuracy > 100f`, `accuracy > radiusMeters / 2`, and single-hit spikes.

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| `CircleLayer` used instead of GeoJSON `Polygon` | LOW | Replace `CircleLayer` with `GeoJsonSource` + 64-vertex `Polygon` + `FillLayer`/`LineLayer` in Phase 2 |
| `SurfaceView` black-box in `ModalBottomSheet` | LOW | Add `.textureMode(true)` to `MapLibreMapOptions` at `MapView` construction |
| `ForegroundServiceStartNotAllowedException` in production | MEDIUM | Audit all `startForegroundService` call sites to ensure foreground-only entry points, add `try-catch`, sync `MonitorStateHolder` |
| OEM killing `LocationMonitorService` on Xiaomi/Samsung | MEDIUM | Add `Build.MANUFACTURER` detection and contextual battery-settings guide card (`ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`) |
| `USE_FULL_SCREEN_INTENT` revoked by Play Store | HIGH | Submit Play Console *Alarm* core-functionality declaration + ship `canUseFullScreenIntent()` check with `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` prompt |

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| MapLibre `MapView` lifecycle leak & `SurfaceView` z-order | Phase 2 | Open/close `ModalBottomSheet` 10x; verify smooth rounded-corner animation and `onDestroy` called in `onDispose` |
| `ModalBottomSheet` stealing vertical map pan gestures | Phase 2 | Pan map vertically (north/south) inside sheet without triggering sheet collapse |
| `CircleLayer` pixels vs GeoJSON `Polygon` meters | Phase 2 | Zoom in/out from zoom 10 to 17; confirm circle stays locked to physical streets |
| `Geocoder` offline/API 33+ hang | Phase 2 | Place pin and save alarm in Airplane Mode; verify immediate fallback |
| Android 14/15 `ForegroundServiceStartNotAllowedException` | Phase 3 | Test FGS start with/without permissions and from UI; check `startForeground` within 5s |
| GPS jumps, stale fixes, & tunnel false triggers | Phase 3 | Unit-test `TriggerValidator` with stale `elapsedRealtimeNanos`, `accuracy = 150f`, and single-hit spikes |
| OEM battery killers (HyperOS/One UI) & Play policy | Phase 3 & 4 | Verify `isIgnoringBatteryOptimizations()` check + manufacturer-specific settings guidance |
| `USE_FULL_SCREEN_INTENT` & lock-screen wakeup | Phase 4 | Lock physical device, trigger mock route arrival, verify `AlarmTriggerActivity` wakes screen over lock screen |
| `USAGE_ALARM` audio routing, DND, & fade-in | Phase 4 | Test with Silent/DND enabled; verify gradual `0.1f -> 1.0f` fade-in and no duplicate notification sound |

## Sources

- [MapLibre Native Android `MapView.java` lifecycle](https://github.com/maplibre/maplibre-native/blob/main/platform/android/MapLibreAndroid/src/main/java/org/maplibre/android/maps/MapView.java) (via Context7 `/maplibre/maplibre-native`)
- Android Developers — Full-screen intent behavior changes in Android 14 (API 34) & `canUseFullScreenIntent()`
- Android Developers — Foreground service types (`FOREGROUND_SERVICE_LOCATION`) & `ForegroundServiceStartNotAllowedException` (Android 14/15)
- Android Developers — `Geocoder.GeocodeListener` (API 33+) & `isPresent()` behavior
- DontKillMyApp / OEM battery management behaviors (HyperOS/MIUI, One UI) and Google Play `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` policy

---
*Pitfalls research for: Cheguei (Android Kotlin Location-Based Alarm App)*
*Researched: 2026-12-29*
