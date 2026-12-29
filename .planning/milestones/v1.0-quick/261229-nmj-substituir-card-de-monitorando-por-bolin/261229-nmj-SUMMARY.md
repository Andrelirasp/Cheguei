---
phase: quick
plan: 261229-nmj
subsystem: ui
tags: [compose, home, status-dot]
requires: []
provides:
  - "Inline AlarmStatusDot next to each alarm title in HomeScreen"
affects: [ui/home]
tech-stack:
  added: []
  patterns: ["Inline status dot using MaterialTheme.colorScheme semantic tokens (primary/tertiary/error)"]
key-files:
  created: []
  modified:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
  deleted:
    - app/src/main/java/dev/carloslira/cheguei/ui/home/ActiveMonitorCard.kt
key-decisions:
  - "Replaced ActiveMonitorBanner in HomeUiState with isWeakSignal boolean derived from MonitorState.Monitoring"
  - "Used MaterialTheme.colorScheme.primary (pulsing), tertiary (amber/orange), and error (red) for AlarmStatusDot"
status: complete
completed: 2026-12-29
---

# Quick Task 261229-nmj: Substituir card de Monitorando por bolinha de status ao lado do título do alarme

**Substituted `ActiveMonitorCard` on the Home screen with an inline `AlarmStatusDot` next to each alarm's title.**

## What Changed
- Removed `ActiveMonitorCard.kt` and removed the `ActiveMonitorCard` slot from `HomeScreen.kt`.
- Added `AlarmStatusDot` next to `alarm.label` in `AlarmListItem`:
  - Pulsing blue (`MaterialTheme.colorScheme.primary`) when `alarm.isEnabled && !isWeakSignal`.
  - Orange (`MaterialTheme.colorScheme.tertiary`) when `alarm.isEnabled && isWeakSignal`.
  - Red (`MaterialTheme.colorScheme.error`) when `!alarm.isEnabled`.
- Replaced `ActiveMonitorBanner` in `HomeUiState` and `HomeViewModel` with `isWeakSignal: Boolean`.
- Updated `HomeViewModelTest` and verified all 77 unit tests pass (`./gradlew compileDebugKotlin testDebugUnitTest assembleDebug` + `adb install -r`).
