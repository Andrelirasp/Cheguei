---
phase: 04-lock-screen-trigger-audio-debug-simulator
verified: 2026-12-29T16:45:00Z
status: human_needed
score: 4/4 must-haves verified
covered_files:
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-01-PLAN.md
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-01-SUMMARY.md
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-02-PLAN.md
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-02-SUMMARY.md
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-03-PLAN.md
  - .planning/phases/04-lock-screen-trigger-audio-debug-simulator/04-03-SUMMARY.md
  - app/src/main/AndroidManifest.xml
  - app/src/main/java/dev/carloslira/cheguei/domain/model/MonitorState.kt
  - app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt
  - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
  - app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerActivity.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/trigger/SlideToDismiss.kt
  - app/src/main/res/values/strings.xml
  - app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt
  - app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt
covered_digest: "v4:sha256:040088287dc9ab1f9bf9507159b59a21bf9d3ef8b52e3817a95de4f0abf9e8d9"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "Lock-screen FullScreenIntent wake-up and Android 14+ FSI banner"
    expected: "With an active alarm and device screen locked, triggering arrival via MockRouteSimulator wakes the screen and displays AlarmTriggerActivity over the lock screen. On Android 14+ with Full-Screen Intent revoked, HomeScreen displays the discreet FullScreenIntentBanner linking to Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT."
    why_human: "OS lock-screen wake-up, keyguard bypass, and Android 14+ NotificationManager.canUseFullScreenIntent() system behavior require physical device or emulator runtime testing."
  - test: "USAGE_ALARM 6s fade-in and Silent/DND bypass"
    expected: "With device in Silent or Do Not Disturb mode, triggering an alarm plays the system alarm tone (TYPE_ALARM) ramping smoothly from 0.1f to 1.0f over 6 seconds without overlapping notification chime, accompanied by rhythmic vibration."
    why_human: "Audio focus, hardware MediaPlayer volume ramp, DND stream bypass, and VibratorManager haptic feel cannot be verified in JVM unit tests."
  - test: "SlideToDismiss >= 85% gesture, BackHandler lock, and DebugSimulatorSheet end-to-end flow"
    expected: "Pressing system Back on AlarmTriggerActivity does not dismiss it; dragging SlideToDismiss < 85% springs back; dragging >= 85% immediately stops audio/vibration, disables the alarm in Room, stops LocationMonitorService if no other alarms are active, and closes the Activity. Running the stepped simulator from the Home debug chip triggers the full flow end-to-end."
    why_human: "Touch drag physics, BackHandler gesture interception, and multi-step ForegroundService-to-Activity launch require interactive device verification."
---

# Phase 4: Lock-Screen Trigger, Audio & Debug Simulator Verification Report

