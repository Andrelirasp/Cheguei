# Phase 7: Recurring Commute Schedules - Research

**Researched:** 2026-12-29
**Domain:** Android `AlarmManager` scheduling, `BOOT_COMPLETED` / time-change `BroadcastReceiver`, Android 14+ background `location` FGS restrictions, Material 3 `TimePicker`, and pure-Kotlin `java.time` window evaluation
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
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

### Deferred Ideas (OUT OF SCOPE)
- Per-alarm custom holidays or calendar sync (out of scope for v1.1).

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| SCHED-01 | User can configure recurring weekdays (`Seg–Dom`, with *Seg–Sex* / *Fins de semana* quick presets) and start/end time window per alarm in `AlarmEditorSheet`, persisted in Room via a single non-destructive `MIGRATION_1_2` shared with `AUDIO-01`. | Room v2 columns (`schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`, `armed_by_schedule`) already exist in `AlarmEntity.kt:29-38` and `LocationAlarm.kt:15-19`. Material 3 `TimePickerDialog` + `TimePicker` + `rememberTimePickerState` verified in Compose BOM `2026.03.01`. Pure-Kotlin `ScheduleWindowCalculator` and `ScheduleSummaryFormatter` handle bitmask/overnight validation, immediate vs. deferred arming, and `HomeScreen` summary rendering. |
| SCHED-02 | `AlarmManager` (`setExactAndAllowWhileIdle` guarded by `canScheduleExactAlarms()` on API 31+) and `BOOT_COMPLETED` schedule window start/end; on Android 14+ when background FGS start is blocked without `ACCESS_BACKGROUND_LOCATION`, the app arms in Room and posts a high-priority tap-to-start notification; window end disarms only schedule-armed alarms (respecting manual user stops). | `ScheduleAlarmManager` schedules the next transition (`START` or `END`) via `AlarmManager.setExactAndAllowWhileIdle()` / `setAndAllowWhileIdle()` fallback. `ScheduleReceiver` handles `ACTION_SCHEDULE_TRANSITION`, `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`, and `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` via `goAsync()`. `LocationServiceController` catches `SecurityException` / `ForegroundServiceStartNotAllowedException` and triggers `MonitoringNotificationHelper` tap-to-start notification; `MainActivity.onStart()` syncs monitoring when tapped. `AlarmDao` clears `armed_by_schedule = 0` on manual stop/toggle/dismiss and disarms only `WHERE armed_by_schedule = 1` at window end. |

</phase_requirements>

## Project Constraints (from GEMINI.md)

- **Map SDK & Radius Rendering (Locked):** `org.maplibre.gl:android-sdk:13.7.1`, OpenFreeMap dark style, `GeoJsonSource` + 64-vertex Polygon (unchanged in Phase 7).
- **Location Architecture (Locked):** `FusedLocationProviderClient` inside `ForegroundService` (`LocationMonitorService`) + `StateFlow` (`MonitorStateHolder`). NEVER `GeofencingClient`, NEVER `LocalBroadcastManager`, NEVER `WorkManager` for alarm arming/polling.
- **Permissions (MVP Locked):** Do **NOT** add `ACCESS_BACKGROUND_LOCATION`. Existing manifest declares `INTERNET`, `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` (`app/src/main/AndroidManifest.xml:4-10`). Phase 7 adds `RECEIVE_BOOT_COMPLETED` and `SCHEDULE_EXACT_ALARM` (`maxSdkVersion` not restricted; guarded at runtime with `canScheduleExactAlarms()`).
- **Toolchain (Locked):** AGP `9.1.1` with built-in Kotlin `2.2.10` + KSP `2.3.16`. Do NOT apply `org.jetbrains.kotlin.android` or `kapt`.
- **Verification Hard Gate:** After editing `.kt` files, always run `./gradlew compileDebugKotlin` and the relevant `./gradlew testDebugUnitTest` suite.

