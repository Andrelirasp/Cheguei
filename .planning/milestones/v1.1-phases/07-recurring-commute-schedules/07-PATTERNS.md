# Phase 07: Recurring Commute Schedules - Pattern Map

**Mapped:** 2026-12-29
**Files analyzed:** 21
**Analogs found:** 20 / 21

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt` | utility | transform | `app/src/main/java/dev/carloslira/cheguei/domain/location/PollingPolicy.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatter.kt` | utility | transform | `app/src/main/java/dev/carloslira/cheguei/domain/geo/DistanceFormat.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/service/ScheduleAlarmManager.kt` | service | event-driven | `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt` | receiver | event-driven | `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` | role-match |
| `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` | dao | CRUD | `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt` | repository | CRUD | `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` | repository | CRUD | `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` | service | event-driven | `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` | service | event-driven | `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` | model | state | `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` | viewmodel | CRUD | `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` | component | UI | `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | component | UI | `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | exact (modify in place) |
| `app/src/main/java/dev/carloslira/cheguei/MainActivity.kt` | activity | event-driven | `app/src/main/java/dev/carloslira/cheguei/MainActivity.kt` | exact (modify in place) |
| `app/src/main/AndroidManifest.xml` | config | manifest | `app/src/main/AndroidManifest.xml` | exact (modify in place) |
| `app/src/main/res/values/strings.xml` | config | resources | `app/src/main/res/values/strings.xml` | exact (modify in place) |
| `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculatorTest.kt` | test | transform | `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` | exact |
| `app/src/test/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatterTest.kt` | test | transform | `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` | exact |
| `app/src/test/java/dev/carloslira/cheguei/service/ScheduleAlarmManagerTest.kt` | test | event-driven | `app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt` | exact |
| `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` | test | state | `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` | exact (modify in place) |
| `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` | test | CRUD | `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` | exact (modify in place) |

## Pattern Assignments

### `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleWindowCalculator.kt` (utility, transform)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/domain/location/PollingPolicy.kt`

**Imports & DI pattern** (`PollingPolicy.kt` lines 1-9, 36-38):
```kotlin
package dev.carloslira.cheguei.domain.location

import com.google.android.gms.location.Priority
import dev.carloslira.cheguei.domain.geo.GeoUtils
import dev.carloslira.cheguei.domain.model.LocationAlarm
import dev.carloslira.cheguei.domain.model.TriggerMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PollingPolicy @Inject constructor() {
```

**Constants & pure-Kotlin calculation pattern** (`PollingPolicy.kt` lines 83-87):
- Keep pure Kotlin + `java.time` (`DayOfWeek`, `ZonedDateTime`, `LocalDate`, `ZoneId`) with zero Android framework dependencies so JVM unit tests run fast without Robolectric.
- Expose `companion object` constants for bitmasks (`MONDAY..SUNDAY`, `WEEKDAYS_MASK`, `WEEKENDS_MASK`, `ALL_DAYS_MASK`).

---

### `app/src/main/java/dev/carloslira/cheguei/domain/schedule/ScheduleSummaryFormatter.kt` (utility, transform)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/domain/geo/DistanceFormat.kt`

**Pure formatting function pattern** (`DistanceFormat.kt` lines 1-13):
```kotlin
package dev.carloslira.cheguei.domain.geo

import java.util.Locale
import kotlin.math.roundToInt

fun formatDistance(meters: Float): String {
    val safeMeters = meters.coerceAtLeast(0f)
    return if (safeMeters < 1000f) {
        "${safeMeters.roundToInt()} m"
    } else {
        String.format(Locale.US, "%.1f km", safeMeters / 1000f)
    }
}
```
- Provide pure Kotlin functions (`formatScheduleSummary(daysMask, startMinutes, endMinutes)` and `formatMinutes(minutes)`) returning `"Seg–Sex · 07:00–09:00"` / `"Sáb–Dom · 22:00–02:00"`.

---

### `app/src/main/java/dev/carloslira/cheguei/service/ScheduleAlarmManager.kt` (service, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt`

