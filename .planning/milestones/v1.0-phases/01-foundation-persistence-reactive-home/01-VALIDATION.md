---
phase: "01"
slug: "foundation-persistence-reactive-home"
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-29"
validated: "2026-12-29"
---

# Phase 01 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (4.13.2) + MockK (1.14.13) + Turbine (1.2.1) + kotlinx-coroutines-test (1.11.0) |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew compileDebugKotlin` |
| **Full suite command** | `./gradlew testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~14 seconds (clean rerun) |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin`
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite (`./gradlew compileDebugKotlin testDebugUnitTest --rerun-tasks`) must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-01 | 01 | 1 | FOUND-01 | T-01-01 | `allowBackup=false`, `MainActivity` only exported component | build | `./gradlew compileDebugKotlin` | ✅ | ✅ green |
| 01-02-01 | 02 | 2 | FOUND-01 | T-01-03 | `ChegueiApp` initializes `MapLibre.getInstance(this)` and Hilt | build | `./gradlew compileDebugKotlin` | ✅ | ✅ green |
| 01-03-01 | 03 | 3 | FOUND-02 | T-01-04 | Room `location_alarms` parameterized DAO queries & `AlarmRepositoryImpl` trims/bounds label & address | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ✅ | ✅ green |
| 01-04-01 | 04 | 4 | FOUND-03 | T-01-06 | `MonitorStateHolder` transitions cleanly via `StateFlow` (covered via `HomeViewModelTest` and `AlarmTriggerViewModelTest` after `a147a80` removed standalone `MonitorStateHolderTest.kt`) | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest" --tests "dev.carloslira.cheguei.ui.trigger.AlarmTriggerViewModelTest"` | ✅ | ✅ green |
| 01-05-01 | 05 | 5 | HOME-01, HOME-02, HOME-03, HOME-04 | T-01-07 | `HomeViewModel` sorts active-first, formats distance cleanly, shows >30s weak signal only | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, and `./gradlew` wrapper
- [x] `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` — unit tests for `FOUND-02`
- [x] `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — unit tests for `FOUND-03`, `HOME-01`, `HOME-02`, `HOME-03`, `HOME-04` (note: standalone `MonitorStateHolderTest.kt` was removed in `a147a80`; `MonitorStateHolder` state transitions are covered in `HomeViewModelTest` and `AlarmTriggerViewModelTest`)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual dark-mode legibility & animated `AlarmStatusDot` pulse smoothness | HOME-01 | Visual rendering / motion aesthetics require device/emulator inspection | Verified in `01-UAT.md`, `03-UAT.md`, `04-UAT.md`, and commit `3c365d6` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 30s
- [x] `nyquist_compliant: true` set in frontmatter
- [x] Full suite verified: `./gradlew testDebugUnitTest --rerun-tasks` (12 suites, 69 tests, 0 failures)

**Approval:** validated (2026-12-29)