## Summary

Phase 7 activates the Room v2 schedule columns already migrated in Phase 6 (`schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`, `armed_by_schedule`) across four layers: pure-Kotlin domain math (`ScheduleWindowCalculator` + `ScheduleSummaryFormatter`), Room/Repository atomic arm/disarm operations (`AlarmDao` + `AlarmRepositoryImpl`), `AlarmManager` + `BroadcastReceiver` scheduling with Android 14+ background FGS fallback (`ScheduleAlarmManager` + `ScheduleReceiver` + `LocationServiceController` + `MonitoringNotificationHelper` + `MainActivity`), and Compose UI (`AlarmEditorSheet` + `AlarmEditorViewModel` + `HomeScreen`).

No new Gradle dependencies are needed. Everything relies on `java.time` (available natively at `minSdk = 26`), Android SDK `AlarmManager` / `BroadcastReceiver.goAsync()`, and Material 3 `TimePickerDialog` / `TimePicker` / `rememberTimePickerState` already included in `composeBom = "2026.03.01"` (`gradle/libs.versions.toml:5`).

**Primary recommendation:** Isolate all weekday bitmask, overnight-window, DST-safe `ZonedDateTime` transition math, and summary formatting in pure-Kotlin `domain/schedule/` classes so JVM unit tests verify every edge case in < 2s without Robolectric, while keeping `ScheduleAlarmManager` and `ScheduleReceiver` thin coordinators that delegate to `AlarmRepository` and `LocationServiceController`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Weekday bitmask, overnight `isInsideWindow()`, `nextTransition()`, summary formatting | Domain (`domain/schedule/`) | — | Pure Kotlin + `java.time`; zero Android dependencies; fast deterministic JVM unit tests |
| Atomic `armBySchedule`, `disarmIfArmedBySchedule`, manual `armed_by_schedule = 0` clearing | Data (`data/local/AlarmDao`, `data/repository/AlarmRepositoryImpl`) | — | Single source of truth in Room SQLite; prevents race conditions between manual stop and scheduled end |
| Exact/inexact `AlarmManager` transition scheduling & `BOOT_COMPLETED` rescheduling | Service (`service/ScheduleAlarmManager`, `service/ScheduleReceiver`) | — | OS alarm & broadcast lifecycle belongs in `service/`, using `goAsync()` for Room I/O |
| Background FGS `SecurityException` / `ForegroundServiceStartNotAllowedException` guard & tap-to-start notification | Service (`service/LocationServiceController`, `service/MonitoringNotificationHelper`) | UI (`MainActivity.onStart()`) | `LocationServiceController` owns FGS start safety; `MainActivity` resumes foreground monitoring when user taps notification |
| Schedule toggle, presets, weekday chips, `TimePickerDialog`, validation, immediate/deferred arming | UI (`ui/editor/AlarmEditorViewModel`, `ui/editor/AlarmEditorSheet`) | — | State holder validates and computes initial `isEnabled` / `armedBySchedule` before `upsert` |
| Discrete schedule summary badge on alarm cards | UI (`ui/home/HomeScreen`) | — | Read-only presentation of `LocationAlarm` schedule fields via `ScheduleSummaryFormatter` |

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| Android SDK `AlarmManager` | API 26–36 (`compileSdk = 36`) [VERIFIED: `app/build.gradle.kts:20-23`] | Schedule window start/end transitions (`setExactAndAllowWhileIdle` / `setAndAllowWhileIdle`) | Only OS mechanism that wakes device from Doze at commute window boundaries without 15-min `WorkManager` delays [CITED: developer.android.com] |
| `java.time` (`DayOfWeek`, `ZonedDateTime`, `LocalTime`, `ZoneId`) | Built-in (`minSdk = 26`) [VERIFIED: `app/build.gradle.kts:22`] | DST-safe local time & weekday calculations | Eliminates manual epoch arithmetic bugs on DST transitions |
| `androidx.compose.material3` (`TimePicker`, `TimePickerDialog`, `rememberTimePickerState`) | Compose BOM `2026.03.01` [VERIFIED: `gradle/libs.versions.toml:5`] | 24-hour start/end time selection dialogs | Official M3 Compose time picker with `is24Hour = true` support [VERIFIED: Context7 `/websites/developer_android_reference_kotlin_androidx_compose_material3`] |
| Room | `2.8.5` [VERIFIED: `gradle/libs.versions.toml:11`] | Persists schedule columns & atomic `armed_by_schedule` updates | Already configured with v2 schema (`AlarmEntity.kt:29-38`) |
| Hilt | `2.61` [VERIFIED: `gradle/libs.versions.toml:9`] | `@AndroidEntryPoint` injection into `ScheduleReceiver` and `@Singleton` `ScheduleAlarmManager` | Standard DI across `ViewModel`, `Service`, and `BroadcastReceiver` |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `kotlinx-coroutines-test` + `MockK` + `JUnit 4` | `1.11.0` / `1.14.13` / `4.13.2` [VERIFIED: `gradle/libs.versions.toml:13,16-17`] | JVM unit testing of calculator, repository, ViewModel, and scheduler | All Phase 7 unit tests |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Single `nextTransition` per alarm (`START` or `END`) | Separate repeating `PendingIntent`s for each weekday | 7× more `PendingIntent`s, complex cancellation on edit/delete, and `setRepeating` is inexact on modern Android; single next-transition chaining is simpler and exact |
| `SCHEDULE_EXACT_ALARM` + `canScheduleExactAlarms()` fallback | `USE_EXACT_ALARM` | `USE_EXACT_ALARM` is restricted by Play Store policy to alarm-clock/calendar apps; `SCHEDULE_EXACT_ALARM` with `setAndAllowWhileIdle()` fallback is policy-safe and requires zero user friction when denied |