**Testable `@Singleton` constructor + `@Inject` delegation pattern** (`LocationServiceController.kt` lines 15-40):
```kotlin
@Singleton
class LocationServiceController internal constructor(
    private val hasLocationPermission: () -> Boolean,
    private val startForegroundMonitoringService: () -> Unit,
    private val stopMonitoringService: () -> Unit,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        hasLocationPermission = { ... },
        startForegroundMonitoringService = { ... },
        stopMonitoringService = { ... },
    )
```
- Use this exact `internal constructor(...)` + `@Inject constructor(@ApplicationContext context: Context, ...)` pattern so `ScheduleAlarmManagerTest` can inject lambdas/mocks for `canScheduleExactAlarms`, `setExactAndAllowWhileIdle`, `setAndAllowWhileIdle`, and `cancel` without Robolectric.

---

### `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt` (receiver, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` (Hilt service entry point + `CoroutineScope(SupervisorJob() + Dispatchers.IO)`)

**Hilt `@AndroidEntryPoint` + `goAsync()` pattern**:
- Annotate `class ScheduleReceiver : BroadcastReceiver()` with `@AndroidEntryPoint` and `@Inject lateinit var` for `alarmRepository`, `scheduleAlarmManager`, `locationServiceController`, `monitoringNotificationHelper`.
- Guard `onReceive()` with `val pendingResult = goAsync()` and `CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { try { withTimeoutOrNull(8_000L) { ... } } finally { pendingResult.finish() } }`.
- Match `LocationMonitorService.kt` action constants (`const val ACTION_SCHEDULE_TRANSITION = "dev.carloslira.cheguei.action.SCHEDULE_TRANSITION"`).

---

### `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` (dao, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` (lines 1-27)

**Room `@Query` mutation pattern** (`AlarmDao.kt` lines 18-23):
```kotlin
    @Query("UPDATE location_alarms SET is_enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE location_alarms SET is_enabled = 0 WHERE is_enabled = 1")
    suspend fun disableAll()
```
- Update `setEnabled` to `UPDATE location_alarms SET is_enabled = :enabled, armed_by_schedule = 0 WHERE id = :id`.
- Update `disableAll` to `UPDATE location_alarms SET is_enabled = 0, armed_by_schedule = 0 WHERE is_enabled = 1`.
- Add `armBySchedule(id: Long)` (`SET is_enabled = 1, armed_by_schedule = 1 WHERE id = :id`) and `disarmIfArmedBySchedule(id: Long)` (`SET is_enabled = 0, armed_by_schedule = 0 WHERE id = :id AND armed_by_schedule = 1`).
- Add `getScheduledAlarms(): List<AlarmEntity>` (`SELECT * FROM location_alarms WHERE schedule_enabled = 1`).

---

### `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepository.kt` & `AlarmRepositoryImpl.kt` (repository, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` (lines 12-55)

**Entity mapping & delegation pattern** (`AlarmRepositoryImpl.kt` lines 42-50, 53-89):
- `AlarmRepositoryImpl` already maps `scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule` in both `toDomain()` and `toEntity()`.
- Add `armBySchedule(id: Long)`, `disarmIfArmedBySchedule(id: Long)`, and `getScheduledAlarms(): List<LocationAlarm>` delegating directly to `alarmDao`.

---

### `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` (service, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` (lines 43-50)

**Permission-checked service start pattern**:
```kotlin
    fun syncMonitoring(hasActiveAlarms: Boolean) {
        if (hasActiveAlarms) {
            if (hasLocationPermission()) {
                startForegroundMonitoringService()
            }
        } else {
            stopMonitoringService()
        }
    }
```
- Add `tryStartMonitoringFromSchedule(): Boolean` that checks `hasLocationPermission()` and wraps `startForegroundMonitoringService()` in `try { ...; true } catch (_: SecurityException) { false } catch (_: IllegalStateException) { false }` (handles `ForegroundServiceStartNotAllowedException`, which extends `IllegalStateException` on API 31+).

---

