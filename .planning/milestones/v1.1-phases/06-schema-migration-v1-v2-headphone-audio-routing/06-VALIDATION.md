---
phase: "6"
slug: "schema-migration-v1-v2-headphone-audio-routing"
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-29"
---

# Phase 6 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` + MockK `1.14.13` + `kotlinx-coroutines-test` `1.11.0` + Turbine `1.2.1` |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` |
| **Estimated runtime** | ~13 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"`
- **After every plan wave:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green (79/79 tests passing)
- **Max feedback latency:** 20 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 06-01-01 | 01 | 1 | AUDIO-01 | T-06-01 | Explicit non-destructive `MIGRATION_1_2` (`NOT NULL DEFAULT 0`, no `fallbackToDestructiveMigration()`) | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.local.ChegueiDatabaseMigrationTest"` | ✅ | ✅ green |
| 06-01-02 | 01 | 1 | AUDIO-01 | T-06-01 | Typed `headphoneOnly: Boolean` default `false` across domain, Room, Repo, Editor VM & Sheet | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest" --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ | ✅ green |
| 06-02-01 | 02 | 2 | AUDIO-02 | T-06-02 | `AlarmAudioController` routes to connected headphones via `setPreferredDevice()`, uses `res/raw/` `MediaPlayer` fallback (never `Ringtone`), or immediately falls back to speaker if no headphones connected | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ | ✅ green |
| 06-02-02 | 02 | 2 | AUDIO-03 | T-06-02 | `AudioDeviceCallback` clears preferred device on disconnect, preserves vibration, ramps from `0.1f` over 3s if near peak, and unregisters on `stop()` | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/dev/carloslira/cheguei/data/local/ChegueiDatabaseMigrationTest.kt` — unit test for `MIGRATION_1_2` (`SupportSQLiteDatabase` mocked via MockK verifying exact SQL statements & versions 1 → 2).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `USAGE_ALARM` + `MediaPlayer.setPreferredDevice(headphone)` strictly suppresses dual speaker output on OEM ROMs (HyperOS/MIUI/One UI) | AUDIO-02 | Physical audio HAL / OEM audio policy routing cannot be emulated on JVM | Connect BT or wired headset, enable *"Tocar só no fone"*, trigger via Debug Simulator, confirm sound plays only in headset; disconnect headset mid-alarm and confirm speaker fallback with smooth ramp. |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 20s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** validated
