# Phase 6: Schema Migration v1→v2 & Headphone Audio Routing - Research

**Researched:** 2026-12-29
**Domain:** Android Room Schema Migration (`v1 → v2`), `AudioManager` / `AudioDeviceCallback` / `MediaPlayer.setPreferredDevice()` Headphone Routing, Jetpack Compose M3 `AlarmEditorSheet`
**Confidence:** MEDIUM (Room migration & existing codebase HIGH; Android OEM `USAGE_ALARM` + `setPreferredDevice()` dual-output behavior requires physical device confirmation)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- **D-01:** Combine `AUDIO-01` (`headphoneOnly`) and `SCHED-01` (`scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule`) into a single non-destructive `MIGRATION_1_2` in Room `@Database(version = 2, exportSchema = true)` so v1.0 alarms survive upgrades intact. — **Reversibility:** one-way — changing column names or types after v2 ships requires another Room migration (`MIGRATION_2_3`) and updated schema JSON (`schemas/2.json`).
- **D-02:** All migrated v1.0 alarms and newly created alarms default `headphoneOnly` to `false` (and schedule fields to disabled/0).
- **D-03:** Add a toggle *"Tocar só no fone"* with short helper subtitle *"Se o fone desconectar, toca no alto-falante"* inside `AlarmEditorSheet` (never blocking alarm save when no headphones are currently connected).
- **D-04:** When `headphoneOnly == true` and headphones (Bluetooth A2DP/BLE or wired/USB) are connected at trigger time, route `MediaPlayer` (`AudioAttributes.USAGE_ALARM`) to the connected headphone `AudioDeviceInfo` via `setPreferredDevice()`.
- **D-05:** When `headphoneOnly == true` and NO headphones are connected at trigger time, immediately fall back to the device speaker with the standard 6-second fade-in + vibration (zero silent delay so users never miss their stop).
- **D-06:** Because `android.media.Ringtone` does not implement `setPreferredDevice()`, when `headphoneOnly == true` and system alarm URIs fail in `MediaPlayer` (e.g., HyperOS/MIUI `SecurityException`), fall back to a bundled `res/raw/` clean, soft harmonic pulse loop played through `MediaPlayer` (not `Ringtone`).
- **D-07:** Register an `AudioDeviceCallback` during active `headphoneOnly` playback; if the routed headphone disconnects mid-alarm, switch to `setPreferredDevice(null)` (device speaker), preserving vibration and continuing the fade-in (or briefly ramping from `0.1f` over ~3s if volume was already near peak, avoiding a startling blast in public transit). Unregister the callback on `stop()`.

### the agent's Discretion
- Exact `res/raw/` filename and synthesized/royalty-free soft harmonic alarm audio asset generation/bundling.
- Exact UI placement of the *"Tocar só no fone"* switch relative to existing `gradualVolume` / `vibrationEnabled` toggles in `AlarmEditorSheet`.

