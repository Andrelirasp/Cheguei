# Phase 7: Recurring Commute Schedules - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Automate daily commute protection with recurring weekday and time-window schedules (`SCHED-01`, `SCHED-02`) using the Room v2 columns already added in Phase 6 (`schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`, `armed_by_schedule`). Expose schedule configuration in `AlarmEditorSheet`, show a discrete schedule summary on `HomeScreen` alarm cards, schedule window start/end via `AlarmManager` + `BOOT_COMPLETED`, handle Android 14+ background FGS restrictions with a high-priority tap-to-start notification, and disarm only `armedBySchedule` alarms at window end without overriding manual user stops.

</domain>

<decisions>
## Implementation Decisions

### `AlarmEditorSheet` Schedule UI (`SCHED-01`)
- **D-01:** Add a *"Repetir por horário"* switch (default `false`); when enabled, expand quick presets (*Seg–Sex*, *Fins de semana*), weekday toggle chips (`S T Q Q S S D`), and two time buttons (*Início* / *Fim*, defaulting to `07:00 – 09:00`) opening Material 3 `TimePicker` dialogs.
- **D-02:** Support overnight windows crossing midnight (e.g., `22:00 – 02:00`, meaning start on a selected weekday and end the next morning) and disallow `startMinutes == endMinutes` with a clear inline validation message.
- **D-03:** Require at least one weekday selected when `scheduleEnabled == true`; if saving while **inside** the active schedule window, arm immediately (`isEnabled = true`, `armedBySchedule = true`) and start monitoring; if saving **outside** the window, save with `isEnabled = false`, `armedBySchedule = false` to await the next scheduled start.

### `HomeScreen` Card Visibility (`SCHED-01`)
- **D-04:** Display a concise, discrete schedule summary on the alarm card in `HomeScreen` when `scheduleEnabled == true` (e.g., `"Seg–Sex · 07:00–09:00"` or `"Sáb–Dom · 22:00–02:00"`).

### `AlarmManager`, `BOOT_COMPLETED` & Android 14+ Fallback (`SCHED-02`)
- **D-05:** Schedule window start/end transitions using `AlarmManager.setExactAndAllowWhileIdle()` when `canScheduleExactAlarms()` is true (API 31+), falling back gracefully to `setAndAllowWhileIdle()` if exact alarm permission is unavailable; reschedule active schedules on `BOOT_COMPLETED` (and `TIMEZONE_CHANGED` / `TIME_CHANGED` / `MY_PACKAGE_REPLACED` as needed).
- **D-06:** At scheduled window start: arm the alarm in Room (`isEnabled = true`, `armedBySchedule = true`) and attempt to start `LocationMonitorService`; on Android 14+ if background `location` FGS start throws `SecurityException` / `ForegroundServiceStartNotAllowedException` (because Cheguei omits `ACCESS_BACKGROUND_LOCATION`), keep the alarm armed in Room (`armedBySchedule = true`) and post a high-priority tap-to-start notification (*"Alarme agendado ativo — toque para iniciar GPS"*) that launches `MainActivity` / foreground monitoring on tap.
- **D-07:** When the user manually stops/disables an alarm mid-window (via Home switch or notification Stop action), clear `armedBySchedule = false` alongside `isEnabled = false`. At scheduled window end, disarm **only** alarms where `armedBySchedule == true` (and stop `LocationMonitorService` if no other enabled alarms remain), leaving manually stopped or manually re-armed alarms untouched.

### the agent's Discretion
- Bitmask bit-to-weekday mapping (e.g., `DayOfWeek.MONDAY.value` bit `0` .. `SUNDAY` bit `6`) and pure-Kotlin `ScheduleWindowCalculator` helper design for deterministic unit testing.
- Exact Material 3 `TimePicker` modal wrapper styling matching Cheguei Dark Mode.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

- `.planning/REQUIREMENTS.md` — `SCHED-01`, `SCHED-02`.
- `.planning/ROADMAP.md` — Phase 7 goal and success criteria.
- `.planning/research/SUMMARY.md` — v1.1 research synthesis (`AlarmManager`, `BOOT_COMPLETED`, Android 14+ background FGS restriction without `ACCESS_BACKGROUND_LOCATION`).
- `.agents/skills/cheguei-guardrails/SKILL.md` — Locked Cheguei Android, FGS, and permission constraints (no `ACCESS_BACKGROUND_LOCATION`, no `WorkManager` for real-time polling).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt` & `AlarmEntity.kt` — Already contain `scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule` from Phase 6 `MIGRATION_1_2`.
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` & `AlarmEditorViewModel.kt` — Modal editor where schedule controls and validation integrate.
- `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` & `MonitoringNotificationHelper.kt` — Existing FGS start/stop and notification channel helpers.

### Integration Points
- `AndroidManifest.xml` (`RECEIVE_BOOT_COMPLETED`, `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` check — note: do NOT add `ACCESS_BACKGROUND_LOCATION`), `AlarmRepository` / `AlarmDao`, `HomeScreen` alarm card, `LocationMonitorService` stop action (`armedBySchedule = false`).

</code_context>

<specifics>
## Specific Ideas

- Pure-Kotlin `ScheduleWindowCalculator` (next start/end epoch calculation, overnight window handling, `isInsideWindow(now)`) thoroughly unit-tested in JVM without Android framework dependencies.

</specifics>

<deferred>
## Deferred Ideas

- Per-alarm custom holidays or calendar sync (out of scope for v1.1).

</deferred>

---

*Phase: 07-recurring-commute-schedules*
*Context gathered: 2026-12-29*
