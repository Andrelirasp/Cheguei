---
phase: 09-schedulereceiver-hardening
slug: schedulereceiver-hardening
status: draft
nyquist_compliant: true
wave_0_complete: true
created: 2026-12-30
---

# Phase 09 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (`4.13.2`) + MockK (`1.14.13`) + Coroutines Test (`1.11.0`) + Turbine (`1.2.1`) |
| **Config file** | `app/build.gradle.kts` |
| **Quick run command** | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleReceiverTest"` |
| **Full suite command** | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` |
| **Estimated runtime** | ~15 seconds |

---

## Sampling Rate

- **After every task commit:** Run targeted unit test class(es) for the modified components.
- **After every plan wave:** Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks`.
- **Before `/gsd-verify-work`:** Full suite must be green.
- **Max feedback latency:** 20 seconds.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 09-01-01 | 01 | 1 | SCHED-03 | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleReceiverTest"` | ✅ | ⬜ pending |
| 09-01-02 | 01 | 1 | SCHED-04 | unit | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleReceiverTest" --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest" --tests "dev.carloslira.cheguei.ui.trigger.AlarmTriggerViewModelTest"` | ✅ | ⬜ pending |
| 09-01-03 | 01 | 1 | SCHED-03, SCHED-04 | unit | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | ✅ (PreferencesDataStoreTest created in Task 3) | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing JUnit 4 + MockK + Coroutines Test + Turbine infrastructure is already configured in `app/build.gradle.kts`. `PreferencesDataStoreTest.kt` is created in Task 3 using `PreferenceDataStoreFactory.create` and `TemporaryFolder`.

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Android 14+ background FGS block posts tap-to-start notification after reboot inside active window | SCHED-04 | Requires real Android OS `BOOT_COMPLETED` FGS restriction enforcement | Set a scheduled alarm window covering current time, reboot physical Android 14+ device (or trigger `adb shell am broadcast -a android.intent.action.BOOT_COMPLETED`), verify tap-to-start notification appears and tapping starts monitoring |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 20s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
