---
phase: 8
slug: github-releases-in-app-auto-update
status: validated
nyquist_compliant: true
wave_0_complete: true
created: 2026-12-29
updated: 2026-12-29
---

# Phase 8 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`) + MockK (`1.14.13`) + Turbine (`1.2.1`) + `kotlinx-coroutines-test` (`1.11.0`) |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.update.*" --tests "dev.carloslira.cheguei.data.update.*"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~15 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :app:compileDebugKotlin` + targeted unit test class
- **After every wave:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full `:app:testDebugUnitTest` suite green (122/122 tests passing)
- **Max feedback latency:** 30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 08-01-01 | 08-01 | 1 | UPD-01, UPD-02 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.domain.update.*"` | ✅ | ✅ green |
| 08-01-02 | 08-01 | 1 | UPD-01, UPD-02 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.update.*"` | ✅ | ✅ green |
| 08-01-03 | 08-01 | 1 | UPD-02 | compile | `./gradlew :app:compileDebugKotlin` | N/A | ✅ green |
| 08-02-01 | 08-02 | 2 | UPD-01, UPD-02 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ✅ | ✅ green |
| 08-02-02 | 08-02 | 2 | UPD-01, UPD-02 | full | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/dev/carloslira/cheguei/domain/update/SemVerTest.kt` — `SemVer.parse` (`v1.1.0`, `1.0.0-debug`, `+meta`) and `isNewer` comparisons (`UPD-01`)
- [x] `app/src/test/java/dev/carloslira/cheguei/domain/update/ChecksumVerifierTest.kt` — `sha256sum` parsing, raw 64-hex parsing, malformed rejection, and `MessageDigest` SHA-256 verification (`UPD-02`)
- [x] `app/src/test/java/dev/carloslira/cheguei/data/update/UpdateRepositoryTest.kt` — 24h cooldown check, silent auto-check errors, manual error surfacing, `cacheDir/updates/` cleanup, determinate progress & delete-on-SHA-failure (`UPD-01`, `UPD-02`)
- [x] `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — auto-check on launch, manual check, dismiss banner, download/cancel/retry, and `ON_RESUME` install permission resumption (`UPD-01`, `UPD-02`)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Android 8+ `ACTION_MANAGE_UNKNOWN_APP_SOURCES` & `FileProvider` `ACTION_VIEW` installer handoff | UPD-02 | Requires Android OS PackageInstaller & Settings UI | Install debug/release build on device, point to a test release or verify Settings intent opens *"Instalar apps desconhecidos"* and `ON_RESUME` launches system installer |
| Non-blocking `HomeScreen` banner & `UpdateDialog` visual check | UPD-01 | Compose UI visual layout & M3 Dark contrast | Tap top-bar update icon on `HomeScreen`, verify compact dialog, version `v1.0.0`, and banner dismissal |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify commands
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** validated (automated JVM suite 122/122 green; physical-device UAT tracked in `08-VERIFICATION.md`)
