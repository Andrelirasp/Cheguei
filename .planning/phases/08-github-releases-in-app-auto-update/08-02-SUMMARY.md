---
phase: 08-github-releases-in-app-auto-update
plan: 02
subsystem: update-ui
tags: [android, compose, material3, viewmodel, update-dialog, fileprovider]
dependency_graph:
  requires:
    - UpdateRepository
    - ApkInstaller
    - PreferencesDataStore
  provides:
    - UpdateUiState
    - UpdatePhase
    - UpdateUiErrorReason
    - UpdateDialog
    - HomeScreen update icon/badge, non-blocking banner, and ON_RESUME installer launch
  affects:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
tech_stack:
  added: []
  patterns:
    - Reactive UpdateUiState combined into HomeUiState with Job cancellation for download cancel/retry
    - Non-blocking M3 Dark AlertDialog and UpdateAvailableBanner with plain-Text release notes
    - ON_RESUME permission re-check transitioning AwaitingInstallPermission to ReadyToInstall without re-downloading
key_files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ui/update/UpdateDialog.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
decisions:
  - "Render GitHub release notes strictly as plain Compose Text inside UpdateDialog (no WebView or clickable HTML)."
  - "Tapping 'Atualizar' on the non-blocking Home banner opens UpdateDialog and starts downloading immediately with a 'Cancelar' control."
  - "Returning from Android unknown-apps Settings (ON_RESUME) transitions AwaitingInstallPermission directly to ReadyToInstall using the already-verified cached APK."
requirements-completed:
  - UPD-01
  - UPD-02
status: complete
plan_head_before: 8a977909d557c39f171f5d095f3bc51eebe2a121
plan_head_after: df22f90e26cfe28b0e80ca07da70578137707b67
commits: 2
completed: 2026-12-29
---

# Phase 08 Plan 02: Update UI & HomeViewModel Wiring Summary

Wired the GitHub Releases in-app update engine into `HomeUiState`, `HomeViewModel`, `HomeScreen`, and `UpdateDialog` in M3 Dark Mode with silent 24-hour auto-check on launch, discrete top-bar update badge, non-blocking *"Nova versão disponível"* banner, determinate download progress/cancel/retry, and `ON_RESUME` unknown-apps permission handling.

## Tasks Completed

| Task | Name | Commit | Key Files |
| ---- | ---- | ------ | --------- |
| 1 | `HomeUiState` & `HomeViewModel` update state machine + `HomeViewModelTest` updates | `aa31679` | `HomeUiState.kt`, `HomeViewModel.kt`, `HomeViewModelTest.kt` |
| 2 | Portuguese strings, `UpdateDialog`, and `HomeScreen` top-bar icon/badge, banner & `ON_RESUME` installer | `df22f90` | `strings.xml`, `UpdateDialog.kt`, `HomeScreen.kt` |

## Verification

- `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` — **PASSED**
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — **PASSED** (0 errors, full unit test suite green)

## Deviations from Plan

None - plan executed as specified.

## Self-Check: PASSED
