---
phase: 03-adaptive-background-location-engine
verified: 2026-12-29T16:18:00Z
status: human_needed
score: 5/5 must-haves verified
covered_files:
  - .planning/phases/03-adaptive-background-location-engine/03-01-PLAN.md
  - .planning/phases/03-adaptive-background-location-engine/03-01-SUMMARY.md
  - .planning/phases/03-adaptive-background-location-engine/03-02-PLAN.md
  - .planning/phases/03-adaptive-background-location-engine/03-02-SUMMARY.md
  - .planning/phases/03-adaptive-background-location-engine/03-03-PLAN.md
  - .planning/phases/03-adaptive-background-location-engine/03-03-SUMMARY.md
  - app/build.gradle.kts
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt
  - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt
  - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/PollingPolicy.kt
  - app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt
  - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
  - app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt
  - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/res/values/strings.xml
  - app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt
  - app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt
  - app/src/test/java/dev/carloslira/cheguei/service/LocationServiceControllerTest.kt
  - app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
  - gradle/libs.versions.toml
covered_digest: "v4:sha256:d55506d6a9b2b5063ebb2c2cebbdfdd14cafbc7113579bf3f0304203d92f6876"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Enable an alarm on a physical Android device or emulator and grant ACCESS_FINE_LOCATION / POST_NOTIFICATIONS"
    expected: "Permission rationale dialog appears first; granting starts LocationMonitorService as a foreground location service and displays 'Monitorando • Faltam X km para [Destino]' (or 'Monitorando • [Destino]' before first fix)."
    why_human: "Android runtime permission dialogs, ForegroundService startForeground() timing, and notification shade rendering require a live Android OS."
  - test: "Deny location or notification permission in the rationale or system dialog"
    expected: "Alarm remains saved/toggled with isEnabled = false, no crash occurs, and LocationMonitorService does not start."
    why_human: "System permission grant/deny flow cannot be driven end-to-end in JVM unit tests."
  - test: "Tap 'Parar monitoramento' on the persistent notification while an alarm is active"
    expected: "All active alarms in Room are disabled (isEnabled = false), Home switches back to idle/off state, and LocationMonitorService stops."
    why_human: "Notification PendingIntent dispatch to Service.onStartCommand requires live Android notification shade interaction."
  - test: "Verify OEM battery optimization banner on Home when an alarm is active and PowerManager.isIgnoringBatteryOptimizations() is false"
    expected: "Discreet banner appears on Home; 'Configurar' opens system battery optimization settings (or app details fallback), and 'Dispensar' hides it persistently."
    why_human: "PowerManager OEM battery state and system Settings activity resolution require a real device/emulator."
---

# Phase 3: Adaptive Background Location Engine — Verification Report

