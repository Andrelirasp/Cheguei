---
phase: "7"
slug: "recurring-commute-schedules"
status: validated
nyquist_compliant: true
wave_0_complete: true
created: "2026-12-29"
---

# Phase 7 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit `4.13.2` + MockK `1.14.13` + `kotlinx-coroutines-test` `1.11.0` + Turbine `1.2.1` |
| **Config file** | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| **Quick run command** | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.*"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~13 seconds |

---

## Sampling Rate

- **After every task commit:** Run `./gradlew compileDebugKotlin` + targeted `--tests` for modified component
- **After every plan wave:** Run `./gradlew compileDebugKotlin testDebugUnitTest`
- **Before `/gsd-verify-work`:** Full suite must be green
- **Max feedback latency:** 20 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 07-01-01 | 01 | 1 | SCHED-01 | T-07-01 | Validates `scheduleStartMinutes/EndMinutes in 0..1439`, `start != end`, `daysMask != 0` when enabled | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.*"` | ✅ | ✅ green |
| 07-01-02 | 01 | 1 | SCHED-02 | T-07-02 | `armBySchedule` / `disarmIfArmedBySchedule` atomic DAO/repo updates; manual `setEnabled` / `disableAll` clears `armedBySchedule` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ✅ | ✅ green |
| 07-02-01 | 02 | 2 | SCHED-01 | T-07-01 | `AlarmEditorViewModel` schedule validation + immediate/deferred arming; `HomeScreen` summary | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ | ✅ green |
| 07-02-02 | 02 | 2 | SCHED-02 | T-07-03 | `ScheduleAlarmManager` exact/inexact fallback, `ScheduleReceiver` (`exported="false"`, `FLAG_IMMUTABLE`), `BOOT_COMPLETED`, Android 14+ FGS fallback notification | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleAlarmManagerTest"` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [x] `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt` — covers `SCHED-01`, `SCHED-02` overnight & DST window math (6/6 passed)
- [x] `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatterTest.kt` — covers `SCHED-01` `HomeScreen` summary formatting (2/2 passed)
- [x] `app/src/test/java/dev/carloslira/cheguei/service/ScheduleAlarmManagerTest.kt` — covers `SCHED-02` `AlarmManager` exact/inexact scheduling & background FGS fallback (4/4 passed)

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| `AlarmManager` triggers window start/end on real device & Android 14+ tap-to-start notification when background FGS is blocked | SCHED-02 | Real OS `AlarmManager` wakeup + OEM background FGS restriction cannot be reproduced on JVM | Schedule an alarm 2 min ahead, background/lock device, confirm notification/monitoring triggers at start and auto-disarms at end (and stays disarmed if manually stopped mid-window). |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 20s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** validated (98/98 unit tests passing; real-device `AlarmManager`/Android 14+ FGS check tracked in Manual-Only Verifications)