### Deferred Ideas (OUT OF SCOPE)
- `SCHED-01` / `SCHED-02` UI and `AlarmManager` scheduling logic (Phase 7 — only the Room columns are added in Phase 6's `MIGRATION_1_2`).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| AUDIO-01 | User can toggle *"Tocar só no fone"* per alarm (`headphoneOnly: Boolean` in `LocationAlarm` / Room v2 and `AlarmEditorSheet`). | `LocationAlarm` + `AlarmEntity` (`headphone_only INTEGER NOT NULL DEFAULT 0` via `MIGRATION_1_2`), `AlarmRepositoryImpl` mapper, `AlarmEditorUiState` + `AlarmEditorViewModel.onHeadphoneOnlyChanged()`, and `EditorSwitchRow` with subtitle in `AlarmEditorSheet`. |
| AUDIO-02 | `AlarmAudioController` routes `USAGE_ALARM` playback to connected headphones (Bluetooth A2DP/BLE or wired/USB) via `AudioManager.getDevices()` + `MediaPlayer.setPreferredDevice()`, using a bundled `res/raw/` audio asset fallback if system alarm URIs fail. | `AudioOutputMonitor` / `AudioPlayer` abstractions in `AlarmAudioController`, `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` filtering `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_BLUETOOTH_A2DP`, `TYPE_USB_HEADSET`, `TYPE_BLE_HEADSET` (API 31+), `MediaPlayer.setPreferredDevice()` (API 28+), and bundled `res/raw/alarm_harmonic_loop.wav` via `openRawResourceFd` when `headphoneOnly == true` and system URIs fail. |
| AUDIO-03 | If headphones disconnect during active playback, `AudioDeviceCallback` automatically falls back to speaker (`setPreferredDevice(null)`) while preserving gradual fade-in and vibration. | `AudioManager.registerAudioDeviceCallback()` on `headphoneOnly` session start, `onAudioDevicesRemoved()` matching routed device ID, calling `setPreferredDevice(null)` and triggering a smooth 3s ramp from `0.1f` if fade-in was near/at peak, plus `unregisterAudioDeviceCallback()` in `stop()`. |
</phase_requirements>

## Project Constraints (from GEMINI.md)

- **Toolchain (AGP `9.1.1`):** Built-in Kotlin `2.2.10` + KSP `2.3.16`; do NOT apply `org.jetbrains.kotlin.android` or `kapt` `[VERIFIED: app/build.gradle.kts:3-8]`.
- **Zero New Dependencies:** Milestone v1.1 uses Android SDK APIs and existing AndroidX libraries only `[VERIFIED: .planning/STATE.md:62]`.
- **Room Non-Destructive Migration (`.agents/skills/room-migration/SKILL.md`):**
  - Never use `fallbackToDestructiveMigration()`.
  - Bump `@Database(version = 2, exportSchema = true)` in `ChegueiDatabase`.
  - Write explicit `MIGRATION_1_2` using `ALTER TABLE location_alarms ADD COLUMN ... NOT NULL DEFAULT ...` for `headphoneOnly` + all 5 `SCHED-01` columns.
  - Register `.addMigrations(MIGRATION_1_2)` in `DatabaseModule` `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt:20-28]`.
  - Confirm KSP exports `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json`.
- **Audio & Notification Guardrails (`.agents/skills/cheguei-guardrails/SKILL.md`):**
  - `NotificationChannel` keeps `setSound(null, null)` (`MonitoringNotificationHelper` already enforces this `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt:50]`).
  - `AlarmAudioController` uses `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION` + `AUDIOFOCUS_GAIN_TRANSIENT` with 6-second fade-in (`0.1f -> 1.0f`) and `VibratorManager` waveform `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt:125-136,279-315]`.
- **Verification Gate (`GEMINI.md` / Global Rules):** After editing `.kt` files, run `./gradlew compileDebugKotlin` and `./gradlew testDebugUnitTest`.

## Summary

Phase 6 introduces two tightly coupled foundations for v1.1: (1) a single non-destructive Room `v1 → v2` migration (`MIGRATION_1_2`) that preserves all existing v1.0 alarms while adding `headphoneOnly` (`AUDIO-01`) and the five `SCHED-01` columns (`scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule`) so Phase 7 needs no schema bump; and (2) headphone-exclusive `USAGE_ALARM` routing (`AUDIO-02`) with automatic `AudioDeviceCallback` speaker fallback (`AUDIO-03`).

In the existing codebase, `AlarmEntity` uses snake_case `@ColumnInfo(name = "...")` annotations for multi-word columns (`radius_meters`, `trigger_mode`, `is_enabled`, `gradual_volume`, `vibration_enabled`, `created_at`) `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt:14-27]`. Therefore, the new v2 columns in `AlarmEntity` and `MIGRATION_1_2` should follow the exact same snake_case convention (`headphone_only`, `schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`, `armed_by_schedule`) so the Room schema stays uniform. All new properties on `LocationAlarm` and `AlarmEntity` must carry Kotlin default values (`false` / `0`) so existing unit tests and v1.0 rows remain compatible without constructor churn.

On the audio side, `AlarmAudioController` already isolates Android APIs behind `AudioPlayer`, `AudioPlayerFactory`, and `VibratorDriver` `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt:45-58]`. Extending `AudioPlayer` with device routing (`setPreferredHeadphone()` / `clearPreferredDevice()`) and injecting an `AudioDeviceMonitor` abstraction lets us keep the existing `Dispatchers.Main.immediate` + `StandardTestDispatcher` unit-test architecture intact while covering headphone selection, immediate speaker fallback when no headphone is connected, `res/raw/` asset fallback (bypassing `Ringtone`, which lacks `AudioRouting.setPreferredDevice()`), and `AudioDeviceCallback` disconnect recovery with a gentle 3-second ramp when volume is already near peak.

**Primary recommendation:** Implement `MIGRATION_1_2` with snake_case SQL columns matching `@ColumnInfo` names in `AlarmEntity`, extend `AlarmAudioController` with `AudioDeviceMonitor` + `res/raw/alarm_harmonic_loop.wav` (16-bit PCM WAV), and expose *"Tocar só no fone"* in `AlarmEditorSheet` right below `vibrationEnabled`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| `LocationAlarm` v2 fields (`headphoneOnly` + schedule metadata) | `domain/model` | — | Pure Kotlin domain model with defaults (`false` / `0`), zero Android imports. |
| Schema `v1 → v2` (`MIGRATION_1_2`, `2.json`) | `data/local` & `di` | `data/repository` | `ChegueiDatabase` owns schema version & migration SQL; `AlarmRepositoryImpl` maps entity ↔ domain. |
| *"Tocar só no fone"* toggle | `ui/editor` (`AlarmEditorSheet` / `AlarmEditorViewModel`) | — | Per-alarm configuration persisted on save; never blocks save if no headphones are connected. |
| Headphone routing, `res/raw/` fallback & `AudioDeviceCallback` | `service` (`AlarmAudioController`) | `service` (`LocationMonitorService`) | `LocationMonitorService` passes `firstTriggered.headphoneOnly` to `AlarmAudioController.start()`; `AlarmAudioController` owns `MediaPlayer`, `AudioManager`, and `AudioDeviceCallback` lifecycle. |

## Standard Stack

Phase 6 adds **zero external dependencies** `[VERIFIED: .planning/STATE.md:62]`. All capabilities use existing project libraries and Android SDK APIs (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` `[VERIFIED: app/build.gradle.kts:23-25]`):

### Core
| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| `androidx.room:room-runtime` / `room-ktx` / `room-compiler` | `2.8.5` `[VERIFIED: gradle/libs.versions.toml:11,39-41]` | `Migration(1, 2)` + `@Database(version = 2, exportSchema = true)` | Existing persistence layer; KSP exports `2.json` automatically `[CITED: developer.android.com/training/data-storage/room/migrating-db-versions]`. |
| `android.media.AudioManager` & `AudioDeviceInfo` | Android SDK (API 26–36) | `getDevices(GET_DEVICES_OUTPUTS)` & `registerAudioDeviceCallback()` | Standard Android API for querying wired/USB/Bluetooth A2DP/BLE headsets `[CITED: developer.android.com/reference/android/media/AudioManager]`. |
| `android.media.MediaPlayer` (`AudioRouting`) | Android SDK (API 28+ for `setPreferredDevice`) | `setPreferredDevice(AudioDeviceInfo?)` | `MediaPlayer` implements `AudioRouting.setPreferredDevice()` starting in API 28 (`Build.VERSION_CODES.P`), whereas `Ringtone` does not `[ASSUMED — verify on API 26-27 emulator if needed]`. |
| `androidx.compose.material3:material3` | Compose BOM `2026.03.01` `[VERIFIED: gradle/libs.versions.toml:5,32]` | `Switch` row with helper subtitle in `AlarmEditorSheet` | Matches existing `EditorSwitchRow` pattern `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt:508-529]`. |

### Supporting (Testing — Already Present)
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `junit:junit` | `4.13.2` `[VERIFIED: gradle/libs.versions.toml:16]` | JVM unit tests | All unit tests. |
| `io.mockk:mockk` | `1.14.13` `[VERIFIED: gradle/libs.versions.toml:17]` | Mocking `SupportSQLiteDatabase`, `AudioManager`, etc. | Testing `MIGRATION_1_2` SQL execution & repository/ViewModel tests. |
| `org.jetbrains.kotlinx:kotlinx-coroutines-test` | `1.11.0` `[VERIFIED: gradle/libs.versions.toml:13,47]` | `StandardTestDispatcher`, `advanceTimeBy` | Testing 6s fade-in and 3s disconnect ramp in `AlarmAudioControllerTest`. |
| `app.cash.turbine:turbine` | `1.2.1` `[VERIFIED: gradle/libs.versions.toml:18]` | `StateFlow` assertions | Testing `AlarmEditorViewModel` `headphoneOnly` state updates. |

## Package Legitimacy Audit

> Phase 6 installs **no new external packages** (`zero new Gradle dependencies` `[VERIFIED: .planning/STATE.md:62]`). All libraries are already declared in `gradle/libs.versions.toml` and verified by `./gradlew testDebugUnitTest`.

## Architecture Patterns

### System Architecture Diagram

```
[LocationMonitorService]
   │  (firstTriggered.gradualVolume, vibrationEnabled, headphoneOnly)
   ▼
[AlarmAudioController.start(...)]
   ├── headphoneOnly == false ──► [AndroidAudioPlayer] ──► System URIs (MediaPlayer -> Ringtone fallback) ──► Default Output
   │
   └── headphoneOnly == true
          │
          ├── Query [AudioDeviceMonitor.findConnectedHeadphone()]
          │     ├── Found (Wired / USB / BT A2DP / BLE)
          │     │     ├──► MediaPlayer(USAGE_ALARM) + setPreferredDevice(headphone)
          │     │     │       └── On URI failure (e.g. SecurityException): res/raw/alarm_harmonic_loop.wav (MediaPlayer)
          │     │     └──► Register AudioDeviceCallback
          │     │             └── On routed device removed: setPreferredDevice(null) + 3s ramp (if near peak)
          │     │
          │     └── Not Found ──► Immediate Speaker Fallback (setPreferredDevice(null), 6s fade-in + vibration)
          │
          └── On stop(): cancel fade/ramp jobs, stop & release MediaPlayer, unregister AudioDeviceCallback, cancel vibration
```

### Pattern 1: Unified Non-Destructive Room `MIGRATION_1_2`
**What:** Extend `AlarmEntity` and `LocationAlarm` with `headphoneOnly` + the 5 `SCHED-01` fields, bump `ChegueiDatabase` to `version = 2`, and register `MIGRATION_1_2` in `DatabaseModule`.
**Column Naming Alignment:**
Existing `AlarmEntity.kt` (`app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt:8-28`) uses snake_case `@ColumnInfo` names:
```kotlin
    @ColumnInfo(name = "radius_meters")
    val radiusMeters: Int,
    @ColumnInfo(name = "trigger_mode")
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "gradual_volume")
    val gradualVolume: Boolean = true,
    @ColumnInfo(name = "vibration_enabled")
    val vibrationEnabled: Boolean = true,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis(),
