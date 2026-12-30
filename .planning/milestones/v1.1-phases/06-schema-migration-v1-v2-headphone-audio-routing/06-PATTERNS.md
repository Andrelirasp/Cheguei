# Phase 6: Schema Migration v1→v2 & Headphone Audio Routing - Pattern Map

**Mapped:** 2026-12-29
**Files analyzed:** 16 (14 modified, 2 created)
**Analogs found:** 15 / 16

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt` | model | CRUD | Self (`LocationAlarm.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt` | model | CRUD | Self (`AlarmEntity.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt` | config | CRUD | Self (`ChegueiDatabase.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt` | config | CRUD | Self (`DatabaseModule.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` | service/repository | CRUD | Self (`AlarmRepositoryImpl.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` | model/state | request-response | Self (`AlarmEditorUiState.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` | controller/viewmodel | request-response | Self (`AlarmEditorViewModel.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` | component | event-driven | Self (`AlarmEditorSheet.kt`) | exact |
| `app/src/main/res/values/strings.xml` | config/resource | static | Self (`strings.xml`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` | service | event-driven | Self (`AlarmAudioController.kt`) | exact |
| `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` | service | event-driven | Self (`LocationMonitorService.kt`) | exact |
| `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` | test | CRUD | Self (`AlarmRepositoryImplTest.kt`) | exact |
| `app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt` | test | event-driven | Self (`AlarmEditorViewModelTest.kt`) | exact |
| `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` | test | event-driven | Self (`AlarmAudioControllerTest.kt`) | exact |
| `app/src/test/java/dev/carloslira/cheguei/data/local/ChegueiDatabaseMigrationTest.kt` | test | CRUD | `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` | role-match |
| `app/src/main/res/raw/alarm_harmonic_loop.wav` | asset/resource | file-I/O | None (`res/raw/` does not exist yet) | none |

---

## Pattern Assignments

### `app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt` (model, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt`

**Core Pattern (lines 3-15):** Pure Kotlin `data class` with default values for optional/new fields so existing callers and tests remain source-compatible:
```kotlin
data class LocationAlarm(
    val id: Long = 0L,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Int,
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    val isEnabled: Boolean = true,
    val gradualVolume: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)
```
Add `val headphoneOnly: Boolean = false` plus the 5 `SCHED-01` metadata fields (`scheduleEnabled: Boolean = false`, `scheduleDaysMask: Int = 0`, `scheduleStartMinutes: Int = 0`, `scheduleEndMinutes: Int = 0`, `armedBySchedule: Boolean = false`) with Kotlin defaults.

---

### `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt` (model, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt`

**Imports & Annotations Pattern (lines 1-28):** Multi-word columns always use explicit snake_case `@ColumnInfo(name = "...")` with Kotlin defaults:
```kotlin
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.carloslira.cheguei.domain.model.TriggerMode

@Entity(tableName = "location_alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val label: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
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
)
```
Match snake_case names character-for-character with `MIGRATION_1_2`: `headphone_only`, `schedule_enabled`, `schedule_days_mask`, `schedule_start_minutes`, `schedule_end_minutes`, `armed_by_schedule`.

---

### `app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt` (config, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt`

**Database Config Pattern (lines 7-15):**
```kotlin
@Database(
    entities = [AlarmEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ChegueiDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
}
```
Bump `version = 2` (keeping `exportSchema = true` so KSP exports `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json`) and define `MIGRATION_1_2 = object : Migration(1, 2) { ... }` in `ChegueiDatabase` companion object (or adjacent `Migrations.kt`).

---

### `app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt` (config, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt`

**Database Builder Pattern (lines 18-29):**
```kotlin
    @Provides
    @Singleton
    fun provideChegueiDatabase(
        @ApplicationContext context: Context,
    ): ChegueiDatabase = Room.databaseBuilder(
        context,
        ChegueiDatabase::class.java,
        "cheguei.db",
    ).build()
```
Attach `.addMigrations(ChegueiDatabase.MIGRATION_1_2)` before `.build()`. Never call `fallbackToDestructiveMigration()`.

---

### `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt` (service/repository, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt`

