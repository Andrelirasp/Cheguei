# Feature Research

**Domain:** Android Location-Based Commuter Alarm (Humanized, Offline-First)
**Researched:** 2026-12-29
**Confidence:** MEDIUM (Competitor landscape & user pain points via verified web research; product constraints & UX philosophy from `PROJECT.md`)

## Feature Landscape

### Table Stakes (Users Expect These)

Features users assume exist in any Android location-based alarm. Missing these causes immediate abandonment or 1-star reviews.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| **Map Pin Placement & Reverse Geocoding** | Users expect to tap a map to pick a stop and see a human-readable place name/address rather than raw coordinates | MEDIUM | Uses MapLibre `MapView` + native Android `Geocoder` (zero API cost). |
| **Adjustable Trigger Radius** | Commuters need buffer distance (e.g., 200m–5000m) to wake up and pack belongings before the vehicle passes the stop | MEDIUM | Must render in real geographic meters (64-vertex spherical GeoJSON `Polygon`), never screen-pixel `CircleLayer`. |
| **Entry & Exit Trigger Modes** | Users expect both "wake me when arriving at X" (`ENTER`) and "alert me when leaving Y" (`EXIT`) | LOW | Phrased humanly as *"Avise ao chegar"* / *"Avise ao sair"*. |
| **Saved Alarms List with Quick Toggle** | Daily commuters reuse "Casa" and "Trabalho" and expect one-tap activation without recreating the pin each trip | LOW | Persisted in Room (`AlarmEntity`), toggleable directly from Home. |
| **Reliable Background Monitoring** | The alarm must keep tracking when the screen locks or the phone is in a pocket/bag | HIGH | Requires `ForegroundService` (`foregroundServiceType="location"`) + `FusedLocationProviderClient`; `GeofencingClient` fails under Doze. |
| **Lock-Screen Full-Screen Alarm** | Half-asleep commuters cannot unlock their phone, pull down the shade, and hunt for a small notification | MEDIUM | `AlarmTriggerActivity` launched via `IMPORTANCE_HIGH` notification with `setFullScreenIntent`, `setShowWhenLocked`, `setTurnScreenOn`. |
| **Silent / DND Audio Override + Vibration** | Commuters often keep phones on silent/vibrate; the alarm must still wake them | LOW | `AudioAttributes.USAGE_ALARM` stream + `VibratorManager` rhythmic waveform. |
| **Persistent Monitoring Notification** | Required by Android for foreground location services and reassures users the app is actively watching their stop | LOW | Must show calm, non-technical status (destination + distance) with quick stop action. |
| **OEM Battery Optimization Guidance** | Xiaomi (HyperOS/MIUI), Samsung (One UI), and Oppo/Vivo aggressively kill background apps unless whitelisted | LOW | Check `PowerManager.isIgnoringBatteryOptimizations()` and surface a gentle onboarding/banner prompt. |

### Differentiators (Competitive Advantage)