```
`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt:14-27]`

To stay consistent with v1 columns (and `AlarmDao` queries like `is_enabled`, `created_at` `[VERIFIED: app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt:10]`), use explicit `@ColumnInfo` snake_case names in `AlarmEntity` and identical column names in `MIGRATION_1_2`:
- `headphone_only INTEGER NOT NULL DEFAULT 0`
- `schedule_enabled INTEGER NOT NULL DEFAULT 0`
- `schedule_days_mask INTEGER NOT NULL DEFAULT 0`
- `schedule_start_minutes INTEGER NOT NULL DEFAULT 0`
- `schedule_end_minutes INTEGER NOT NULL DEFAULT 0`
- `armed_by_schedule INTEGER NOT NULL DEFAULT 0`

**Critical note:** Room validates exact column name equality between `AlarmEntity` (`@ColumnInfo(name = ...)`) and the SQLite table produced by `MIGRATION_1_2` at runtime (and in `schemas/2.json`). Both MUST match character-for-character.

### Pattern 2: Headphone Device Detection & `MediaPlayer.setPreferredDevice()`
**What:** Query `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)` for connected headphones:
- `AudioDeviceInfo.TYPE_WIRED_HEADSET` (API 23+)
- `AudioDeviceInfo.TYPE_WIRED_HEADPHONES` (API 23+)
- `AudioDeviceInfo.TYPE_BLUETOOTH_A2DP` (API 23+)
- `AudioDeviceInfo.TYPE_USB_HEADSET` (API 26+)
- `AudioDeviceInfo.TYPE_BLE_HEADSET` (API 31+ — guard with `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S`)

**API 28 Guard:** `MediaPlayer.setPreferredDevice(AudioDeviceInfo?)` was added in API 28 (`Build.VERSION_CODES.P`), while `minSdk = 26` `[VERIFIED: app/build.gradle.kts:23]`. Guard `setPreferredDevice()` calls with `if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)`. On API 26–27 (if any), `USAGE_ALARM` still plays via system routing without crashing.

**Priority when multiple headphones are connected:** Prefer Bluetooth (`TYPE_BLE_HEADSET`, `TYPE_BLUETOOTH_A2DP`) or wired/USB (`TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_USB_HEADSET`) deterministically — any matching output `AudioDeviceInfo` in `getDevices(GET_DEVICES_OUTPUTS)` is valid.

### Pattern 3: `res/raw/` Fallback Without `Ringtone`
**What:** In `AndroidAudioPlayer.start(...)`, when `headphoneOnly == true`:
1. Try `startWithMediaPlayer(candidateUris, attributes, initialVolume, preferredDevice)`.
2. If all system URIs fail (e.g. HyperOS/MIUI `SecurityException` on `RingtoneManager` URIs), **do NOT call `startWithRingtone(...)`** because `android.media.Ringtone` does not implement `AudioRouting.setPreferredDevice()` (`D-06`).
3. Instead, call `startWithRawFallback(R.raw.alarm_harmonic_loop, attributes, initialVolume, preferredDevice)` using `context.resources.openRawResourceFd(resId)` + `MediaPlayer.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)` + `setPreferredDevice(preferredDevice)`.
4. Only when `headphoneOnly == false` should `startWithRingtone(...)` remain as the final fallback (preserving v1.0 behavior).

**Synthesizing `res/raw/alarm_harmonic_loop.wav`:** Generate a clean, soft harmonic pulse loop (16-bit PCM mono WAV, 22050 Hz or 44100 Hz, ~2.0s duration, zero-crossing start/end with smooth fade-in/fade-out envelope per pulse) using Python's built-in `wave` + `math` + `struct` modules. Uncompressed PCM WAV requires zero third-party codecs and plays reliably in `MediaPlayer` across all Android versions.

### Pattern 4: `AudioDeviceCallback` Disconnect Fallback & Volume Ramp
**What (`D-07`):**
- When `headphoneOnly == true` and a headphone `AudioDeviceInfo` (with `routedDeviceId = device.id`) is active, register an `AudioDeviceCallback` on `AudioManager` (passing `Handler(Looper.getMainLooper())` or `null` so callbacks dispatch cleanly).
- In `onAudioDevicesRemoved(removedDevices)`: if `removedDevices.any { it.id == routedDeviceId }`:
  1. Clear the preferred device: `activePlayer?.clearPreferredDevice()` (`mediaPlayer.setPreferredDevice(null)` on API 28+).
  2. Mark `routedDeviceId = null` (preventing duplicate triggers).
  3. **Volume ramp protection:** Track `currentVolume: Float` in `AlarmAudioController`:
     - If `fadeJob?.isActive == true` and `currentVolume < DISCONNECT_RAMP_THRESHOLD` (e.g., `< 0.7f`), the existing 6s fade-in continues naturally without a jarring jump.
     - If `currentVolume >= DISCONNECT_RAMP_THRESHOLD` (or `gradualVolume == false` / fade already finished near peak `1.0f`), cancel `fadeJob`, reset volume to `START_VOLUME` (`0.1f`), and launch a 3-second ramp (`DISCONNECT_RAMP_DURATION_MS = 3_000L`, e.g., `15` steps of `200ms` from `0.1f` to `1.0f`) so the speaker doesn't blast at full volume in public transit (`D-07`).
  4. Vibration remains active (`vibratorDriver` is untouched).
- In `stop()`: always unregister `AudioDeviceCallback` (and clear callback reference) so no listener leaks after alarm dismissal.

### Anti-Patterns to Avoid
- **Using `Ringtone` in `headphoneOnly` mode:** `Ringtone` has no `setPreferredDevice()`, causing audio to leak through the device speaker on HyperOS/MIUI.
- **Using `fallbackToDestructiveMigration()` in `DatabaseModule`:** Wipes v1.0 user alarms on upgrade.
- **Blocking `AlarmEditorSheet` save when no headphones are connected:** Users must be able to configure *"Tocar só no fone"* at home before boarding transit (`D-03`).
- **Silent failure when `headphoneOnly == true` and no headphones are connected at trigger time:** Must immediately fall back to speaker with 6s fade-in + vibration (`D-05`).
- **Forgetting `unregisterAudioDeviceCallback` on `stop()`:** Leaks `AudioManager` binder callbacks across multiple alarm triggers.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Database schema versioning | Custom SQLite `SQLiteOpenHelper` | Room `@Database(version = 2, exportSchema = true)` + `Migration(1, 2)` | Compile-time SQL verification + exported `2.json` schema hash validation. |
| Audio device hot-plug polling | `BroadcastReceiver` for `ACTION_HEADSET_PLUG` + `BluetoothA2dp` | `AudioManager.registerAudioDeviceCallback()` | Unified API for wired, USB, A2DP, and BLE Audio; no sticky broadcast quirks. |
| Compressed audio encoding | External `ffmpeg` or MP3/OGG encoders | Python stdlib `wave` + `math` generating 16-bit PCM `.wav` | Zero external dependencies, deterministic, ~88–176 KB, 100% `MediaPlayer` compatible. |

## Common Pitfalls

### Pitfall 1: Mismatched Column Names Between `AlarmEntity` and `MIGRATION_1_2`
**What goes wrong:** Room throws `IllegalStateException: Migration didn't properly handle: location_alarms` on app launch after upgrading from v1 to v2.
**Why it happens:** `AlarmEntity` uses `@ColumnInfo(name = "headphone_only")` (snake_case), while `MIGRATION_1_2` uses `headphoneOnly` (camelCase), or vice versa, or `NOT NULL DEFAULT 0` is omitted.
**How to avoid:** Declare `@ColumnInfo(name = "...")` explicitly on all 6 new properties in `AlarmEntity` using snake_case, and use the exact same column names + `INTEGER NOT NULL DEFAULT 0` in `MIGRATION_1_2`. Verify `2.json` generated by KSP matches `MIGRATION_1_2` SQL.