### `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` (service, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/MonitoringNotificationHelper.kt` (lines 112-149, 179-189)

**High-priority notification + `createOpenAppPendingIntent()` pattern** (`MonitoringNotificationHelper.kt` lines 131-145, 179-189):
```kotlin
        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ARRIVAL_ALARM)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(...)
            .setContentText(...)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            ...
```
- Reuse `canPostNotifications()`, `ensureChannels()`, and `createOpenAppPendingIntent()` to add `showScheduleTapToStartNotification(alarmLabel: String)` and `cancelScheduleTapToStartNotification()` with a dedicated notification ID (e.g., `NOTIFICATION_ID_SCHEDULE_TAP_TO_START = 1002`) and `setAutoCancel(true)`.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` & `AlarmEditorViewModel.kt` (model/viewmodel, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` (lines 250-325)

**Validation & state update pattern** (`AlarmEditorViewModel.kt` lines 264-273, 303-317):
```kotlin
        val sanitizedLabel = current.label.trim().take(AlarmEditorUiState.MAX_LABEL_LENGTH)
        if (sanitizedLabel.isEmpty()) {
            _uiState.update { it.copy(labelError = true) }
            return
        }
```
```kotlin
        _uiState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            try {
                alarmRepository.upsert(alarm)
                val hasActiveAlarms = finalEnabled ||
                    alarmRepository.observeAlarms().firstOrNull().orEmpty()
                        .any { it.id != current.alarmId && it.isEnabled }
                locationServiceController.syncMonitoring(hasActiveAlarms)
                onSaved()
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
```
- Extend `AlarmEditorUiState` with `scheduleDaysError: Boolean = false` and `scheduleTimeError: Boolean = false` (mirroring `labelError: Boolean = false`), plus `DEFAULT_SCHEDULE_START_MINUTES = 7 * 60` (`420`) and `DEFAULT_SCHEDULE_END_MINUTES = 9 * 60` (`540`).
- In `AlarmEditorViewModel`: inject `ScheduleAlarmManager` and `ScheduleWindowCalculator`; when `onScheduleEnabledChanged(true)` is called and both start & end are `0`, initialize to `420..540` (and `WEEKDAYS_MASK` if `daysMask == 0` or validate). In `onSaveClick`: validate `daysMask != 0` and `startMinutes != endMinutes`, compute `isInsideWindow(now)` to set `isEnabled` and `armedBySchedule` per D-03, and call `scheduleAlarmManager.scheduleForAlarm(savedAlarm)` / `cancelForAlarm(alarmId)` after `upsert`/`deleteById`.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` (component, UI)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` (lines 401-420, 518-555)

**Switch row & M3 Dark Mode styling pattern** (`AlarmEditorSheet.kt` lines 401-418, 518-554):
```kotlin
            EditorSwitchRow(
                label = stringResource(R.string.editor_headphone_only),
                subtitle = stringResource(R.string.editor_headphone_only_subtitle),
                checked = uiState.headphoneOnly,
                onCheckedChange = viewModel::onHeadphoneOnlyChanged,
            )
```
- Add *"Repetir por horário"* `EditorSwitchRow`, expanded via `AnimatedVisibility(visible = uiState.scheduleEnabled)` containing quick preset `FilterChip`s (*Seg–Sex*, *Fins de semana*), 7 weekday toggle chips (`S T Q Q S S D`), *Início* / *Fim* outlined buttons opening Material 3 `TimePickerDialog` + `TimePicker(is24Hour = true)`, and inline error `Text`s (`color = MaterialTheme.colorScheme.error`) when `scheduleDaysError` or `scheduleTimeError` is true.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` (component, UI)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` (lines 440-521)

**Alarm card metadata line pattern** (`HomeScreen.kt` lines 505-513):
```kotlin
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.home_alarm_radius,
                        formatDistance(alarm.radiusMeters.toFloat()),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
```
- Inside `AlarmListItem` `Column`, when `alarm.scheduleEnabled`, render a discrete `labelSmall` line (`ScheduleSummaryFormatter.format(alarm.scheduleDaysMask, alarm.scheduleStartMinutes, alarm.scheduleEndMinutes)`) right below or alongside the radius line with `color = MaterialTheme.colorScheme.onSurfaceVariant`.

