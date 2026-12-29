---
phase: 4
slug: lock-screen-trigger-audio-debug-simulator
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-12-29
---

# Phase 4 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`), MockK (`1.14.13`), Turbine (`1.2.1`), `kotlinx-coroutines-test` (`1.11.0`) |
| **Config file** | `app/build.gradle.kts` (`testOptions { unitTests.isIncludeAndroidResources = false }`) |
| **Quick run command** | `./gradlew compileDebugKotlin && ./gradlew testDebugUnitTest` |
| **Full suite command** | `./gradlew testDebugUnitTest` |
| **Estimated runtime** | ~5 seconds (incremental) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin && ./gradlew testDebugUnitTest`
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green + manual lock-screen/audio E2E verified via `MockRouteSimulator`
- **Max feedback latency:** 15 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 04-01-01 | 04-01 | 1 | TRIG-03 | — | `AlarmAudioController` plays `USAGE_ALARM` with 6s fade-in `0.1f -> 1.0f` and stops cleanly | unit | `./gradlew testDebugUnitTest --tests "*.AlarmAudioControllerTest"` | ❌ W0 | ⬜ pending |
| 04-01-02 | 04-01 | 1 | TRIG-01 | V4 | Silent `IMPORTANCE_HIGH` channel (`setSound(null, null)`), `setFullScreenIntent`, Android 14+ `canUseFullScreenIntent` check | unit | `./gradlew testDebugUnitTest --tests "*.MonitoringNotificationHelperTest" --tests "*.HomeViewModelTest"` | ✅ extend | ⬜ pending |
| 04-02-01 | 04-02 | 2 | TRIG-02 | — | `SlideToDismiss` requires `>= 85%` track completion and resets below threshold | unit | `./gradlew testDebugUnitTest --tests "*.SlideToDismissTest"` | ❌ W0 | ⬜ pending |
| 04-02-02 | 04-02 | 2 | TRIG-04 | V4 | `AlarmTriggerViewModel.dismissAlarm()` stops audio/vibration, cancels notification, disables alarm in Room, stops service when idle | unit | `./gradlew testDebugUnitTest --tests "*.AlarmTriggerViewModelTest"` | ❌ W0 | ⬜ pending |
| 04-03-01 | 04-03 | 3 | TRIG-05 | V5 | `MockRouteSimulator` generates stepped approach (`2 km -> 800 m -> inside radius` with 2 valid hits) gated by `BuildConfig.DEBUG` | unit | `./gradlew testDebugUnitTest --tests "*.MockRouteSimulatorTest"` | ❌ W0 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` — covers `TRIG-03` fade-in curve & stop cleanup
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt` — covers `TRIG-02` `>= 85%` threshold logic
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt` — covers `TRIG-04` dismissal orchestration
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt` — covers `TRIG-05` stepped approach coordinates

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Lock-screen `FullScreenIntent` wake (`setShowWhenLocked`, `setTurnScreenOn`, `FLAG_KEEP_SCREEN_ON`) | TRIG-01 | Requires real WindowManager & Keyguard on device/emulator | Enable alarm, run `MockRouteSimulator` stepped approach, lock device screen before final hits; verify `AlarmTriggerActivity` wakes screen over lock screen |
| `USAGE_ALARM` bypasses Silent/DND + `VibratorManager` waveform | TRIG-03 | Audio hardware & DND policy cannot be asserted in `isIncludeAndroidResources = false` JVM tests | Set device to Silent + Do Not Disturb, trigger alarm via `MockRouteSimulator`, verify gradual 6s volume ramp and rhythmic vibration |
| `BackHandler` lock & `SlideToDismiss` >= 85% gesture | TRIG-02, TRIG-04 | Requires Compose touch & system back gesture interaction | On `AlarmTriggerActivity`, press Back (verify blocked), drag slider < 85% (verify snap back), drag >= 85% (verify immediate stop, Room disabled, service stopped) |
| Release build excludes debug simulator chip | TRIG-05 | Requires `assembleRelease` or `BuildConfig.DEBUG == false` check | Verify Home top bar debug chip is wrapped in `if (BuildConfig.DEBUG)` and absent in release build |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 15s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