**Mapper Pattern (lines 51-77):** Bidirectional extension functions `AlarmEntity.toDomain()` and `LocationAlarm.toEntity()` map every field 1:1:
```kotlin
private fun AlarmEntity.toDomain(): LocationAlarm = LocationAlarm(
    id = id,
    label = label,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    triggerMode = triggerMode,
    isEnabled = isEnabled,
    gradualVolume = gradualVolume,
    vibrationEnabled = vibrationEnabled,
    createdAt = createdAt,
)

private fun LocationAlarm.toEntity(): AlarmEntity = AlarmEntity(
    id = id,
    label = label,
    address = address,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    triggerMode = triggerMode,
    isEnabled = isEnabled,
    gradualVolume = gradualVolume,
    vibrationEnabled = vibrationEnabled,
    createdAt = createdAt,
)
```
Extend both `toDomain()` and `toEntity()` with `headphoneOnly` and the 5 schedule fields.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt` (model/state, request-response)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt`

**State Fields Pattern (lines 24-27):**
```kotlin
    val triggerMode: TriggerMode = TriggerMode.ENTER,
    val gradualVolume: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val isEnabled: Boolean = true,
```
Add `val headphoneOnly: Boolean = false` right alongside `gradualVolume` and `vibrationEnabled`.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt` (controller/viewmodel, request-response)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt`

**Edit Hydration Pattern (lines 110-130):**
```kotlin
                is EditorTarget.Edit -> {
                    val alarm = alarmRepository.getById(target.alarmId) ?: return@launch
                    _uiState.value = AlarmEditorUiState(
                        alarmId = alarm.id,
                        label = alarm.label.take(AlarmEditorUiState.MAX_LABEL_LENGTH),
                        address = alarm.address.take(AlarmEditorUiState.MAX_ADDRESS_LENGTH),
                        latitude = alarm.latitude,
                        longitude = alarm.longitude,
                        radiusMeters = alarm.radiusMeters.coerceIn(
                            AlarmEditorUiState.MIN_RADIUS_METERS,
                            AlarmEditorUiState.MAX_RADIUS_METERS,
                        ),
                        triggerMode = alarm.triggerMode,
                        gradualVolume = alarm.gradualVolume,
                        vibrationEnabled = alarm.vibrationEnabled,
                        isEnabled = alarm.isEnabled,
                        createdAt = alarm.createdAt,
                        hasLocationPermission = hasPermission,
                    )
                }
```
**Toggle Handler Pattern (lines 212-222):**
```kotlin
    fun onGradualVolumeChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(gradualVolume = enabled)
        }
    }

    fun onVibrationChanged(enabled: Boolean) {
        _uiState.update {
            it.copy(vibrationEnabled = enabled)
        }
    }
```
**Save Mapping Pattern (lines 239-256):** Copy `headphoneOnly = current.headphoneOnly` into `LocationAlarm(...)` inside `onSaveClick(...)`, and preserve existing schedule fields when editing an existing alarm if needed (or rely on repository/entity defaults for new alarms).

---

### `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt` (component, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt`

**Switch Placement Pattern (lines 401-411):**
```kotlin
            EditorSwitchRow(
                label = stringResource(R.string.editor_gradual_volume),
                checked = uiState.gradualVolume,
                onCheckedChange = viewModel::onGradualVolumeChanged,
            )

            EditorSwitchRow(
                label = stringResource(R.string.editor_vibration),
                checked = uiState.vibrationEnabled,
                onCheckedChange = viewModel::onVibrationChanged,
            )
```
**Switch Row Composable Pattern (lines 511-532):**
```kotlin
@Composable
private fun EditorSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
```
Extend `EditorSwitchRow` with an optional `subtitle: String? = null` parameter; when non-null, render `Column(modifier = Modifier.weight(1f).padding(end = 12.dp))` containing the `bodyLarge` title and a `bodySmall` (`MaterialTheme.colorScheme.onSurfaceVariant`) subtitle *"Se o fone desconectar, toca no alto-falante"*.

---

### `app/src/main/res/values/strings.xml` (config/resource, static)

**Analog:** `app/src/main/res/values/strings.xml`