### Pitfall 2: `AlarmAudioController.start(...)` Signature Breaking Existing Callers/Tests
**What goes wrong:** Changing `AlarmAudioController.start(gradualVolume: Boolean, vibrationEnabled: Boolean)` without a default parameter breaks `LocationMonitorService.kt:281` or existing `AlarmAudioControllerTest.kt` tests (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt:281]`, `[VERIFIED: app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt:66]`).
**How to avoid:** Add `headphoneOnly: Boolean = false` as a third parameter with default `false`, and pass `headphoneOnly = firstTriggered.headphoneOnly` in `LocationMonitorService.kt`.

### Pitfall 3: `AudioDeviceCallback` Firing on Background Binder Thread
**What goes wrong:** `AudioManager.registerAudioDeviceCallback(callback, null)` may invoke `onAudioDevicesRemoved` on an arbitrary thread/looper, causing a race with `fadeJob` / `activePlayer` on `Dispatchers.Main.immediate`.
**How to avoid:** Dispatch disconnect handling onto `scope.launch { ... }` (which uses `fadeDispatcher`, `Dispatchers.Main.immediate` in production and `StandardTestDispatcher` in tests) so all state mutations (`currentVolume`, `fadeJob`, `activePlayer`) are serialized on a single thread/dispatcher.

### Pitfall 4: `res/raw/` Filename Rules in Android
**What goes wrong:** Uppercase letters, hyphens, or spaces in `app/src/main/res/raw/` filenames cause AAPT2 resource compilation errors.
**How to avoid:** Use lowercase alphanumeric + underscores only, e.g., `app/src/main/res/raw/alarm_harmonic_loop.wav`.

### Pitfall 5: `USAGE_ALARM` Dual-Output on Certain OEMs (HyperOS / MIUI / One UI)
**What goes wrong:** Some OEM Android builds route `USAGE_ALARM` to the speaker simultaneously even when `MediaPlayer.setPreferredDevice(headphone)` returns `true`.
**How to avoid:** Implement `setPreferredDevice(headphone)` on `USAGE_ALARM` as locked in `D-04`, log `mediaPlayer.routedDevice?.type` in debug builds, and verify on physical hardware during UAT/verification. `[ASSUMED — physical OEM device check needed]`

## Code Examples

### 1. `MIGRATION_1_2` Definition (Room `2.8.5`)
```kotlin
// Source: .agents/skills/room-migration/SKILL.md + Context7 /websites/developer_android_training_data-storage_room
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN headphone_only INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_enabled INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_days_mask INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_start_minutes INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN schedule_end_minutes INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE location_alarms ADD COLUMN armed_by_schedule INTEGER NOT NULL DEFAULT 0")
    }
}
```

### 2. Headphone Detection (`AudioManager.getDevices`)
```kotlin
// Source: developer.android.com/reference/android/media/AudioDeviceInfo
fun findConnectedHeadphone(audioManager: AudioManager): AudioDeviceInfo? {
    val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    return outputs.firstOrNull { device ->
        when (device.type) {
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET -> true
            else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                device.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
    }
}
```

### 3. `MediaPlayer` Raw Resource Fallback (`res/raw/alarm_harmonic_loop.wav`)
```kotlin
// Source: developer.android.com/reference/android/media/MediaPlayer
context.resources.openRawResourceFd(R.raw.alarm_harmonic_loop)?.use { afd ->
    MediaPlayer().apply {
        setAudioAttributes(attributes)
        setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        isLooping = true
        prepare()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && preferredDevice != null) {
            setPreferredDevice(preferredDevice)
        }
        setVolume(initialVolume, initialVolume)
        start()
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `ACTION_HEADSET_PLUG` / `isWiredHeadsetOn()` | `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` + `AudioDeviceCallback` | API 23+ | Detects wired, USB-C, Bluetooth A2DP, and BLE Audio (`API 31+`) uniformly. |
| `RingtoneManager` + `Ringtone.play()` | `MediaPlayer.setPreferredDevice()` + `res/raw/` fallback | API 28+ (`MediaPlayer` `AudioRouting`) | `Ringtone` cannot route to a specific `AudioDeviceInfo`; `MediaPlayer` is required for headphone-only mode. |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | On the target physical device (e.g., HyperOS/MIUI/One UI), `USAGE_ALARM` + `MediaPlayer.setPreferredDevice(headphone)` suppresses speaker dual-output. | Common Pitfalls (Pitfall 5) | If OEM firmware forces `USAGE_ALARM` dual-output to speaker, headphones-only privacy would leak on that OEM and require a follow-up workaround (e.g., `USAGE_MEDIA` option). |
| A2 | `MediaPlayer.setPreferredDevice()` is only available on API 28+ (`Build.VERSION_CODES.P`), while `minSdk` is `26`. | Standard Stack / Pattern 2 | On API 26–27 devices, `setPreferredDevice` is skipped and audio uses default system routing (which already routes to wired/A2DP headphones when connected). |

## Open Questions

1. **Physical Device Dual-Output Validation**
   - What we know: `MediaPlayer.setPreferredDevice()` is the standard Android API for routing `USAGE_ALARM` to a specific `AudioDeviceInfo`.
   - What's unclear: Whether the user's physical test device (especially if HyperOS/MIUI) honors `setPreferredDevice()` for `USAGE_ALARM` without duplicating to the speaker.
   - Recommendation: Proceed with `USAGE_ALARM` + `setPreferredDevice()` as locked in `D-04`, and verify on physical hardware during Phase 6 UAT.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle Wrapper (`./gradlew`) | Compilation & unit tests | ✓ | `9.3.1` (AGP `9.1.1`) `[VERIFIED: ./gradlew testDebugUnitTest]` | — |
| Python 3 (`python3`) | Synthesizing `res/raw/alarm_harmonic_loop.wav` | ✓ | `3.12.3` `[VERIFIED: python3 --version]` | Write minimal WAV bytes via Kotlin/JVM script |

## Validation Architecture

> `workflow.nyquist_validation` is `true` in `.planning/config.json` `[VERIFIED: .planning/config.json:25]`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + MockK `1.14.13` + `kotlinx-coroutines-test` `1.11.0` + Turbine `1.2.1` `[VERIFIED: gradle/libs.versions.toml:13,16-18]` |
| Config file | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false` `[VERIFIED: app/build.gradle.kts:63-65]`) |
| Quick run command | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` |
| Full suite command | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| AUDIO-01 (Schema) | `MIGRATION_1_2` executes all 6 `ALTER TABLE location_alarms ADD COLUMN ... NOT NULL DEFAULT 0` statements with `startVersion == 1, endVersion == 2` | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.local.ChegueiDatabaseMigrationTest"` | ❌ Wave 0 |
| AUDIO-01 (Domain/Repo/VM) | `LocationAlarm` / `AlarmEntity` / `AlarmRepositoryImpl` / `AlarmEditorViewModel` persist and toggle `headphoneOnly` (default `false`, never blocks save) | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest" --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ (extend existing) |
| AUDIO-02 (Routing) | `AlarmAudioController.start(..., headphoneOnly = true)` routes to connected headphone via `AudioPlayer.start(..., preferredDeviceId)` | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ (extend existing) |
| AUDIO-02 (No Headphone) | `AlarmAudioController.start(..., headphoneOnly = true)` with no connected headphone immediately falls back to speaker (`preferredDeviceId == null`) with 6s fade-in + vibration | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ (extend existing) |
| AUDIO-02 (`res/raw/` Fallback) | When `headphoneOnly = true` and system URIs fail, `AudioPlayer` falls back to `res/raw/` `MediaPlayer` path (never `Ringtone`) | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ (extend existing) |
| AUDIO-03 (Disconnect Ramp) | `AudioDeviceCallback` disconnect mid-alarm clears preferred device (`clearPreferredDevice()`), preserves vibration, and ramps from `0.1f` over 3s if near peak (and unregisters callback on `stop()`) | unit | `./gradlew :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"` | ✅ (extend existing) |

### Sampling Rate
- **Per task commit:** `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.service.AlarmAudioControllerTest"`
- **Per wave merge:** `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/data/local/ChegueiDatabaseMigrationTest.kt` — unit test for `MIGRATION_1_2` (`SupportSQLiteDatabase` mocked via MockK verifying exact SQL statements & versions 1 → 2).

## Security Domain

> `security_enforcement` is `true` in `.planning/config.json` `[VERIFIED: .planning/config.json:45]`.

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline-first local alarm app; no user accounts. |
| V3 Session Management | no | No network sessions. |
| V4 Access Control | no | Single-user local SQLite database. |
| V5 Input Validation | yes | Existing label/address sanitization in `AlarmRepositoryImpl`; `headphoneOnly` is a typed `Boolean` with safe `DEFAULT 0`. |
| V6 Cryptography | no | Not applicable to Phase 6. |

### Known Threat Patterns for Room & Audio Routing
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| SQL schema corruption on upgrade | Tampering / DoS | Explicit non-destructive `MIGRATION_1_2` with `NOT NULL DEFAULT 0`; never `fallbackToDestructiveMigration()`. |
| Silent alarm failure in public transit | Availability (DoS of core value) | Immediate speaker fallback when no headphones are connected (`D-05`) and `AudioDeviceCallback` fallback on disconnect (`D-07`). |

## Sources

### Primary (HIGH confidence)
- In-repo files read this session: `AlarmAudioController.kt`, `AlarmEntity.kt`, `ChegueiDatabase.kt`, `AlarmDao.kt`, `DatabaseModule.kt`, `LocationAlarm.kt`, `AlarmRepositoryImpl.kt`, `LocationMonitorService.kt`, `AlarmEditorSheet.kt`, `AlarmEditorUiState.kt`, `AlarmEditorViewModel.kt`, `AlarmAudioControllerTest.kt`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `1.json`.

### Secondary (MEDIUM confidence)
- Context7 `/websites/developer_android_training_data-storage_room` — `Migration(1, 2)` and `exportSchema = true` patterns.

### Tertiary (LOW confidence — verify on physical device)
- Android Developers (`developer.android.com`) via WebSearch — `AudioDeviceInfo` constants (`TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_BLUETOOTH_A2DP`, `TYPE_USB_HEADSET`, `TYPE_BLE_HEADSET` API 31+), `MediaPlayer.setPreferredDevice()` (API 28+), and `AudioDeviceCallback`.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; all versions verified in `gradle/libs.versions.toml`.
- Architecture: HIGH — directly extends existing `AlarmAudioController`, `AlarmEntity`, and `AlarmEditorSheet` patterns.
- Pitfalls: MEDIUM — Room column-naming alignment is HIGH; OEM `USAGE_ALARM` dual-output behavior requires physical device verification.

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days — stable Android SDK & Room APIs)
