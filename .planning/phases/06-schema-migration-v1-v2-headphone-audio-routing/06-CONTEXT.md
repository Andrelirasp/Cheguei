# Phase 6: Schema Migration v1→v2 & Headphone Audio Routing - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Preserve existing v1.0 alarms across a non-destructive Room schema `v1 -> v2` migration (`MIGRATION_1_2`, adding both `AUDIO-01` and `SCHED-01` columns so only one migration is needed in `v1.1`), expose the *"Tocar só no fone"* toggle per alarm in `AlarmEditorSheet`, and route `USAGE_ALARM` audio exclusively to connected headphones (Bluetooth A2DP/BLE or wired/USB) with automatic speaker fallback on disconnect or when no headphones are connected, backed by a bundled `res/raw/` tone fallback.

</domain>

<decisions>
## Implementation Decisions

### Room Schema Migration v1→v2 (`MIGRATION_1_2`)
- **D-01:** Combine `AUDIO-01` (`headphoneOnly`) and `SCHED-01` (`scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule`) into a single non-destructive `MIGRATION_1_2` in Room `@Database(version = 2, exportSchema = true)` so v1.0 alarms survive upgrades intact. — **Reversibility:** one-way — changing column names or types after v2 ships requires another Room migration (`MIGRATION_2_3`) and updated schema JSON (`schemas/2.json`).
- **D-02:** All migrated v1.0 alarms and newly created alarms default `headphoneOnly` to `false` (and schedule fields to disabled/0).

### `AlarmEditorSheet` Toggle (`AUDIO-01`)
- **D-03:** Add a toggle *"Tocar só no fone"* with short helper subtitle *"Se o fone desconectar, toca no alto-falante"* inside `AlarmEditorSheet` (never blocking alarm save when no headphones are currently connected).

### Headphone Routing & No-Headphone Behavior (`AUDIO-02`)
- **D-04:** When `headphoneOnly == true` and headphones (Bluetooth A2DP/BLE or wired/USB) are connected at trigger time, route `MediaPlayer` (`AudioAttributes.USAGE_ALARM`) to the connected headphone `AudioDeviceInfo` via `setPreferredDevice()`.
- **D-05:** When `headphoneOnly == true` and NO headphones are connected at trigger time, immediately fall back to the device speaker with the standard 6-second fade-in + vibration (zero silent delay so users never miss their stop).
- **D-06:** Because `android.media.Ringtone` does not implement `setPreferredDevice()`, when `headphoneOnly == true` and system alarm URIs fail in `MediaPlayer` (e.g., HyperOS/MIUI `SecurityException`), fall back to a bundled `res/raw/` clean, soft harmonic pulse loop played through `MediaPlayer` (not `Ringtone`).

### Disconnect Fallback (`AUDIO-03`)
- **D-07:** Register an `AudioDeviceCallback` during active `headphoneOnly` playback; if the routed headphone disconnects mid-alarm, switch to `setPreferredDevice(null)` (device speaker), preserving vibration and continuing the fade-in (or briefly ramping from `0.1f` over ~3s if volume was already near peak, avoiding a startling blast in public transit). Unregister the callback on `stop()`.

### the agent's Discretion
- Exact `res/raw/` filename and synthesized/royalty-free soft harmonic alarm audio asset generation/bundling.
- Exact UI placement of the *"Tocar só no fone"* switch relative to existing `gradualVolume` / `vibrationEnabled` toggles in `AlarmEditorSheet`.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

- `.planning/REQUIREMENTS.md` — `AUDIO-01`, `AUDIO-02`, `AUDIO-03`, and `SCHED-01` schema sharing note.
- `.planning/ROADMAP.md` — Phase 6 goal and success criteria.
- `.planning/research/SUMMARY.md` — v1.1 research synthesis (Room `MIGRATION_1_2` and `Ringtone`/`setPreferredDevice()` constraints).
- `.agents/skills/cheguei-guardrails/SKILL.md` — Locked Cheguei Android, Audio, and AGP 9.1.1 constraints.
- `.agents/skills/room-migration/SKILL.md` — Non-destructive Room migration workflow (`v1 -> v2`).

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` — Existing `AudioPlayer` / `AudioPlayerFactory` / `VibratorDriver` abstractions + 6-second fade-in coroutine (`0.1f -> 1.0f`).
- `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt` & `ChegueiDatabase.kt` — Current Room v1 schema (`location_alarms`, `exportSchema = true`).
- `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` — Existing modal editor with `gradualVolume` / `vibrationEnabled` switches.
- `app/src/main/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerActivity.kt` — Reads trigger extras from `MonitoringNotificationHelper` and starts audio/vibration via `AlarmTriggerViewModel` / `AlarmAudioController`.

### Integration Points
- `LocationAlarm` domain model, `AlarmEntity` mapper, `AlarmRepository`, `AlarmEditorViewModel`, `MonitoringNotificationHelper` intent extras (or alarm lookup by `alarmId` in `AlarmTriggerViewModel`), and `DatabaseModule` (`addMigrations(MIGRATION_1_2)`).

</code_context>

<specifics>
## Specific Ideas

- Keep the `AlarmEditorSheet` subtitle concise and self-explanatory (*"Se o fone desconectar, toca no alto-falante"*).
- Ensure unit tests cover `MIGRATION_1_2`, `headphoneOnly` routing selection, no-headphone immediate speaker fallback, `res/raw/` fallback path, and `AudioDeviceCallback` disconnect fallback.

</specifics>

<deferred>
## Deferred Ideas

- `SCHED-01` / `SCHED-02` UI and `AlarmManager` scheduling logic (Phase 7 — only the Room columns are added in Phase 6's `MIGRATION_1_2`).

</deferred>

---

*Phase: 06-schema-migration-v1-v2-headphone-audio-routing*
*Context gathered: 2026-12-29*