**Editor Strings Pattern (lines 28-30):**
```xml
    <string name="editor_gradual_volume">Som gradual</string>
    <string name="editor_vibration">Vibração</string>
```
Add `editor_headphone_only` (*"Tocar só no fone"*) and `editor_headphone_only_subtitle` (*"Se o fone desconectar, toca no alto-falante"*) right after `editor_vibration`.

---

### `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` (service, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt`

**Testable Dependency-Injection Pattern (lines 31-58):** Internal constructor takes interfaces (`AudioPlayerFactory`, `VibratorDriver`, `fadeDispatcher`) while `@Inject constructor(@ApplicationContext context: Context)` wires Android implementations:
```kotlin
@Singleton
class AlarmAudioController internal constructor(
    private val audioPlayerFactory: AudioPlayerFactory,
    private val vibratorDriver: VibratorDriver,
    fadeDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    @Inject
    constructor(@ApplicationContext context: Context) : this(
        audioPlayerFactory = AndroidAudioPlayerFactory(context.applicationContext),
        vibratorDriver = AndroidVibratorDriver(context.applicationContext),
        fadeDispatcher = Dispatchers.Main.immediate,
    )

    internal interface AudioPlayer {
        fun start(initialVolume: Float): Boolean
        fun setVolume(volume: Float)
        fun stopAndRelease()
    }
```
**Fade-In Coroutine Pattern (lines 80-89):**
```kotlin
        if (gradualVolume && started) {
            fadeJob = scope.launch {
                val stepDelayMs = FADE_DURATION_MS / FADE_STEPS
                for (step in 1..FADE_STEPS) {
                    delay(stepDelayMs)
                    val fraction = step / FADE_STEPS.toFloat()
                    val volume = START_VOLUME + ((TARGET_VOLUME - START_VOLUME) * fraction)
                    activePlayer?.setVolume(volume.coerceIn(START_VOLUME, TARGET_VOLUME))
                }
            }
        }
```
**MediaPlayer & Ringtone Pattern (lines 116-143, 161-183):**
- Keep `AudioAttributes.USAGE_ALARM` + `AudioAttributes.CONTENT_TYPE_SONIFICATION` + `AudioManager.AUDIOFOCUS_GAIN_TRANSIENT`.
- Extend `AudioPlayer` with `preferredDeviceId: Int?` on `start(...)` and `clearPreferredDevice()`.
- Add `AudioDeviceMonitor` internal interface (`findConnectedHeadphoneId(): Int?`, `registerDisconnectCallback(deviceId: Int, onDisconnected: () -> Unit)`, `unregisterDisconnectCallback()`).
- In `AndroidAudioPlayer.start(...)`: when `headphoneOnly == true` and system URIs fail in `MediaPlayer`, skip `startWithRingtone(...)` and fall back to `R.raw.alarm_harmonic_loop` via `context.resources.openRawResourceFd(R.raw.alarm_harmonic_loop)` in `MediaPlayer` with `setPreferredDevice(...)` (guarded by `Build.VERSION.SDK_INT >= Build.VERSION_CODES.P`).
- Keep default `headphoneOnly: Boolean = false` on `start(gradualVolume: Boolean, vibrationEnabled: Boolean, headphoneOnly: Boolean = false)` so existing callers/tests remain compatible.

---

### `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt` (service, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/service/LocationMonitorService.kt`

**Trigger Audio Invocation (lines 281-284):**
```kotlin
            alarmAudioController.start(
                gradualVolume = firstTriggered.gradualVolume,
                vibrationEnabled = firstTriggered.vibrationEnabled,
            )
```
Pass `headphoneOnly = firstTriggered.headphoneOnly`.

---

### `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` (test, event-driven)

**Analog:** `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt`