**Installation:**
No new Gradle dependencies required. Add only manifest permissions and `<receiver>` registration in `app/src/main/AndroidManifest.xml`.

## Package Legitimacy Audit

No new external packages are installed in Phase 7. All capabilities use Android SDK APIs (`AlarmManager`, `BroadcastReceiver`, `java.time`) and existing `gradle/libs.versions.toml` dependencies.

## Architecture Patterns

### System Architecture Diagram

```
[AlarmEditorSheet] ──save──▶ [AlarmEditorViewModel]
                                  │
                    isInsideWindow(now)?
                     ├─ YES ─▶ isEnabled=true, armedBySchedule=true
                     └─ NO  ─▶ isEnabled=false, armedBySchedule=false
                                  │
                                  ▼
                          [AlarmRepository] ──▶ [Room: location_alarms]
                                  │
                                  ▼
                        [ScheduleAlarmManager] ──(canScheduleExactAlarms?)──▶ [AlarmManager]
                                                                                   │
[BOOT_COMPLETED / TIME_CHANGED / TIMEZONE_CHANGED / MY_PACKAGE_REPLACED] ──────────┼──▶ [ScheduleReceiver (goAsync)]
                                                                                              │
                                              ┌─────── START transition ──────────────────────┴─────── END transition ───────┐
                                              ▼                                                                              ▼
                                 armBySchedule(alarmId)                                                        disarmIfArmedBySchedule(alarmId)
                                              │                                                                              │
                                              ▼                                                                              ▼
                        [LocationServiceController.syncMonitoringFromBackground]                      any other enabled alarms?
                              ├─ Allowed ──▶ startForegroundService(LocationMonitorService)             ├─ NO  ─▶ stopService()
                              └─ SecurityException / FGSNotAllowed (Android 14+)                        └─ YES ─▶ keep running
                                    └─▶ Keep armed in Room + post tap-to-start notification
                                              │
                                        (User taps notification)
                                              ▼
                                    [MainActivity.onStart()] ──▶ syncMonitoring(true) ──▶ [LocationMonitorService]
```