**Phase Goal:** Users are reliably woken on locked or silenced devices with gradual alarm audio, sleepy-safe dismissal, and an end-to-end debug route simulator.
**Verified:** 2026-12-29T16:45:00Z
**Status:** human_needed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| #   | Truth | Status | Evidence |
| --- | ----- | ------ | -------- |
| 1   | Confirmed arrival/exit posts an `IMPORTANCE_HIGH` notification (silent channel) with `FullScreenIntent` that launches `AlarmTriggerActivity` even over a locked screen (`showWhenLocked`, `turnScreenOn`, `FLAG_KEEP_SCREEN_ON`). | ✓ VERIFIED | `MonitoringNotificationHelper.kt` creates `arrival_alarm_channel` (`IMPORTANCE_HIGH`, `setSound(null, null)`, `enableVibration(false)`), deletes legacy `arrival_channel`, and attaches `setFullScreenIntent(..., true)` targeting `AlarmTriggerActivity`. `AlarmTriggerActivity.kt` sets `setShowWhenLocked(true)`, `setTurnScreenOn(true)`, and `FLAG_KEEP_SCREEN_ON`; `AndroidManifest.xml` declares `android:exported="false"` and `showOnLockScreen="true"`. `HomeScreen.kt` / `HomeViewModel.kt` observe `MonitorState.Triggered` in foreground and show `FullScreenIntentBanner` when `canUseFullScreenIntent()` is false. |
| 2   | Trigger screen displays an animated pulse, large destination nickname, and a `SlideToDismiss` gesture while `AlarmAudioController` plays `USAGE_ALARM` audio (5–8s gradual fade-in) and rhythmic vibration, bypassing Silent/DND mode. | ✓ VERIFIED | `AlarmTriggerScreen.kt` renders a 2-ring `rememberInfiniteTransition` radar pulse, `Entrada`/`Saída` badge, `displaySmall` destination label, `BackHandler(enabled = true)` lock, and `SlideToDismiss` (`DISMISS_THRESHOLD = 0.85f`) with no secondary buttons. `AlarmAudioController.kt` uses `RingtoneManager.TYPE_ALARM` (`TYPE_RINGTONE` fallback), `AudioAttributes.USAGE_ALARM` + `AUDIOFOCUS_GAIN_TRANSIENT`, 30-step 6,000 ms fade-in (`0.1f -> 1.0f`), and `VibratorManager`/`Vibrator` waveform. `AlarmAudioControllerTest` (4/4) and `SlideToDismissTest` (3/3) pass. |
| 3   | Completing `SlideToDismiss` immediately stops audio and vibration, disables the triggered alarm in Room, and stops `LocationMonitorService` when no other alarms remain active. | ✓ VERIFIED | `LocationMonitorService.kt` tracks `triggeredAlarmIds` and defers Room disablement on trigger. `AlarmTriggerViewModel.dismissAlarm(alarmId)` immediately calls `alarmAudioController.stop()`, `monitoringNotificationHelper.cancelArrivalNotification(alarmId)`, `alarmRepository.setEnabled(alarmId, false)`, `locationServiceController.syncMonitoring(hasOtherActive)`, and `monitorStateHolder.reset()`, then sets `isDismissed = true` so `AlarmTriggerActivity` calls `finish()`. `AlarmTriggerViewModelTest` (2/2) passes. |
| 4   | In `BuildConfig.DEBUG` builds, `MockRouteSimulator` lets the developer inject simulated route coordinates to verify the complete tracking-to-lock-screen-trigger flow without riding transit. | ✓ VERIFIED | `MockRouteSimulator.kt` builds 4-step `ENTER`/`EXIT` approaches and gates `injectCoordinate`/`runSteppedSimulation` with `if (!BuildConfig.DEBUG) return`. `LocationMonitorService.kt` gates `ACTION_INJECT_MOCK_LOCATION` behind `BuildConfig.DEBUG`, validates bounds via `isValidCoordinate`, optionally resets `TriggerValidator`, and feeds `Location("mock")` to `handleLocation()`. `HomeScreen.kt` gates the debug `AssistChip` and `DebugSimulatorSheet` behind `BuildConfig.DEBUG`. `MockRouteSimulatorTest` (3/3) passes. |

**Score:** 4/4 truths verified (automated/code checks; on-device UAT required for lock-screen, Silent/DND audio, and interactive gesture behavior)

### Required Artifacts