**Phase Goal:** Users' active alarms are reliably monitored in the background with battery-adaptive polling, false-trigger protection, and OEM-aware permission guidance.
**Verified:** 2026-12-29T16:18:00Z
**Status:** human_needed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `LOC-01`: Enabling an alarm starts `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`) using `FusedLocationProviderClient` (never `GeofencingClient` or `ACCESS_BACKGROUND_LOCATION`). | ✓ VERIFIED | `AndroidManifest.xml` declares `.service.LocationMonitorService` with `android:foregroundServiceType="location"` and `exported="false"`; `LocationMonitorService` uses `LocationServices.getFusedLocationProviderClient(this)`, calls `ServiceCompat.startForeground(..., FOREGROUND_SERVICE_TYPE_LOCATION)`, and returns `START_STICKY`; `LocationServiceController` gates `startForegroundService` on `ACCESS_FINE_LOCATION`; `grep` across `app/src` found 0 matches for `GeofencingClient`, `ACCESS_BACKGROUND_LOCATION`, `LocalBroadcastManager`, or `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`. |
| 2 | `LOC-02`: Service applies adaptive `PollingPolicy` based on distance to the perimeter edge (>5 km: `BALANCED_POWER_ACCURACY`, 1–5 km: `HIGH_ACCURACY`, <1 km: `HIGH_ACCURACY`) with hysteresis and tier-change re-registration. | ✓ VERIFIED | `PollingPolicy` defines `FAR` (`PRIORITY_BALANCED_POWER_ACCURACY`, 45s/30s), `MEDIUM` (`PRIORITY_HIGH_ACCURACY`, 12s/10s), and `NEAR` (`PRIORITY_HIGH_ACCURACY`, 2.5s/2s) with 200m upward hysteresis (`PollingPolicyTest`: 7/7 passed); `LocationMonitorService.updateMonitoringFromCurrentLocation` selects tier and `applyPollingTier` re-registers `FusedLocationProviderClient` only when `tier != currentPollingTier`. |
| 3 | `LOC-03`: `TriggerValidator` filters invalid fixes (age >15s via `elapsedRealtimeNanos`, `accuracy > 100f` or `> radiusMeters / 2`, impossible speed) and requires 2 consecutive valid hits for both `ENTER` and `EXIT`. | ✓ VERIFIED | `TriggerValidator` enforces `MAX_FIX_AGE_NANOS = 15_000_000_000L`, `MAX_ACCURACY_METERS = 100f`, `fix.accuracyMeters > alarm.radiusMeters / 2f`, `MAX_SPEED_METERS_PER_SECOND = 50.0`, and `REQUIRED_CONSECUTIVE_HITS = 2` for both `TriggerMode.ENTER` and `TriggerMode.EXIT` (`TriggerValidatorTest`: 8/8 passed). |
| 4 | `LOC-04`: User sees a persistent notification (*"Monitorando • Faltam X km para [Destino]"*) with *"Parar monitoramento"* action that disables Room alarms, resets `MonitorStateHolder`, and stops service, plus Phase 3 temporary arrival notification. | ✓ VERIFIED | `MonitoringNotificationHelper` formats `"Monitorando • Faltam ... para ..."`, attaches `ACTION_STOP_MONITORING` (`FLAG_IMMUTABLE`) labeled `"Parar monitoramento"`, and posts `arrival_channel` preview notification (`MonitoringNotificationHelperTest`: 4/4 passed); `LocationMonitorService` handles `ACTION_STOP_MONITORING` via `alarmRepository.disableAll()`, `triggerValidator.reset()`, `monitorStateHolder.reset()`, and `stopForegroundAndSelf()`, and posts `MonitorState.Triggered` + arrival preview on trigger. |
| 5 | `LOC-05`: User is guided through Just-in-Time runtime permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS` on API 33+) with `isEnabled = false` denial fallback and discreet OEM battery optimization guidance (`PowerManager.isIgnoringBatteryOptimizations()`, `batteryPromptDismissed`). | ✓ VERIFIED | `HomeScreen` and `AlarmEditorSheet` show `MonitoringPermissionRationaleDialog` before `RequestMultiplePermissions` (`ACCESS_FINE_LOCATION` + `POST_NOTIFICATIONS` on API 33+); denial keeps/saves `isEnabled = false`; `HomeViewModel` computes `showBatteryOptimizationBanner = enabledAlarms.isNotEmpty() && !isIgnoringBattery && !batteryDismissed` and `HomeScreen` renders `BatteryOptimizationBanner` with `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` + `ACTION_APPLICATION_DETAILS_SETTINGS` fallback (`HomeViewModelTest`, `AlarmEditorViewModelTest` pass). |

**Score:** 5/5 truths verified

### Required Artifacts

All 10 PLAN-declared artifacts across `03-01-PLAN.md`, `03-02-PLAN.md`, and `03-03-PLAN.md` passed `gsd-tools query verify.artifacts` (`all_passed: true`).

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `app/src/main/java/dev/carloslira/cheguei/domain/location/PollingPolicy.kt` | Adaptive polling tiers + hysteresis | ✓ VERIFIED | 88 lines, `@Singleton`, `PollingTier` + `PollingPolicy` |
| `app/src/main/java/dev/carloslira/cheguei/domain/location/TriggerValidator.kt` | Freshness, accuracy, speed, 2-hit validator | ✓ VERIFIED | 123 lines, `LocationFix`, `ValidationResult`, `TriggerValidator` |
| `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt` | `disableAll()` contract | ✓ VERIFIED | Implemented in `AlarmRepositoryImpl` + `AlarmDao.disableAll()` |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` | Foreground location service | ✓ VERIFIED | 351 lines, `@AndroidEntryPoint`, `START_STICKY`, weak-signal ticker |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` | Permission-checked start/stop | ✓ VERIFIED | 51 lines, `@Singleton`, `syncMonitoring` |
| `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` | Channels, persistent & arrival notifications | ✓ VERIFIED | 194 lines, `@Singleton`, deduplicated updates |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` | Service sync + battery banner state | ✓ VERIFIED | 134 lines, `@HiltViewModel`, `ON_RESUME` refresh |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | JIT permissions + OEM battery banner | ✓ VERIFIED | 441 lines, `MonitoringPermissionRationaleDialog`, `BatteryOptimizationBanner` |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` | Permission-denied `isEnabled = false` + sync | ✓ VERIFIED | 299 lines, `onSaveClick(permissionsGranted, onSaved)` |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` | JIT permission flow on save | ✓ VERIFIED | 416 lines, `RequestMultiplePermissions` + rationale |

