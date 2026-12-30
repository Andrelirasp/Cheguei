---
phase: 11
slug: inertial-sensor-tracker-service-integration-tunnel-ux
status: validated
nyquist_compliant: true
wave_0_complete: true
created: 2026-12-30
---

# Phase 11 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 + MockK + kotlinx-coroutines-test + Turbine |
| **Config file** | `app/build.gradle.kts` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.InertialSensorTrackerTest" --tests "dev.carloslira.cheguei.service.MonitoringNotificationHelperTest" --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest" --tests "dev.carloslira.cheguei.ui.debug.MockRouteSimulatorTest"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~15 seconds |

---

## Sampling Rate

- **After every task commit:** Run quick command for the affected test classes
- **After every plan wave:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 20 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 11-01-01 | 01 | 1 | LOC-V2-03, LOC-V2-04 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.InertialSensorTrackerTest" --tests "dev.carloslira.cheguei.service.MonitoringNotificationHelperTest" --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ✅ | ✅ green |
| 11-01-02 | 01 | 1 | LOC-V2-03 | unit | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.*"` | ✅ | ✅ green |
| 11-01-03 | 01 | 1 | LOC-V2-04 | unit | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all Phase 11 test needs; `InertialSensorTrackerTest.kt` is created in Task 1 alongside `InertialSensorTracker.kt`, and `MonitoringNotificationHelperTest.kt`, `HomeViewModelTest.kt`, and `MockRouteSimulatorTest.kt` already exist.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Screen-off pocket sensor batching & WakeLock wake-up in real tunnel | LOC-V2-03 | Physical MEMS hardware and OEM Doze/autosleep cannot be faithfully emulated on JVM | Enable alarm on physical device, lock screen, trigger tunnel simulation or ride subway, verify notification updates to `"Sinal de GPS perdido"` and triggers on arrival |
| DebugSimulatorSheet "Simular túnel (sem GPS)" UI flow | LOC-V2-04 | Compose `ModalBottomSheet` visual interaction | Open Debug GPS chip, tap `"Simular túnel (sem GPS)"`, observe 14s gap -> `"Sinal de GPS perdido"` -> arrival trigger |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 20s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** validated