### Recommended Project Structure
```
app/src/main/java/dev/carloslira/cheguei/
├── domain/schedule/
│   ├── ScheduleWindowCalculator.kt     # Bitmask constants, overnight isInsideWindow(), nextTransition()
│   └── ScheduleSummaryFormatter.kt     # "Seg–Sex · 07:00–09:00" formatting for HomeScreen
├── data/local/
│   └── AlarmDao.kt                     # armBySchedule(), disarmIfArmedBySchedule(), clear armed_by_schedule on manual stop
├── data/repository/
│   ├── AlarmRepository.kt              # Interface additions
│   └── AlarmRepositoryImpl.kt          # Implementation + unit tests
├── service/
│   ├── ScheduleAlarmManager.kt         # AlarmManager wrapper (exact/inexact + PendingIntent management)
│   ├── ScheduleReceiver.kt             # @AndroidEntryPoint BroadcastReceiver (transition + boot/time/package)
│   ├── LocationServiceController.kt    # tryStartMonitoringFromSchedule() FGS exception guard
│   └── MonitoringNotificationHelper.kt # Tap-to-start notification + cancel helper
├── ui/editor/
│   ├── AlarmEditorUiState.kt           # Schedule defaults (07:00–09:00) & validation error flags
│   ├── AlarmEditorViewModel.kt         # Schedule mutations, validation, immediate/deferred arming
│   └── AlarmEditorSheet.kt             # Switch, presets, weekday chips, TimePickerDialog buttons
├── ui/home/
│   └── HomeScreen.kt                   # Discrete schedule summary line on AlarmListItem
└── MainActivity.kt                     # onStart() foreground monitoring sync + cancel tap-to-start notification
```

### Pattern 1: Pure-Kotlin Bitmask & Overnight `ScheduleWindowCalculator`
**What:** Encode `DayOfWeek` (`MONDAY=1`..`SUNDAY=7`) as `1 shl (day.value - 1)`. Handle overnight windows (`endMinutes < startMinutes`) by checking both `(today selected && now >= start)` and `(yesterday selected && now < end)`.
**When to use:** In `AlarmEditorViewModel` (save-time immediate arming), `ScheduleAlarmManager` (computing next `AlarmManager` trigger epoch), and `ScheduleReceiver` (validating transitions).
**Example:**
```kotlin
object ScheduleDays {
    const val MONDAY = 1 shl 0      // 1
    const val TUESDAY = 1 shl 1     // 2
    const val WEDNESDAY = 1 shl 2   // 4
    const val THURSDAY = 1 shl 3    // 8
    const val FRIDAY = 1 shl 4      // 16
    const val SATURDAY = 1 shl 5    // 32
    const val SUNDAY = 1 shl 6      // 64

    const val WEEKDAYS_MASK = MONDAY or TUESDAY or WEDNESDAY or THURSDAY or FRIDAY // 31
    const val WEEKENDS_MASK = SATURDAY or SUNDAY                                   // 96
    const val ALL_DAYS_MASK = WEEKDAYS_MASK or WEEKENDS_MASK                       // 127

    fun bitFor(day: DayOfWeek): Int = 1 shl (day.value - 1)
    fun isSelected(mask: Int, day: DayOfWeek): Boolean = (mask and bitFor(day)) != 0
}
```

### Pattern 2: Single Chained Transition via `AlarmManager`
**What:** Schedule only the single next transition (`START` if currently outside window, `END` if currently inside window) per alarm using `PendingIntent.getBroadcast` with a deterministic request code per `alarmId`. When `ScheduleReceiver` fires, it performs the Room update, attempts FGS sync, and calls `scheduleAlarmManager.scheduleForAlarm(alarm)` for the subsequent transition.
**When to use:** Always for recurring `AlarmManager` windows.
**Example:**
```kotlin
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    if (alarmManager.canScheduleExactAlarms()) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
} else {
    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
}
```
[CITED: developer.android.com/reference/android/app/AlarmManager]