| Artifact | Expected | Status | Details |
| -------- | -------- | ------ | ------- |
| `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` | Singleton `USAGE_ALARM` MediaPlayer fade-in and VibratorManager/Vibrator controller | ✓ VERIFIED | Exists, 244 lines, wired in `LocationMonitorService` and `AlarmTriggerViewModel` |
| `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` | Silent `arrival_alarm_channel` and `FullScreenIntent` notification builder | ✓ VERIFIED | Exists, 242 lines, wired in `LocationMonitorService` and `AlarmTriggerViewModel` |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` | Trigger bridge + `BuildConfig.DEBUG` mock location injector | ✓ VERIFIED | Exists, 400 lines, wired to `AlarmAudioController`, `MonitoringNotificationHelper`, and `MockRouteSimulator` |
| `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerActivity.kt` | Lock-screen Activity hosting `AlarmTriggerScreen` | ✓ VERIFIED | Exists, 114 lines, registered in `AndroidManifest.xml` (`exported="false"`, `showOnLockScreen="true"`) |
| `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerScreen.kt` | Minimalist trigger screen with pulse, label, `BackHandler`, and `SlideToDismiss` | ✓ VERIFIED | Exists, 157 lines, hosted by `AlarmTriggerActivity` |
| `app/src/main/java/dev/carloslira/cheguei/ui/trigger/SlideToDismiss.kt` | Horizontal drag slider with `>= 85%` completion threshold | ✓ VERIFIED | Exists, 170 lines, hosted by `AlarmTriggerScreen` |
| `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModel.kt` | Dismissal orchestration for audio, notification, Room, service, and state | ✓ VERIFIED | Exists, 58 lines, injected in `AlarmTriggerActivity` |
| `app/src/main/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulator.kt` | Stepped route generator and debug location injector | ✓ VERIFIED | Exists, 151 lines, used by `DebugSimulatorSheet` and `LocationMonitorService` |
| `app/src/main/java/dev/carloslira/cheguei/ui/debug/DebugSimulatorSheet.kt` | Debug-only `ModalBottomSheet` for stepped/manual simulation | ✓ VERIFIED | Exists, 213 lines, opened from `HomeScreen` when `BuildConfig.DEBUG` |
| `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` | Unit tests for 6s fade-in, immediate full-volume, stop cleanup | ✓ VERIFIED | 4 tests passing |
| `app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt` | Unit tests for `TRIG-04` dismissal orchestration | ✓ VERIFIED | 2 tests passing |
| `app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt` | Unit tests for `>= 85%` threshold calculation | ✓ VERIFIED | 3 tests passing |
| `app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt` | Unit tests for stepped `ENTER`/`EXIT` routes and coordinate bounds | ✓ VERIFIED | 3 tests passing |

### Key Link Verification

Note: `gsd-tools query verify.key-links` reported `Target not referenced in source` for Kotlin same-package/file-name references; all 6 key links were verified directly by inspecting the Kotlin source files:

| From | To | Via | Status | Details |
| ---- | -- | --- | ------ | ------- |
| `LocationMonitorService.kt` | `AlarmAudioController.kt` | `alarmAudioController.start(gradualVolume, vibrationEnabled)` | ✓ WIRED | Verified at `LocationMonitorService.kt:252-255` |
| `LocationMonitorService.kt` | `MonitoringNotificationHelper.kt` | `notificationHelper.showArrivalAlarmNotification(alarmId, label, triggerMode)` | ✓ WIRED | Verified at `LocationMonitorService.kt:263-267` |
| `AlarmTriggerViewModel.kt` | `AlarmAudioController.kt` | `alarmAudioController.stop()` inside `dismissAlarm(alarmId)` | ✓ WIRED | Verified at `AlarmTriggerViewModel.kt:41` |
| `HomeScreen.kt` | `AlarmTriggerActivity.kt` | `LaunchedEffect(uiState.triggeredAlarm)` launching `AlarmTriggerActivity` | ✓ WIRED | Verified at `HomeScreen.kt:112-121` |
| `MockRouteSimulator.kt` | `LocationMonitorService.kt` | `ACTION_INJECT_MOCK_LOCATION` intent | ✓ WIRED | Verified at `MockRouteSimulator.kt:107-115` and `LocationMonitorService.kt:142-167` |
| `HomeScreen.kt` | `DebugSimulatorSheet.kt` | `if (BuildConfig.DEBUG)` `AssistChip` + `DebugSimulatorSheet(...)` | ✓ WIRED | Verified at `HomeScreen.kt:158-174` and `252-257` |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
| -------- | ------- | ------ | ------ |
| Kotlin compilation, full unit test suite, and debug APK build | `./gradlew compileDebugKotlin testDebugUnitTest assembleDebug` | `BUILD SUCCESSFUL`; 77 unit tests across 14 test classes: 77 passed, 0 failed, 0 skipped | ✓ PASS |
| Forbidden APIs scan | `grep -rn -E "GeofencingClient\|LocalBroadcastManager\|ACCESS_BACKGROUND_LOCATION\|REQUEST_IGNORE_BATTERY_OPTIMIZATIONS\|CircleLayer" app/src/main/ ` | 0 matches for `GeofencingClient`, `LocalBroadcastManager`, `ACCESS_BACKGROUND_LOCATION`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; `CircleLayer` only in Phase 2 `MapLibreEditorView.kt` pin dot (radius uses `GeoJsonSource` + `Polygon`) | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| ----------- | ----------- | ----------- | ------ | -------- |
| TRIG-01 | 04-01, 04-02 | `IMPORTANCE_HIGH` silent notification + `setFullScreenIntent` launching `AlarmTriggerActivity` on locked screens | ✓ SATISFIED (pending device UAT) | `MonitoringNotificationHelper.kt`, `AlarmTriggerActivity.kt`, `AndroidManifest.xml`, `HomeScreen.kt` |
| TRIG-02 | 04-02 | Clean trigger screen with animated pulse, large destination nickname, and `SlideToDismiss` | ✓ SATISFIED (pending device UAT) | `AlarmTriggerScreen.kt`, `SlideToDismiss.kt`, `SlideToDismissTest.kt` |
| TRIG-03 | 04-01 | `AlarmAudioController` plays `USAGE_ALARM` audio (5–8s fade-in) + rhythmic `VibratorManager` waveform bypassing Silent/DND | ✓ SATISFIED (pending device UAT) | `AlarmAudioController.kt`, `AlarmAudioControllerTest.kt` |
| TRIG-04 | 04-02 | Completing `SlideToDismiss` stops audio/vibration, disables alarm in Room, stops `LocationMonitorService` if no other alarms active | ✓ SATISFIED | `AlarmTriggerViewModel.kt`, `LocationMonitorService.kt`, `AlarmTriggerViewModelTest.kt` |
| TRIG-05 | 04-03 | `BuildConfig.DEBUG` `MockRouteSimulator` injects mock coordinates to test end-to-end flow | ✓ SATISFIED (pending device UAT) | `MockRouteSimulator.kt`, `DebugSimulatorSheet.kt`, `LocationMonitorService.kt`, `MockRouteSimulatorTest.kt` |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
| ---- | ---- | ------- | -------- | ------ |
| `MonitoringNotificationHelper.kt` | 29 | Kotlin compiler warning: `@ApplicationContext` annotation target (`KT-73255`) | ℹ️ Info | Non-blocking; pre-existing Kotlin 2.2 annotation-target warning |

Zero `TBD`, `FIXME`, `XXX`, `TODO`, `HACK`, or `PLACEHOLDER` markers found in any Phase 4 file.

### Human Verification Required

1. **Lock-screen `FullScreenIntent` wake-up & Android 14+ banner**
   - **Test:** Enable an alarm, lock the device screen, and trigger arrival via `DebugSimulatorSheet` (or real GPS). On Android 14+, revoke Full-Screen Intent permission in system settings and return to Home.
   - **Expected:** `AlarmTriggerActivity` wakes the screen and appears over the lock screen. When permission is revoked on Android 14+, `HomeScreen` displays `FullScreenIntentBanner` linking to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.
   - **Why human:** OS lock-screen wake-up and Android 14+ system permission behavior cannot be verified in JVM unit tests.

2. **`USAGE_ALARM` 6s fade-in & Silent/DND bypass**
   - **Test:** Put the device in Silent / Do Not Disturb mode and trigger an alarm with `gradualVolume = true` and `vibrationEnabled = true`.
   - **Expected:** System alarm ringtone plays over `USAGE_ALARM`, ramping smoothly from `0.1f` to `1.0f` over 6 seconds without overlapping notification chime, accompanied by rhythmic vibration.
   - **Why human:** Audio hardware volume ramp, DND bypass, and physical haptic feel require on-device testing.

3. **`SlideToDismiss` gesture, `BackHandler` lock, and `MockRouteSimulator` end-to-end flow**
   - **Test:** Open `Debug GPS` chip on Home, select an active alarm, tap *"Simular aproximação em etapas"*. On `AlarmTriggerActivity`, press Back, drag `< 85%` and release, then drag `>= 85%`.
   - **Expected:** Back button is blocked; `< 85%` drag springs back; `>= 85%` drag immediately stops audio/vibration, disables the alarm in Room, stops `LocationMonitorService` if no other alarms are active, and closes the Activity.
   - **Why human:** Touch gesture physics and interactive `ForegroundService`-to-`Activity` flow require on-device testing.

---

_Verified: 2026-12-29T16:45:00Z_
_Verifier: the agent (gsd-verifier)_
