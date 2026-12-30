---
phase: 06-schema-migration-v1-v2-headphone-audio-routing
plan: 02
subsystem: audio-routing
tags: [audio, mediaplayer, audiodevicecallback, headphone-routing, foreground-service]
dependency_graph:
  requires:
    - 06-01 (LocationAlarm.headphoneOnly)
  provides:
    - Bundled res/raw/alarm_harmonic_loop.wav fallback audio asset
    - AlarmAudioController headphone-exclusive USAGE_ALARM routing and disconnect recovery
    - LocationMonitorService headphoneOnly trigger wiring
  affects:
    - Physical device verification of headphone routing and disconnect fallback
tech_stack:
  added: []
  patterns:
    - AudioDeviceMonitor interface seam for deterministic JVM unit testing of AudioDeviceCallback
    - MediaPlayer.setPreferredDevice() (API 28+) with res/raw/ fallback instead of Ringtone
key_files:
  created:
    - app/src/main/res/raw/alarm_harmonic_loop.wav
  modified:
    - app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt
    - app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt
    - app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt
decisions:
  - "Routed USAGE_ALARM MediaPlayer to connected wired/USB/BT A2DP/BLE headphones via setPreferredDevice() and skipped Ringtone fallback when headphoneOnly=true, falling back to bundled res/raw/alarm_harmonic_loop.wav (D-04, D-06)."
  - "When headphoneOnly=true and no headphones are connected at trigger time, immediately fall back to speaker with 6s fade-in and vibration (D-05)."
  - "On AudioDeviceCallback disconnect mid-alarm, clear preferredDevice to speaker, preserve vibration, and ramp from 0.1f over 3000ms if currentVolume >= 0.7f or gradualVolume == false (D-07)."
requirements-completed:
  - AUDIO-02
  - AUDIO-03
metrics:
  duration: "~2m"
  completed_date: "2026-12-29"
status: complete
commits: 2
plan_head_before: a9e2963b7d2cbb3f56d385ef30540d0d3d55b38e
plan_head_after: 7cc4efe257ed12984db0ade35b5bbb6e0d9d38c3
actuals:
  tasks: 2
  commits: 2
---

# Phase 6 Plan 02: Headphone-Exclusive Audio Routing & Disconnect Recovery Summary

Headphone-exclusive `USAGE_ALARM` routing via `MediaPlayer.setPreferredDevice()` (`AUDIO-02`), bundled `res/raw/alarm_harmonic_loop.wav` fallback, and `AudioDeviceCallback` speaker disconnect recovery with 3s volume ramp (`AUDIO-03`), wired into `LocationMonitorService`.

## Tasks Completed

1. **Task 1 — Generate bundled `res/raw/alarm_harmonic_loop.wav` audio asset** (`93bc3e1`)
   - Generated 16-bit signed PCM mono WAV at 22050 Hz, 2.0s duration (44100 samples, 87 KB) with smooth raised-sine pulses starting and ending at zero amplitude for click-free looping.
   - Verified resource compilation via `test -s app/src/main/res/raw/alarm_harmonic_loop.wav && ./gradlew :app:compileDebugKotlin`.

2. **Task 2 — Implement headphone routing, `res/raw` fallback, `AudioDeviceCallback` disconnect recovery, and `LocationMonitorService` wiring** (`7cc4efe`)
   - Added `AudioDeviceMonitor` interface and `AndroidAudioDeviceMonitor` in `AlarmAudioController.kt` detecting `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_BLUETOOTH_A2DP`, `TYPE_USB_HEADSET`, and `TYPE_BLE_HEADSET` (API 31+).
   - Updated `AudioPlayer` and `AndroidAudioPlayer` to accept `preferredDeviceId` and `allowRingtoneFallback`, calling `setPreferredDevice()` on `MediaPlayer` (API 28+), skipping `Ringtone` when `headphoneOnly == true`, and falling back to `R.raw.alarm_harmonic_loop` via `openRawResourceFd()`.
   - Implemented `AudioDeviceCallback` disconnect handling in `AlarmAudioController`: clears preferred device to speaker, preserves vibration, and ramps from `0.1f` to `1.0f` over `3000ms` (15 steps) when `currentVolume >= 0.7f` or `!gradualVolume`, while preserving ongoing 6s fade-in if disconnected early (`< 0.7f`). Unregisters callback in `stop()`.
   - Wired `headphoneOnly = firstTriggered.headphoneOnly` in `LocationMonitorService.kt`.
   - Added 5 unit tests in `AlarmAudioControllerTest.kt` (all 9 tests in `AlarmAudioControllerTest` passing).

## Verification

- `test -s app/src/main/res/raw/alarm_harmonic_loop.wav && ./gradlew :app:compileDebugKotlin` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — PASSED (9/9 tests in `AlarmAudioControllerTest`, 0 skipped, 0 failures)
- Human verification pending (end-of-phase): physical device test with BT/wired headphones connected and mid-alarm disconnect.

## Deviations from Plan

None - plan executed as written.

## Self-Check: PASSED