### Pattern 3: `BroadcastReceiver.goAsync()` with Hilt `@AndroidEntryPoint`
**What:** `ScheduleReceiver` cannot launch unawaited `CoroutineScope` work after `onReceive()` returns because the OS may kill the process immediately. Use `val pendingResult = goAsync()` and `CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { try { ... } finally { pendingResult.finish() } }`.
**When to use:** Every `BroadcastReceiver` performing Room DB queries/updates.

### Pattern 4: Atomic Manual-Override Respect (`armedBySchedule`)
**What:**
- Manual toggle OFF or ON on `HomeScreen` (`AlarmDao.setEnabled`): sets `is_enabled = :enabled, armed_by_schedule = 0`.
- Notification "Parar monitoramento" (`AlarmDao.disableAll`): sets `is_enabled = 0, armed_by_schedule = 0 WHERE is_enabled = 1`.
- Alarm arrival dismissal (`AlarmTriggerViewModel.dismissAlarm` -> `setEnabled(alarmId, false)`): sets `is_enabled = 0, armed_by_schedule = 0`.
- Scheduled START (`armBySchedule`): sets `is_enabled = 1, armed_by_schedule = 1`.
- Scheduled END (`disarmIfArmedBySchedule`): `UPDATE location_alarms SET is_enabled = 0, armed_by_schedule = 0 WHERE id = :id AND armed_by_schedule = 1`.
**Why:** Guarantees that if the user manually stops an alarm mid-window, and then manually re-arms it, the window end will NOT disarm it; and if they leave it stopped, window end is a clean no-op.

### Anti-Patterns to Avoid
- **Using `WorkManager` for window start/end:** 15-minute minimum periodicity and Doze batching violate commute timing reliability.
- **Adding `ACCESS_BACKGROUND_LOCATION`:** Explicitly forbidden by Cheguei MVP constraints (`07-CONTEXT.md`, `cheguei-guardrails/SKILL.md`). Use the tap-to-start notification fallback on Android 14+.
- **Calling `setExactAndAllowWhileIdle()` without `canScheduleExactAlarms()` on API 31+:** Throws `SecurityException` on Android 13+ where `SCHEDULE_EXACT_ALARM` is denied by default [CITED: developer.android.com].
- **Using `LocalTime` epoch math (`+ 86_400_000L`) for DST days:** Always use `ZonedDateTime` / `LocalDate.plusDays(1).atTime(hour, minute).atZone(zoneId)` so 23-hour and 25-hour DST days compute exact wall-clock instants.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| 24h clock dial / keyboard input dialog | Custom Compose clock dial | `TimePickerDialog` + `TimePicker` + `rememberTimePickerState(is24Hour = true)` | Handles accessibility, 24h/AM-PM, and Picker/Input mode toggle out of the box |
| DST & leap-day date arithmetic | Millisecond offset math (`+ 86_400_000L`) | `java.time.ZonedDateTime` / `LocalDate.plusDays(1)` | Avoids 1-hour drift on DST transitions |
| Exact alarm permission crashing on API 33+ | Unchecked `setExactAndAllowWhileIdle()` | `canScheduleExactAlarms()` check + `setAndAllowWhileIdle()` fallback | `SCHEDULE_EXACT_ALARM` is denied by default on API 33+ |

**Key insight:** Pure-Kotlin `java.time` calculations in `domain/schedule/` keep 100% of schedule edge cases (overnight windows, DST, weekday masks) fast and deterministic in JVM tests.

## Common Pitfalls