**Fake + StandardTestDispatcher Pattern (lines 16-86):**
```kotlin
    private class FakeAudioPlayer : AlarmAudioController.AudioPlayer {
        val volumes = mutableListOf<Float>()
        var started = false
        var stopped = false
...
    @Test
    fun `start with gradualVolume true ramps from 0_1f to 1_0f in 30 steps over 6000ms and starts vibration`() =
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val playerFactory = FakeAudioPlayerFactory()
            val vibrator = FakeVibratorDriver()
            val controller = AlarmAudioController(
                audioPlayerFactory = playerFactory,
                vibratorDriver = vibrator,
                fadeDispatcher = dispatcher,
            )
```
Extend `FakeAudioPlayer` with `preferredDeviceId` / `clearedPreferredDevice` tracking and add `FakeAudioDeviceMonitor` to test:
1. Connected headphone routing (`headphoneOnly = true` passes headphone ID).
2. Immediate speaker fallback when no headphone is connected (`preferredDeviceId == null`, 6s fade-in + vibration).
3. `AudioDeviceCallback` disconnect mid-alarm (`clearPreferredDevice()`, vibration preserved, 3s ramp when volume near peak, callback unregistered on `stop()`).

---

### `app/src/test/java/dev/carloslira/cheguei/data/local/ChegueiDatabaseMigrationTest.kt` (test, CRUD)

**Analog:** `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt`

**MockK + JUnit 4 Pattern (lines 1-30 of `AlarmRepositoryImplTest.kt`):**
```kotlin
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
```
Use `mockk<SupportSQLiteDatabase>(relaxed = true)` to verify `ChegueiDatabase.MIGRATION_1_2.startVersion == 1`, `endVersion == 2`, and that `migrate(db)` executes all 6 `ALTER TABLE location_alarms ADD COLUMN ... NOT NULL DEFAULT 0` statements in order.

---

### `app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt` & `AlarmEditorViewModelTest.kt` (test, CRUD / event-driven)

**Analog:** Self (`AlarmRepositoryImplTest.kt`, `AlarmEditorViewModelTest.kt`)

Add assertions covering `headphoneOnly` mapping (`AlarmEntity` ↔ `LocationAlarm`), `onHeadphoneOnlyChanged(true)`, `openFor(EditorTarget.Edit(...))` hydration, and `onSaveClick(...)` persisting `headphoneOnly = true` without requiring connected headphones.

---

## Shared Patterns

### Non-Destructive Room Migration & Snake-Case Columns
**Source:** `app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt` (lines 14-27), `ChegueiDatabase.kt` (lines 7-15), `DatabaseModule.kt` (lines 20-28)
**Apply to:** `AlarmEntity.kt`, `ChegueiDatabase.kt`, `DatabaseModule.kt`, `LocationAlarm.kt`, `AlarmRepositoryImpl.kt`
- All multi-word Room columns use snake_case `@ColumnInfo(name = "...")` matching `MIGRATION_1_2` SQL (`INTEGER NOT NULL DEFAULT 0`).
- `exportSchema = true` must remain enabled; never use `fallbackToDestructiveMigration()`.

### Testable Service Abstraction (`@Inject` + `internal constructor`)
**Source:** `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` (lines 31-58) & `AlarmEditorViewModel.kt` (lines 30-59)
**Apply to:** `AlarmAudioController.kt`, `AlarmAudioControllerTest.kt`
- Android framework dependencies (`MediaPlayer`, `AudioManager`, `AudioDeviceCallback`, `VibratorManager`) stay behind `internal interface` seams so JVM unit tests run with `StandardTestDispatcher` and fakes without Robolectric.

### `USAGE_ALARM` Audio Focus & Fade-In Guardrail
**Source:** `app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt` (lines 125-136, 80-89)
**Apply to:** `AlarmAudioController.kt`
- Always use `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION` + `AUDIOFOCUS_GAIN_TRANSIENT`.
- Never use `android.media.Ringtone` when `headphoneOnly == true` (it lacks `AudioRouting.setPreferredDevice()`).

---

## No Analog Found

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `app/src/main/res/raw/alarm_harmonic_loop.wav` | asset/resource | file-I/O | No `app/src/main/res/raw/` directory exists in the repo yet; generate a 16-bit PCM mono WAV loop using Python stdlib (`wave` + `math` + `struct`) per `06-RESEARCH.md`. |

## Metadata

**Analog search scope:** `app/src/main/java/dev/carloslira/cheguei/`, `app/src/test/java/dev/carloslira/cheguei/`, `app/src/main/res/`
**Files scanned:** 55 tracked Kotlin files + `strings.xml`
**Pattern extraction date:** 2026-12-29