### Key Link Verification

All 8 PLAN-declared key links across `03-01-PLAN.md`, `03-02-PLAN.md`, and `03-03-PLAN.md` passed `gsd-tools query verify.key-links` (`all_verified: true`).

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full Kotlin compile, JVM unit tests, and debug APK assembly | `./gradlew compileDebugKotlin testDebugUnitTest assembleDebug` | `BUILD SUCCESSFUL in 1m 31s` (exit 0) | ✓ PASS |
| Forbidden API check (`GeofencingClient`, `ACCESS_BACKGROUND_LOCATION`, `LocalBroadcastManager`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) | `grep -rnE ... app/src/` | `NONE_FOUND` | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| `LOC-01` | `03-02` | `LocationMonitorService` (`foregroundServiceType="location"`, `START_STICKY`), `FusedLocationProviderClient`, no `GeofencingClient` / `ACCESS_BACKGROUND_LOCATION` | ✓ SATISFIED | `AndroidManifest.xml`, `LocationMonitorService.kt`, `LocationServiceController.kt` |
| `LOC-02` | `03-01`, `03-02` | Adaptive `PollingPolicy` (>5 km, 1–5 km, <1 km) + tier re-registration | ✓ SATISFIED | `PollingPolicy.kt`, `PollingPolicyTest.kt`, `LocationMonitorService.kt` |
| `LOC-03` | `03-01` | `TriggerValidator` (age <=15s, `accuracy <= 100f && <= radius/2`, speed <=50 m/s, 2 consecutive hits) | ✓ SATISFIED | `TriggerValidator.kt`, `TriggerValidatorTest.kt` |
| `LOC-04` | `03-02` | Persistent notification (*"Monitorando • Faltam X km para [Destino]"*) + stop action | ✓ SATISFIED | `MonitoringNotificationHelper.kt`, `MonitoringNotificationHelperTest.kt`, `LocationMonitorService.kt` |
| `LOC-05` | `03-03` | Runtime permissions (`ACCESS_FINE_LOCATION`, `POST_NOTIFICATIONS`) + OEM battery optimization banner | ✓ SATISFIED | `HomeScreen.kt`, `HomeViewModel.kt`, `AlarmEditorSheet.kt`, `AlarmEditorViewModel.kt` |

### Anti-Patterns Found

None. `grep` across all Phase 3 source files for `TBD`, `FIXME`, `XXX`, `TODO`, `HACK`, `PLACEHOLDER`, `not yet implemented`, and `coming soon` returned 0 matches.

### Human Verification Required

1. **Foreground Service & Persistent Notification**
   - **Test:** Enable an alarm on a physical Android device or emulator and grant `ACCESS_FINE_LOCATION` and `POST_NOTIFICATIONS`.
   - **Expected:** Rationale dialog appears first; granting starts `LocationMonitorService` and shows `"Monitorando • Faltam X km para [Destino]"` (or `"Monitorando • [Destino]"` before first fix).
   - **Why human:** Runtime permission dialogs, `startForeground()`, and notification shade rendering require a live Android OS.

2. **Permission Denial Fallback**
   - **Test:** Deny location or notification permission when prompted.
   - **Expected:** Alarm remains saved/toggled with `isEnabled = false`, no crash occurs, and `LocationMonitorService` does not start.
   - **Why human:** OS permission denial flow requires live device interaction.

3. **Notification Quick Stop Action**
   - **Test:** Tap *"Parar monitoramento"* on the persistent notification while an alarm is active.
   - **Expected:** All active alarms in Room are disabled (`isEnabled = false`), Home returns to idle, and `LocationMonitorService` stops.
   - **Why human:** Notification `PendingIntent` dispatch requires live Android notification shade interaction.

4. **OEM Battery Optimization Banner**
   - **Test:** With an active alarm and `PowerManager.isIgnoringBatteryOptimizations() == false`, inspect Home.
   - **Expected:** Discreet battery banner appears; *"Configurar"* opens battery settings (or app details fallback), and *"Dispensar"* hides it persistently.
   - **Why human:** `PowerManager` state and OEM Settings activity resolution require a real device/emulator.

---

_Verified: 2026-12-29T16:18:00Z_
_Verifier: the agent (gsd-verifier)_