---

### `app/src/main/java/dev/carloslira/cheguei/MainActivity.kt` (activity, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/MainActivity.kt` (lines 1-27)

**Hilt `@AndroidEntryPoint` lifecycle sync**:
- Inject `AlarmRepository`, `LocationServiceController`, and `MonitoringNotificationHelper` via `@Inject lateinit var`.
- Override `onStart()`, cancel any pending tap-to-start notification, and launch on `lifecycleScope` to check `alarmRepository.observeAlarms().firstOrNull().orEmpty().any { it.isEnabled }` and call `locationServiceController.syncMonitoring(hasEnabledAlarms)`.

---

### Test Files

**Analogs:**
- `app/src/test/java/dev/carloslira/cheguei/domain/location/PollingPolicyTest.kt` (for `ScheduleWindowCalculatorTest.kt` and `ScheduleSummaryFormatterTest.kt`) — direct JUnit 4 assertions on pure Kotlin objects/functions without mocks or Android dependencies.
- `app/src/test/java/dev/carloslira/cheguei/service/MonitoringNotificationHelperTest.kt` (for `ScheduleAlarmManagerTest.kt`) — MockK `mockk<Context>(relaxed = true)` + JUnit 4 assertions.
- `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` — `mockk<AlarmDao>(relaxed = true)` + `runTest` + `coVerify`.
- `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` — `StandardTestDispatcher`, `Dispatchers.setMain(testDispatcher)`, `mockk(relaxed = true)`, `runTest`, `advanceUntilIdle()`.

## Shared Patterns

### Hilt Constructor Injection + Pure Internal Constructor for Testing
**Source:** `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` (lines 15-40)
**Apply to:** `ScheduleAlarmManager.kt`, `AlarmEditorViewModel.kt`, `ScheduleWindowCalculator.kt`
- Provide an `internal constructor(...)` accepting pure interfaces/lambdas (such as `clock: () -> ZonedDateTime` or `canScheduleExactAlarms: () -> Boolean`) and a `@Inject constructor(...)` delegating to Android system services.

### Manual-Stop Clearing `armed_by_schedule`
**Source:** `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmDao.kt` (lines 18-23)
**Apply to:** `AlarmDao.kt` (`setEnabled`, `disableAll`), `HomeViewModel.onToggleAlarm`, `LocationMonitorService.ACTION_STOP_MONITORING`, `AlarmTriggerViewModel.dismissAlarm`
- Every user-initiated enable/disable/stop path calls `setEnabled` or `disableAll`, which atomically sets `armed_by_schedule = 0`, ensuring `disarmIfArmedBySchedule` at window end never overrides manual user intent.

### Android 14+ Foreground Service Start Safety
**Source:** `app/src/main/java/dev/carloslira/cheguei/service/LocationServiceController.kt` (lines 43-50)
**Apply to:** `LocationServiceController.kt`, `ScheduleReceiver.kt`, `MonitoringNotificationHelper.kt`, `MainActivity.kt`
- Never add `ACCESS_BACKGROUND_LOCATION`. Catch `SecurityException` / `IllegalStateException` (`ForegroundServiceStartNotAllowedException`) when starting `LocationMonitorService` from `ScheduleReceiver`, keep `armed_by_schedule = 1` in Room, and post the tap-to-start notification launching `MainActivity`.

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `app/src/main/java/dev/carloslira/cheguei/service/ScheduleReceiver.kt` | receiver | event-driven | First `BroadcastReceiver` in codebase; use `LocationMonitorService.kt` for Hilt/coroutine patterns and Android `goAsync()` pattern from `07-RESEARCH.md`. |

## Metadata

**Analog search scope:** `app/src/main/java/dev/carloslira/cheguei/`, `app/src/test/java/dev/carloslira/cheguei/`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`
**Files scanned:** 16
**Pattern extraction date:** 2026-12-29
