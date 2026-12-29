---
phase: "02"
slug: "modal-map-editor-geo-math"
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-29"
validated: "2026-12-29"
---

# Phase 02 — Validation Strategy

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
- **Max feedback latency:** 25 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 02-01-01 | 01 | 1 | EDIT-03 | — | 64-vertex spherical polygon & Haversine distance accuracy | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.geo.GeoUtilsTest"` | ✅ | ✅ green |
| 02-01-02 | 01 | 1 | EDIT-02 | T-02-01 | Non-blocking 4s timeout `ReverseGeocoder` with offline fallback | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.geo.ReverseGeocoderTest"` | ✅ | ✅ green |
| 02-02-01 | 02 | 2 | EDIT-02, EDIT-03, EDIT-04, EDIT-05 | T-02-02 | `AlarmEditorViewModel` validates label, stepped radius, save (`isEnabled=true`), delete | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ | ✅ green |
| 02-03-01 | 03 | 3 | EDIT-01, EDIT-02, EDIT-03, EDIT-04, EDIT-05 | T-02-03 | `AlarmEditorSheet` + `MapLibre` (`textureMode=true`, `FillLayer`/`LineLayer`, no `CircleLayer`) + `HomeScreen` integration | build & suite | `./gradlew compileDebugKotlin testDebugUnitTest` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/dev/carloslira/cheguei/domain/geo/GeoUtilsTest.kt`
- [x] `app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt`
- [x] `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt`

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| MapLibre tile rendering, pan/zoom without sheet drag conflict, and 60fps polygon slider feel | EDIT-01, EDIT-03 | OpenGL `MapView` (`textureMode=true`) + touch gesture conflict requires live device/emulator verification | Verified in `02-UAT.md` |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 25s
- [x] `nyquist_compliant: true` set in frontmatter
- [x] Full suite verified: `./gradlew testDebugUnitTest --rerun-tasks` (12 suites, 69 tests, 0 failures)

**Approval:** validated (2026-12-29)
