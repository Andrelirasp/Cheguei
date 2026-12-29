---
phase: 3
slug: adaptive-background-location-engine
status: draft
nyquist_compliant: true
wave_0_complete: false
created: 2026-12-29
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` + MockK `1.14.13` + Turbine `1.2.1` + `kotlinx-coroutines-test` `1.11.0` |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.*" --tests "dev.carloslira.cheguei.service.*"` |
| **Full suite command** | `./gradlew testDebugUnitTest` |
| **Estimated runtime** | ~1–3 seconds (warm daemon) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin` and the targeted unit test class
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 5 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 03-01-01 | 03-01 | 1 | LOC-02 | unit | `./gradlew testDebugUnitTest --tests "*PollingPolicyTest"` | ❌ W0 | ⬜ pending |
| 03-01-02 | 03-01 | 1 | LOC-03 | unit | `./gradlew testDebugUnitTest --tests "*TriggerValidatorTest"` | ❌ W0 | ⬜ pending |
| 03-02-01 | 03-02 | 2 | LOC-01, LOC-04 | unit + compile | `./gradlew compileDebugKotlin && ./gradlew testDebugUnitTest --tests "*MonitorStateHolderTest"` | ✅ | ⬜ pending |
| 03-03-01 | 03-03 | 3 | LOC-01, LOC-05 | unit | `./gradlew testDebugUnitTest --tests "*HomeViewModelTest" --tests "*AlarmEditorViewModelTest"` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` — covers `LOC-02` tier transitions (>5 km, 1–5 km, <1 km) and hysteresis
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt` — covers `LOC-03` fix age (>15s), accuracy (>100f / >radius/2), impossible speed (>50 m/s), and 2-hit confirmation for `ENTER` & `EXIT`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Persistent notification *"Monitorando • Faltam X km para [Destino]"* & *"Parar monitoramento"* action | LOC-04 | Requires Android `NotificationManager` & `ServiceCompat.startForeground` on device/emulator | Enable an alarm, verify persistent notification appears, tap *"Parar monitoramento"*, verify alarm switch turns off on Home and notification disappears |
| Runtime permission rationale + denial fallback & OEM battery banner | LOC-05 | Requires Android OS permission dialog and `PowerManager.isIgnoringBatteryOptimizations()` | Deny `ACCESS_FINE_LOCATION` on toggle/save and verify alarm saves with `isEnabled = false`; grant permission and verify battery banner appears when optimization is active |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 5s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** ready for planning