### Pitfall 1: `ForegroundServiceStartNotAllowedException` / `SecurityException` on Android 14+ Background FGS Start
**What goes wrong:** When `ScheduleReceiver` calls `ContextCompat.startForegroundService()` from a background `BroadcastReceiver` on Android 14+ (API 34+) without `ACCESS_BACKGROUND_LOCATION`, the OS throws `SecurityException` (or `ForegroundServiceStartNotAllowedException` on API 31+).
**Why it happens:** Android 14 restricts `foregroundServiceType="location"` services started from background contexts to apps holding `ACCESS_BACKGROUND_LOCATION` [CITED: developer.android.com].
**How to avoid:** Wrap `startForegroundService()` in `LocationServiceController.tryStartMonitoringFromSchedule(): Boolean`. On exception, keep `is_enabled = 1, armed_by_schedule = 1` in Room and post *"Alarme agendado ativo — toque para iniciar GPS"* via `MonitoringNotificationHelper`. In `MainActivity.onStart()`, call `locationServiceController.syncMonitoring(hasEnabledAlarms)` and cancel the tap-to-start notification.
**Warning signs:** Crash in `ScheduleReceiver` when testing scheduled start with app swiped away on Android 14/15/16.

### Pitfall 2: Overnight Window Day-of-Week Off-by-One
**What goes wrong:** For a `Seg–Sex · 22:00–02:00` schedule checked at `01:00` on Saturday morning, checking only `isSelected(mask, Saturday)` returns `false` even though Friday's `22:00–02:00` window is still active!
**Why it happens:** The morning tail (`00:00 <= now < endMinutes`) belongs to **yesterday's** `DayOfWeek`.
**How to avoid:** In `isInsideWindow()` for `endMinutes < startMinutes`, check `(isSelected(mask, now.dayOfWeek) && nowMinutes >= startMinutes) || (isSelected(mask, now.minusDays(1).dayOfWeek) && nowMinutes < endMinutes)`.
**Warning signs:** Overnight alarms failing to arm immediately when saved at `00:30`, or scheduling next start instead of end.

### Pitfall 3: `AlarmEditorViewModel` Overwriting `07:00–09:00` Defaults with `00:00–00:00`
**What goes wrong:** `LocationAlarm` defaults `scheduleStartMinutes = 0` and `scheduleEndMinutes = 0` (`LocationAlarm.kt:17-18`). If the user toggles *"Repetir por horário"* ON for an existing or new alarm, `startMinutes == endMinutes` (`0 == 0`) triggers immediate validation error.
**Why it happens:** Room v2 columns defaulted to `0` for existing v1 alarms.
**How to avoid:** When `onScheduleEnabledChanged(true)` is called and `state.scheduleStartMinutes == 0 && state.scheduleEndMinutes == 0`, initialize to `420` (`07:00`) and `540` (`09:00`) per D-01, and default `scheduleDaysMask` to `WEEKDAYS_MASK` (or keep `0` if user must pick — initializing `07:00–09:00` ensures valid default times).

### Pitfall 4: `PendingIntent` Collision Between Alarms or Actions
**What goes wrong:** Using a fixed `requestCode = 0` for `PendingIntent.getBroadcast()` causes the second scheduled alarm to overwrite the first alarm's `AlarmManager` entry.
**Why it happens:** `AlarmManager` keys pending intents by `(operation, requestCode, action, data, type)`.
**How to avoid:** Use `requestCode = alarmId.toInt()` (or `Intent.data = Uri.parse("cheguei://schedule/$alarmId")`) and `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`.

### Pitfall 5: `BroadcastReceiver` Timeout / Killed Before Room Write Completes
**What goes wrong:** Launching `CoroutineScope.launch` in `onReceive()` without `goAsync()` allows Android to terminate the receiver process before `alarmRepository.armBySchedule()` commits.
**Why it happens:** `onReceive()` lifecycle ends as soon as the method returns.
**How to avoid:** Always call `val pendingResult = goAsync()` and `pendingResult.finish()` in a `finally` block (with a timeout guard such as `withTimeoutOrNull(8_000L)` to stay well under the 10s ANR limit).