Features that set **Cheguei** apart from legacy GPS alarm apps (*Wake Me There*, *Naplarm*, *GPS Alarm*) by aligning with the humanized commuter UX and solving the battery-vs-reliability paradox.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| **Humanized Copy & Nickname-First Hierarchy** | Eliminates robotic GPS jargon ("Geofence 1000m ENTER") in favor of calm commuter language (*"Casa"*, *"Acordar 1 km antes"*, *"Avise ao chegar"*) | LOW | Primary title = user nickname; street address = subtle subtitle. |
| **Calm Active Monitoring Card** | Replaces cluttered telemetry dashboards with a reassuring radar pulse, destination label, and live remaining distance | MEDIUM | Surfaces GPS warnings *only* if signal is weak/lost for >30s; hides raw `±4 m` accuracy badges. |
| **Single-Modal Map Editor (`ModalBottomSheet`)** | Keeps the entire create/edit flow in one cohesive sheet over Home, eliminating fragmented multi-screen wizards | HIGH | Requires careful `requestDisallowInterceptTouchEvent` handling so map panning does not fight sheet dragging. |
| **Adaptive Distance-Based Polling (`PollingPolicy`)** | Solves the #1 complaint in GPS alarm reviews (10–30% battery drain vs. missed stops) by scaling GPS frequency to proximity | HIGH | >5 km: `BALANCED_POWER_ACCURACY` (30–60s); 1–5 km: `HIGH_ACCURACY` (10–15s); <1 km: `HIGH_ACCURACY` (2–3s). |
| **Anti-False-Trigger Validation (`TriggerValidator`)** | Prevents waking tired commuters prematurely due to a single erratic cell-tower or GPS jump | MEDIUM | Requires accuracy `<= 100f` and `<= radiusMeters / 2`, plus **2 consecutive valid hits** inside the zone. |
| **Sleepy-Safe `SlideToDismiss` Gesture** | Prevents accidental dismissal from a groggy tap while waking up on a moving bus or train | MEDIUM | Custom Compose drag gesture on `AlarmTriggerActivity`. |
| **Gradual Audio Fade-In** | Wakes the user gently (5–8s ramp from `0.1f` volume) instead of blasting a siren that startles the entire bus/train | LOW | Handled in `AlarmAudioController` with toggleable gradual sound & vibration switches. |
| **100% Free, Ad-Free, Zero-API-Key Stack** | Competitors gate basic features (multiple alarms, no ads, themes) behind paywalls or require Google Maps billing | LOW | MapLibre 13.7.1 + OpenFreeMap Dark + native `Geocoder` = zero cost at any scale. |
| **Debug Route Simulator (`BuildConfig.DEBUG`)** | Enables deterministic end-to-end verification and portfolio demos without physically riding transit | MEDIUM | Injects mock coordinates into the location pipeline; stripped from release builds. |

### Anti-Features (Commonly Requested, Often Problematic)

Features that appear useful on paper or exist in competitors, but undermine Cheguei's reliability, UX calm, or v1 scope.

