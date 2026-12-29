---
phase: "02"
slug: "modal-map-editor-geo-math"
status: draft
nyquist_compliant: false
wave_0_complete: false
created: "2026-12-29"
---

# Phase 02 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (4.13.2) + MockK (1.14.13) + Turbine (1.2.1) + kotlinx-coroutines-test (1.11.0) |
| **Config file** | `app/build.gradle.kts` |
| **Quick run command** | `./gradlew compileDebugKotlin` |
| **Full suite command** | `./gradlew compileDebugKotlin testDebugUnitTest` |
| **Estimated runtime** | ~20 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin`
- **After every plan wave:** Run `./gradlew testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite (`./gradlew compileDebugKotlin testDebugUnitTest`) must be green
- **Max feedback latency:** 25 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 02-01-01 | 01 | 1 | EDIT-03 | — | 64-vertex spherical polygon & Haversine distance accuracy | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.geo.GeoUtilsTest"` | ❌ W1 | ⬜ pending |
| 02-01-02 | 01 | 1 | EDIT-02 | T-02-01 | Non-blocking 4s timeout `ReverseGeocoder` with offline fallback | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.geo.ReverseGeocoderTest"` | ❌ W1 | ⬜ pending |
| 02-02-01 | 02 | 2 | EDIT-02, EDIT-03, EDIT-04, EDIT-05 | T-02-02 | `AlarmEditorViewModel` validates label, stepped radius, save (`isEnabled=true`), delete | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ❌ W2 | ⬜ pending |
| 02-03-01 | 03 | 3 | EDIT-01, EDIT-02, EDIT-03, EDIT-04, EDIT-05 | T-02-03 | `AlarmEditorSheet` + `MapLibre` (`textureMode=true`, `FillLayer`/`LineLayer`, no `CircleLayer`) + `HomeScreen` integration | build & suite | `./gradlew compileDebugKotlin testDebugUnitTest` | ❌ W3 | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- Existing test infrastructure (`JUnit 4`, `MockK`, `Turbine`, `kotlinx-coroutines-test`) is already configured in `app/build.gradle.kts` from Phase 1.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| MapLibre tile rendering, pan/zoom without sheet drag conflict, and 60fps polygon slider feel | EDIT-01, EDIT-03 | OpenGL `MapView` (`textureMode=true`) + touch gesture conflict requires live device/emulator verification | Open `+` modal on device, pan/zoom map vertically, tap to place pin, drag radius slider `200m`–`5000m`, verify smooth polygon updates and save/delete |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 25s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
