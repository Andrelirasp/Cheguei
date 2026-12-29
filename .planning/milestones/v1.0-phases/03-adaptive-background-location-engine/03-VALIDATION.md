---
phase: "03"
slug: adaptive-background-location-engine
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-29"
validated: "2026-12-29"
---

# Phase 3 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` + MockK `1.14.13` + Turbine `1.2.1` + `kotlinx-coroutines-test` `1.11.0` |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.*" --tests "dev.carloslira.cheguei.service.MonitoringNotificationHelperTest"` |
| **Full suite command** | `./gradlew testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~14 seconds (clean rerun) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin` and the targeted unit test class
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 15 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 03-01-01 | 03-01 | 1 | LOC-02 | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.PollingPolicyTest"` | ✅ | ✅ green |
| 03-01-02 | 03-01 | 1 | LOC-03 | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.TriggerValidatorTest"` | ✅ | ✅ green |
| 03-02-01 | 03-02 | 2 | LOC-01, LOC-04 | unit + compile | `./gradlew compileDebugKotlin && ./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.MonitoringNotificationHelperTest"` | ✅ | ✅ green |
| 03-03-01 | 03-03 | 3 | LOC-01, LOC-05 | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest" --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` — covers `LOC-02` tier transitions (>5 km, 1–5 km, <1 km) and hysteresis
- [x] `app/src/test/java/dev/carloslira/cheguei/domain/location/TriggerValidatorTest.kt` — covers `LOC-03` fix age (>15s), accuracy (>100f / >radius/2), impossible speed (>50 m/s), and 2-hit confirmation for `ENTER` & `EXIT`
- [x] `app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt` — covers `LOC-04` channel configuration and notification formatting (note: `LocationServiceControllerTest.kt` and `MonitorStateHolderTest.kt` were removed in `a147a80`; service-controller orchestration and state transitions are covered via `HomeViewModelTest`, `AlarmEditorViewModelTest`, and on-device `03-UAT.md` / `04-UAT.md`)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Persistent notification *"Monitorando • Faltam X km para [Destino]"* & *"Parar monitoramento"* action | LOC-04 | Requires Android `NotificationManager` & `ServiceCompat.startForeground` on device/emulator | Verified on-device in `03-UAT.md` |
| Runtime permission rationale + denial fallback & OEM battery banner | LOC-05 | Requires Android OS permission dialog and `PowerManager.isIgnoringBatteryOptimizations()` | Verified on-device in `03-UAT.md` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 15s
- [x] `nyquist_compliant: true` set in frontmatter
- [x] Full suite verified: `./gradlew testDebugUnitTest --rerun-tasks` (12 suites, 69 tests, 0 failures)

**Approval:** validated (2026-12-29)