| Feature | Why Requested | Why Problematic | Alternative |
|---------|---------------|-----------------|-------------|
| **`ACCESS_BACKGROUND_LOCATION` ("Allow all the time") in MVP** | Seems standard for "background location apps" | Triggers intimidating Android 11+ system prompts, Play Store policy scrutiny, and user privacy distrust—unnecessary when alarms are started manually | Start monitoring explicitly in foreground via `ForegroundService` (`foregroundServiceType="location"`). |
| **Android `GeofencingClient` API** | Advertised by Google as battery-efficient geofencing | Suffers 2–5 minute Doze/OEM batching delays, causing commuters to blow past their stop before triggering | Active `ForegroundService` with `FusedLocationProviderClient` + adaptive `PollingPolicy`. |
| **Raw GPS Telemetry on Home (`±4 m`, lat/lng, provider)** | Power users ask for "diagnostics" | Creates visual clutter and cognitive anxiety for tired commuters; contradicts humanized design | Show only remaining distance and calm status; surface GPS warning only after >30s signal loss. |
| **Recurring Weekday/Time Schedules (v1)** | Daily commuters want alarms to auto-arm Mon–Fri at 7:30 AM | Adds `AlarmManager` / `WorkManager` scheduling complexity, edge cases around holidays/remote days, and requires `ACCESS_BACKGROUND_LOCATION` | One-tap toggle on saved alarms ("Casa", "Trabalho") in v1; defer schedules to v2+. |
| **Headphone-Only Audio Routing (v1)** | Popular transit etiquette request (don't disturb other passengers) | Audio routing edge cases (Bluetooth earbuds disconnecting mid-nap, silent failure if user thinks sound is playing) risk missed stops | Gradual fade-in + rhythmic vibration in v1; evaluate safe headphone routing with speaker fallback in v1.x. |
| **Multi-Stop Chained Routes / Live Transit Timetables** | Appealing for complex transfers | Turns a focused, reliable alarm into a bloated transit navigation app requiring external GTFS/API dependencies | Allow quick toggling between saved single-stop alarms; keep focus on single active trip reliability. |
| **User Accounts, Cloud Sync, Ads, or Paid Tiers** | Standard monetization/retention playbook | Violates Cheguei's core identity (100% free, ad-free, offline-first) and adds auth/backend overhead | Local-only Room + DataStore persistence. |
| **Google Maps / Places Autocomplete API** | Familiar search bar UX | Requires Google Cloud billing account, API keys, and per-request fees | Tap-to-place pin on MapLibre + native Android `Geocoder` reverse geocoding. |

## Feature Dependencies

```
[Foundation: Room + Hilt + DataStore]
    ├──requires──> [Saved Alarms List & Quick Toggle]
    │                  └──enhances──> [Home Monitoring Highlight Card]
    └──requires──> [Modal Map Editor (MapLibre + Geocoder + 64-vertex GeoJSON)]
                       └──requires──> [Adaptive Background Location Engine (ForegroundService + PollingPolicy + TriggerValidator)]
                                          ├──requires──> [Persistent Monitoring Notification]
                                          ├──requires──> [OEM Battery Optimization Guidance]
                                          └──requires──> [Lock-Screen Alarm & Audio (FullScreenIntent + SlideToDismiss + Fade-In)]
                                                             └──enhances──> [Debug Route Simulator (BuildConfig.DEBUG)]

[GeofencingClient] ──conflicts──> [Adaptive ForegroundService Polling]
[ACCESS_BACKGROUND_LOCATION] ──conflicts──> [Zero-Friction Foreground-Only MVP Permissions]
```

### Dependency Notes

- **Location Engine requires Modal Map Editor + Foundation:** An alarm must exist in Room with coordinates, radius, and trigger mode (`ENTER`/`EXIT`) before `LocationMonitorService` can track it.
- **Lock-Screen Alarm requires Location Engine:** `AlarmTriggerActivity` and `AlarmAudioController` are fired when `TriggerValidator` confirms 2 consecutive valid hits inside the target perimeter.
- **Adaptive `PollingPolicy` + `TriggerValidator` enhance Reliability & Battery:** Together they eliminate both false wake-ups from GPS jitter and battery drain on long trips.
- **`GeofencingClient` conflicts with Adaptive `ForegroundService`:** Mixing passive OS geofencing with active foreground polling creates duplicate triggers and unpredictable Doze delays.

## MVP Definition

### Launch With (v1)

Minimum viable product — aligned with Cheguei's 4-phase roadmap and core reliability promise.

- [ ] **Foundation & Persistence** — Room (`AlarmEntity`, `AlarmDao`, `AlarmRepository`), DataStore Preferences, Hilt DI, Material 3 Dark Mode.
- [ ] **Home Screen** — Active monitoring highlight card (radar pulse, nickname, remaining distance), saved alarms list with toggle/edit, single `+` FAB.
- [ ] **Modal Map Editor** — `ModalBottomSheet` with MapLibre `MapView`, touch-conflict prevention, tap-to-place pin, 64-vertex spherical GeoJSON radius polygon, distance slider (200m–5000m), `Ao chegar`/`Ao sair` selector, gradual sound & vibration switches, native `Geocoder`.
- [ ] **Adaptive Background Location Engine** — `LocationMonitorService` (`foregroundServiceType="location"`), `FusedLocationProviderClient`, `PollingPolicy`, `TriggerValidator` (accuracy + 2 consecutive hits), `MonitorStateHolder` (`StateFlow`), persistent notification, OEM battery optimization prompt.
- [ ] **Lock-Screen Alarm & Audio** — `AlarmTriggerActivity` (`FullScreenIntent`, lock-screen flags), `SlideToDismiss`, `AlarmAudioController` (`USAGE_ALARM`, 5–8s fade-in, rhythmic vibration), plus `BuildConfig.DEBUG` route simulator.

### Add After Validation (v1.x)

Features to consider once v1 real-world commute reliability is proven.

- [ ] **Headphone-Only Mode with Speaker Fallback** — Add when commuters validate v1 audio behavior and request Bluetooth-only alerts (with automatic speaker fallback if headphones disconnect).
- [ ] **Address Search Bar (Offline/Native Geocoder)** — Add if tap-to-place on map proves slow for unfamiliar destinations, using free `Geocoder.getFromLocationName()` without Places API billing.
- [ ] **Vibration-Only / Rush Hour Preset** — Quick toggle for crowded metro/bus rides where audio is undesirable.

### Future Consideration (v2+)

Features to defer until core product-market fit and reliability metrics are established.

- [ ] **Recurring Weekday/Time Schedules** — Auto-arming "Casa" or "Trabalho" on commute days (requires `AlarmManager` + background location permission reassessment).
- [ ] **Subway / Tunnel Dead-Reckoning** — Speed/heading extrapolation or cell-tower fallback when GPS drops underground.
- [ ] **Custom Ringtone Picker** — Allow users to pick their own gentle wake-up tone beyond the built-in alarm sound.

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Adaptive Background Location Engine (`ForegroundService` + `PollingPolicy` + `TriggerValidator`) | HIGH | HIGH | P1 |
| Lock-Screen Alarm (`FullScreenIntent` + `SlideToDismiss` + `USAGE_ALARM` fade-in) | HIGH | MEDIUM | P1 |
| Modal Map Editor (MapLibre + 64-vertex GeoJSON + `Geocoder`) | HIGH | HIGH | P1 |
| Humanized Home Screen (Active Card + Saved Alarms Toggle) | HIGH | MEDIUM | P1 |
| OEM Battery Optimization Guidance | HIGH | LOW | P1 |
| Debug Route Simulator (`BuildConfig.DEBUG`) | MEDIUM | MEDIUM | P1 |
| Headphone-Only Mode (with speaker fallback) | MEDIUM | MEDIUM | P2 |
| Native Geocoder Text Search | MEDIUM | LOW | P2 |
| Recurring Weekday Schedules | MEDIUM | HIGH | P3 |
| Underground Tunnel Dead-Reckoning | LOW | HIGH | P3 |

**Priority key:**
- P1: Must have for launch (v1)
- P2: Should have, add after v1 validation (v1.x)
- P3: Nice to have, future consideration (v2+)

## Competitor Feature Analysis

| Feature | Wake Me There (MapFactor) | Don't Miss the Stop | GPS Alarm (Mapfulness) | Cheguei (Our Approach) |
|---------|---------------------------|---------------------|------------------------|------------------------|
| **Pricing / Ads** | Free with ads / paid upgrade | Freemium | Freemium | **100% Free, Ad-Free, Zero-API-Key** |
| **Map & Search** | Proprietary / OSM | Google Maps / Offline | Google Maps link share | **MapLibre + OpenFreeMap Dark + Native Geocoder** |
| **Background Engine** | Configurable polling | Offline GPS + cell | GPS + auto-zoom | **Adaptive `ForegroundService` (`PollingPolicy` + `TriggerValidator`)** |
| **Entry / Exit Triggers** | Yes (On-Entry & On-Leave) | On-Entry + Multi-stop | On-Entry | **Yes (*"Avise ao chegar"* / *"Avise ao sair"*)** |
| **UX / Copy Tone** | Functional / Technical | Utility-focused | Feature-dense / TTS | **Humanized commuter UX (nicknames, calm status, zero clutter)** |
| **Dismissal UX** | Standard alarm button | Standard dismiss | Voice/TTS + dismiss | **Sleepy-safe `SlideToDismiss` + 5–8s gradual fade-in** |
| **Headphone Mode** | No | Yes | Partial | **Deferred to v1.x (focus v1 on fail-safe wake-up)** |
| **Recurring Schedules** | Time + Distance hybrid | Yes (weekly) | No | **Deferred to v2+ (one-tap saved alarm toggle in v1)** |

## Sources

- `PROJECT.md` — Cheguei vision, constraints, humanized UX philosophy, and 4-phase architecture (Confidence: HIGH)
- Competitor & Google Play feature analysis: *Wake Me There* (MapFactor), *Don't Miss the Stop: GPS Alarm*, *Naplarm*, *GPS Alarm* (Mapfulness) via web search (Confidence: MEDIUM)
- User review & Android power-management pain point analysis (Doze Mode, Xiaomi/Samsung OEM task killers, battery drain vs. missed triggers) via web search (Confidence: MEDIUM)

---
*Feature research for: Cheguei (Humanized Android Location-Based Alarm)*
*Researched: 2026-12-29*