## Code Examples

Verified patterns from official sources and codebase conventions:

### Material 3 `TimePickerDialog` (24-hour mode)
```kotlin
// Source: Context7 /websites/developer_android_reference_kotlin_androidx_compose_material3
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleTimePickerDialog(
    initialMinutes: Int,
    title: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = true,
    )
    TimePickerDialog(
        title = { Text(title) },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    ) {
        TimePicker(state = state)
    }
}
```

### AndroidManifest.xml Additions
```xml
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />

<!-- Inside <application> -->
<receiver
    android:name=".service.ScheduleReceiver"
    android:exported="false">
    <intent-filter>
        <action android:name="android.intent.action.BOOT_COMPLETED" />
        <action android:name="android.intent.action.TIME_SET" />
        <action android:name="android.intent.action.TIMEZONE_CHANGED" />
        <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
        <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />
    </intent-filter>
</receiver>
```
Note: `android:exported="false"` is safe for system-only / self-sent broadcasts; if OEMs require `exported="true"` with permission or intent-filter, keep `exported="false"`? Wait: on Android 12+, system broadcasts like `BOOT_COMPLETED` are delivered to non-exported receivers? Actually, system broadcasts from `android` (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`) ARE delivered to `exported="false"` receivers on Android, OR if `exported="true"` is used, `permission="android.permission.RECEIVE_BOOT_COMPLETED"` restricts external senders. Setting `android:exported="false"` prevents third-party apps from spoofing `ACTION_SCHEDULE_TRANSITION`!

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Unchecked `setExactAndAllowWhileIdle()` | Check `AlarmManager.canScheduleExactAlarms()` on API 31+, fallback to `setAndAllowWhileIdle()` | Android 12 / 13 (API 31–33) | Prevents `SecurityException` when exact alarm permission is denied by default |
| Background `startForegroundService()` from `BOOT_COMPLETED` | Try/catch `SecurityException` / `ForegroundServiceStartNotAllowedException` -> tap-to-start notification | Android 14 (API 34) | Respects `ACCESS_BACKGROUND_LOCATION` omission while still alerting the user |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | System broadcasts (`BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`) are delivered to `ScheduleReceiver` with `android:exported="false"` across target OEMs. | Code Examples / Manifest | If an OEM blocks `BOOT_COMPLETED` on `exported="false"`, `ScheduleReceiver` wouldn't reschedule after reboot; easily verified on emulator/device or by separating internal transition receiver (`exported="false"`) from boot receiver. |
| A2 | `MainActivity.onStart()` is sufficient to start `LocationMonitorService` when user taps the *"Alarme agendado ativo — toque para iniciar GPS"* notification. | Architecture Patterns | Low risk; tapping a notification `PendingIntent.getActivity` brings `MainActivity` to foreground, satisfying Android 14+ foreground exemption. |

## Open Questions

None — all architectural decisions (`D-01`–`D-07`) are locked in `07-CONTEXT.md`.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| Gradle Wrapper (`./gradlew`) | Build & JVM tests | ✓ | `9.3.1` [VERIFIED: `./gradlew` run] | — |
| JDK | AGP `9.1.1` / Kotlin `2.2.10` | ✓ | OpenJDK 17+ [VERIFIED: `./gradlew` run] | — |

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + MockK `1.14.13` + `kotlinx-coroutines-test` `1.11.0` + Turbine `1.2.1` [VERIFIED: `gradle/libs.versions.toml:13-17`] |
| Config file | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) [VERIFIED: `app/build.gradle.kts:63-65`] |
| Quick run command | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.*"` |
| Full suite command | `./gradlew testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| SCHED-01 | `ScheduleWindowCalculator` bitmask, same-day & overnight `isInsideWindow()`, DST `ZonedDateTime` `nextTransition()` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.ScheduleWindowCalculatorTest"` | ❌ Wave 0 |
| SCHED-01 | `ScheduleSummaryFormatter` (`Seg–Sex`, `Sáb–Dom`, `Todos os dias`, custom days, overnight range) | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.schedule.ScheduleSummaryFormatterTest"` | ❌ Wave 0 |
| SCHED-01 | `AlarmEditorViewModel` schedule toggles, `07:00–09:00` default, `daysMask == 0` / `start == end` validation, immediate vs. deferred arming, `ScheduleAlarmManager` sync | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` | ✅ (extend existing) |
| SCHED-02 | `AlarmRepositoryImpl` `armBySchedule`, `disarmIfArmedBySchedule`, manual `setEnabled` / `disableAll` clearing `armedBySchedule` | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` | ✅ (extend existing) |
| SCHED-02 | `ScheduleAlarmManager` exact vs. inexact fallback (`canScheduleExactAlarms()`), cancellation, and `ScheduleReceiver` / `LocationServiceController` FGS `SecurityException` tap-to-start notification fallback | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.service.ScheduleAlarmManagerTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin` + targeted `--tests` for modified component
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** Full `./gradlew testDebugUnitTest` green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt` — covers `SCHED-01`, `SCHED-02` overnight & DST window math
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatterTest.kt` — covers `SCHED-01` `HomeScreen` summary formatting
- [ ] `app/src/test/java/dev/carloslira/cheguei/service/ScheduleAlarmManagerTest.kt` — covers `SCHED-02` `AlarmManager` exact/inexact scheduling & background FGS fallback

## Security Domain

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline local app |
| V3 Session Management | no | Offline local app |
| V4 Access Control | yes | `ScheduleReceiver` `android:exported="false"` (prevents external apps from spoofing schedule transitions); `PendingIntent.FLAG_IMMUTABLE` |
| V5 Input Validation | yes | Validate `scheduleStartMinutes in 0..1439`, `scheduleEndMinutes in 0..1439`, `start != end`, `daysMask != 0` when `scheduleEnabled == true` |
| V6 Cryptography | no | Not applicable to Phase 7 |

### Known Threat Patterns for Android Scheduling

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Exported `BroadcastReceiver` spoofing | Elevation of Privilege | `android:exported="false"` on `ScheduleReceiver` + validate `alarmId > 0L` |
| Mutable `PendingIntent` hijacking | Tampering | Always pass `PendingIntent.FLAG_IMMUTABLE` |

## Sources

### Primary (HIGH confidence)
- Context7 `/websites/developer_android_reference_kotlin_androidx_compose_material3` — `TimePickerDialog`, `TimePicker`, `rememberTimePickerState`
- In-repo files: `AlarmEntity.kt:29-38`, `LocationAlarm.kt:15-19`, `AlarmDao.kt:9-26`, `AlarmRepositoryImpl.kt:12-89`, `LocationServiceController.kt:17-50`, `MonitoringNotificationHelper.kt:33-241`, `AlarmEditorViewModel.kt:260-318`, `HomeScreen.kt:445-526`, `AndroidManifest.xml:1-45`, `gradle/libs.versions.toml:1-61`

### Secondary (MEDIUM confidence)
- Android Developers (`developer.android.com`) via WebSearch — `AlarmManager.setExactAndAllowWhileIdle()`, `canScheduleExactAlarms()`, `SCHEDULE_EXACT_ALARM`, `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`, and Android 14+ `ForegroundServiceStartNotAllowedException` / `foregroundServiceType="location"` background restrictions

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; verified against `gradle/libs.versions.toml` and Context7
- Architecture: HIGH — all decisions locked in `07-CONTEXT.md` and mapped directly to existing `Cheguei` classes
- Pitfalls: HIGH — Android 14+ FGS restriction, `canScheduleExactAlarms()`, overnight day-of-week, and `goAsync()` verified

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days — stable Android SDK APIs)
