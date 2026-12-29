# Phase 3: Adaptive Background Location Engine - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Deliver the reliable background location monitoring engine: `LocationMonitorService` (`ForegroundService` with `foregroundServiceType="location"`, `START_STICKY`) powered by `FusedLocationProviderClient` (never `GeofencingClient` or `ACCESS_BACKGROUND_LOCATION`), adaptive `PollingPolicy` (>5 km, 1–5 km, <1 km), `TriggerValidator` (stale/accuracy/speed filters + 2 consecutive valid hits), `MonitorStateHolder` updates (`StateFlow<MonitorState>`, including >30s weak-signal detection), persistent monitoring notification with quick stop action, and Just-in-Time runtime permissions + OEM battery optimization guidance.

Lock-screen `AlarmTriggerActivity`, `FullScreenIntent`, `AlarmAudioController` fade-in, and `MockRouteSimulator` belong to Phase 4.

</domain>

<decisions>
## Implementation Decisions

### Permissions & OEM Battery Guidance
- **D-01:** Runtime permissions (`ACCESS_FINE_LOCATION`, and `POST_NOTIFICATIONS` on Android 13+) are requested **Just-in-Time** when the user enables or saves an active alarm, preceded by a brief, calm rationale. If denied, the alarm remains saved as disabled (`isEnabled = false`) without breaking the user's flow.
- **D-02:** Friendly OEM battery optimization guidance (`PowerManager.isIgnoringBatteryOptimizations() == false`) is displayed as a discreet banner/card on Home **only when at least one alarm is active** and the user has not dismissed it (`PreferencesDataStore.batteryPromptDismissed`), with a direct button to open system battery settings.

### Service Lifecycle & Persistent Notification
- **D-03:** Tapping the *"Parar"* quick action on the persistent monitoring notification disables all active alarms in Room (`isEnabled = false`), resets `MonitorStateHolder` to `Idle`, and stops `LocationMonitorService` — preserving Room as the single source of truth without "zombie" active switches on Home.

### Trigger Validation & Phase 3 Trigger Bridge
- **D-04:** `TriggerValidator` applies the same quality filters (fix age `<= 15s` via `elapsedRealtimeNanos`, `accuracy <= 100f` and `<= radiusMeters / 2`, impossible speed rejection) to both `ENTER` and `EXIT` modes, requiring **2 consecutive valid hits** (`distance <= radiusMeters` for `ENTER`, `distance > radiusMeters` for `EXIT`) before confirming a trigger.
- **D-05:** When `TriggerValidator` confirms a trigger in Phase 3 (before Phase 4 adds `AlarmTriggerActivity` + audio), `LocationMonitorService` updates `MonitorStateHolder` to `MonitorState.Triggered` and posts a temporary arrival notification so the full background engine and Home state transitions can be tested end-to-end.

### Agent's Discretion
- Exact notification channel IDs, action button copy (*"Parar monitoramento"*), and system intent fallback (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with fallback to `ACTION_APPLICATION_DETAILS_SETTINGS` if unsupported by OEM).
- Exact >30s weak-signal timer threshold (`WEAK_SIGNAL_THRESHOLD_MS = 30_000L`) and distance-to-edge calculation using `GeoUtils.distanceMeters()`.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Scope & Guardrails
- `.planning/PROJECT.md` — Locked constraints (`FusedLocationProviderClient` inside `ForegroundService`, `StateFlow`, NEVER `GeofencingClient`, NEVER `LocalBroadcastManager`, NEVER `ACCESS_BACKGROUND_LOCATION`)
- `.planning/REQUIREMENTS.md` — Phase 3 requirements (`LOC-01`..`LOC-05`)
- `.agents/skills/cheguei-guardrails/SKILL.md` — Enforced architectural invariants

### Research & Prior Phase Artifacts
- `.planning/research/STACK.md` — Play Services Location `21.4.0`, Coroutines Play Services `1.11.0`
- `.planning/research/ARCHITECTURE.md` — `LocationMonitorService`, `PollingPolicy`, `TriggerValidator`, `MonitorStateHolder`
- `.planning/phases/01-foundation-persistence-reactive-home/01-04-SUMMARY.md` — `MonitorStateHolder`, `AlarmRepository`, `PreferencesDataStore` (`batteryPromptDismissed`)
- `.planning/phases/02-modal-map-editor-geo-math/02-01-SUMMARY.md` — `GeoUtils.distanceMeters`

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `dev.carloslira.cheguei.service.MonitorStateHolder` (`StateFlow<MonitorState>`) is already `@Singleton` and wired into `HomeViewModel`.
- `dev.carloslira.cheguei.domain.model.MonitorState` already models `Idle`, `Monitoring(nearestAlarmId, nearestAlarmLabel, remainingDistanceMeters, activeAlarmsCount, isWeakSignal)`, and `Triggered(alarmId, alarmLabel)`.
- `dev.carloslira.cheguei.data.local.PreferencesDataStore` already has `batteryPromptDismissed` preference keys.
- `dev.carloslira.cheguei.domain.geo.GeoUtils.distanceMeters` is implemented and unit-tested.

</code_context>

<deferred>
## Deferred Ideas

None — discussion stayed within Phase 3 scope.

</deferred>

---
*Phase: 03-adaptive-background-location-engine*
*Context gathered: 2026-12-29*
