---
phase: "01"
slug: "foundation-persistence-reactive-home"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-29"
---

# Phase 01 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (4.13.2) + MockK (1.14.13) + Turbine (1.2.1) + kotlinx-coroutines-test (1.11.0) + Compose UI Test |
| **Config file** | `app/build.gradle.kts` (Wave 1 installs) |
| **Quick run command** | `./gradlew compileDebugKotlin` |
| **Full suite command** | `./gradlew compileDebugKotlin testDebugUnitTest` |
| **Estimated runtime** | ~25 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin`
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite (`./gradlew compileDebugKotlin testDebugUnitTest`) must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-01 | 01 | 1 | FOUND-01 | T-01-01 | `allowBackup=false`, `MainActivity` only exported component | build | `./gradlew --version` / `./gradlew tasks --group="build"` | ❌ W1 | ⬜ pending |
| 01-02-01 | 02 | 2 | FOUND-01 | T-01-03 | `ChegueiApp` initializes `MapLibre.getInstance(this)` and Hilt | build | `./gradlew compileDebugKotlin` / `./gradlew assembleDebug` | ❌ W2 | ⬜ pending |
| 01-03-01 | 03 | 3 | FOUND-02 | T-01-04 | Room `location_alarms` parameterized DAO queries | build | `./gradlew compileDebugKotlin` | ❌ W3 | ⬜ pending |
| 01-04-01 | 04 | 4 | FOUND-02 | T-01-05 | `AlarmRepositoryImpl` trims/bounds label & address | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ❌ W4 | ⬜ pending |
| 01-04-02 | 04 | 4 | FOUND-03 | T-01-06 | `MonitorStateHolder` transitions cleanly via `StateFlow` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.MonitorStateHolderTest"` | ❌ W4 | ⬜ pending |
| 01-05-01 | 05 | 5 | HOME-01, HOME-02, HOME-03, HOME-04 | T-01-07 | `HomeViewModel` sorts active-first, formats distance cleanly, shows >30s weak signal only | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ W5 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, and `./gradlew` wrapper (scaffolded in Plan 01 Wave 1)
- [ ] `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` — unit tests for `FOUND-02`
- [ ] `app/src/test/java/dev/carloslira/cheguei/service/MonitorStateHolderTest.kt` — unit tests for `FOUND-03`
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — unit tests for `HOME-01`, `HOME-02`, `HOME-03`, `HOME-04`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual dark-mode legibility & animated radar pulse smoothness | HOME-01 | Visual rendering / motion aesthetics require device/emulator inspection | Launch app on emulator/device, toggle an alarm active, verify deep dark M3 palette and smooth radar pulse without telemetry clutter |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
---
phase: "01"
slug: "foundation-persistence-reactive-home"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-29"
---

# Phase 01 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (4.13.2) + MockK (1.14.13) + Turbine (1.2.1) + kotlinx-coroutines-test (1.11.0) + Compose UI Test |
| **Config file** | `app/build.gradle.kts` (Wave 1 installs) |
| **Quick run command** | `./gradlew compileDebugKotlin` |
| **Full suite command** | `./gradlew compileDebugKotlin testDebugUnitTest` |
| **Estimated runtime** | ~25 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin`
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite (`./gradlew compileDebugKotlin testDebugUnitTest`) must be green
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 01-01-01 | 01 | 1 | FOUND-01 | T-01-01 | `allowBackup=false`, `MainActivity` only exported component | build | `./gradlew compileDebugKotlin` | ❌ W1 | ⬜ pending |
| 01-02-01 | 02 | 2 | FOUND-02 | T-01-02 | Room `location_alarms` trims/bounds label & address | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ❌ W2 | ⬜ pending |
| 01-02-02 | 02 | 2 | FOUND-03 | — | `MonitorStateHolder` transitions cleanly via `StateFlow` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.MonitorStateHolderTest"` | ❌ W2 | ⬜ pending |
| 01-03-01 | 03 | 3 | HOME-01, HOME-02, HOME-03, HOME-04 | — | `HomeViewModel` sorts active-first, formats distance cleanly, shows >30s weak signal only | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ❌ W3 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, and `./gradlew` wrapper (scaffolded in Plan 01 Wave 1)
- [ ] `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` — unit tests for `FOUND-02`
- [ ] `app/src/test/java/dev/carloslira/cheguei/service/MonitorStateHolderTest.kt` — unit tests for `FOUND-03`
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — unit tests for `HOME-01`, `HOME-02`, `HOME-03`, `HOME-04`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Visual dark-mode legibility & animated radar pulse smoothness | HOME-01 | Visual rendering / motion aesthetics require device/emulator inspection | Launch app on emulator/device, toggle an alarm active, verify deep dark M3 palette and smooth radar pulse without telemetry clutter |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending

