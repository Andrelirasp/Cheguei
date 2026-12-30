---
phase: 10-pure-kotlin-dead-reckoning-engine-triggervalidator-safety
slug: pure-kotlin-dead-reckoning-engine-triggervalidator-safety
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-12-30
---

# Phase 10 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`) + MockK (`1.14.13`) + Coroutines Test (`1.11.0`) + Turbine (`1.2.1`) |
| **Config file** | `app/build.gradle.kts` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.DeadReckoningEstimatorTest" --tests "dev.carloslira.cheguei.domain.location.TriggerValidatorTest"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~15 seconds |

---

## Sampling Rate

- **After every task commit:** Run targeted unit test class(es) for the modified domain components.
- **After every plan wave:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`.
- **Before `/gsd-verify-work`:** Full suite must be green.
- **Max feedback latency:** 20 seconds.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 10-01-01 | 01 | 1 | LOC-V2-01, LOC-V2-02 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.location.DeadReckoningEstimatorTest"` | ❌ W0 (created in Task 1) | ⬜ pending |
| 10-01-02 | 01 | 1 | LOC-V2-01 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.geo.GeoUtilsTest" --tests "dev.carloslira.cheguei.domain.location.DeadReckoningEstimatorTest"` | ✅ | ⬜ pending |
| 10-01-03 | 01 | 1 | LOC-V2-01, LOC-V2-02 | unit | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing JUnit 4 + MockK + Coroutines Test + Turbine infrastructure is already configured in `app/build.gradle.kts`. `DeadReckoningEstimatorTest.kt` is created in Task 1 alongside `DeadReckoningEstimator.kt`.

---

## Manual-Only Verifications

All Phase 10 behaviors (`GeoUtils`, `DeadReckoningEstimator`, and `TriggerValidator`) are pure-Kotlin domain logic with injectable monotonic time, fully deterministic on the JVM. No manual-only verifications are required for Phase 10.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 20s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** draft
