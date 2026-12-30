# Phase 08: GitHub Releases In-App Auto-Update - Pattern Map

**Mapped:** 2026-12-29
**Files analyzed:** 13
**Analogs found:** 10 / 13

## File Classification

| New/Modified File | Role | Data Flow | Closest Analog | Match Quality |
|-------------------|------|-----------|----------------|---------------|
| `app/src/main/java/dev/carloslira/cheguei/domain/update/SemVer.kt` | utility | transform | `app/src/main/java/dev/carloslira/cheguei/domain/geo/DistanceFormat.kt` | role-match |
| `app/src/main/java/dev/carloslira/cheguei/domain/update/ChecksumVerifier.kt` | utility | file-I/O | `app/src/main/java/dev/carloslira/cheguei/data/geo/ReverseGeocoder.kt` | data-flow-match |
| `app/src/main/java/dev/carloslira/cheguei/data/update/GitHubReleaseClient.kt` | service | request-response / file-I/O | `app/src/main/java/dev/carloslira/cheguei/data/geo/ReverseGeocoder.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` | store | CRUD | `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` | model | state | `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` | viewmodel | state / event-driven | `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | component | event-driven | `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | exact |
| `app/src/main/java/dev/carloslira/cheguei/ui/update/UpdateDialog.kt` | component | event-driven | `app/src/main/java/dev/carloslira/cheguei/ui/permissions/MonitoringPermissions.kt` | exact |
| `app/src/main/AndroidManifest.xml` | config | config | `app/src/main/AndroidManifest.xml` | exact |
| `app/src/main/res/xml/file_paths.xml` | config | config | *None* | no-analog |
| `app/src/main/res/values/strings.xml` | config | config | `app/src/main/res/values/strings.xml` | exact |
| `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` | test | unit-test | `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` | exact |
| `app/src/test/java/dev/carloslira/cheguei/data/update/GitHubReleaseClientTest.kt` | test | unit-test | `app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt` | exact |

## Pattern Assignments

### `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` (store, CRUD)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt`

**Imports & Hilt Singleton pattern** (lines 1-16):
```kotlin
package dev.carloslira.cheguei.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
```

**Flow getter + suspend setter pattern** (lines 21-38):
```kotlin
    val batteryPromptDismissed: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_BATTERY_PROMPT_DISMISSED] ?: false
    }

    suspend fun setBatteryPromptDismissed(dismissed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BATTERY_PROMPT_DISMISSED] = dismissed
        }
    }
```

**Keys companion object pattern** (lines 40-45):
```kotlin
    companion object {
        private val KEY_DEFAULT_RADIUS_METERS = intPreferencesKey("default_radius_meters")
        private val KEY_BATTERY_PROMPT_DISMISSED = booleanPreferencesKey("battery_prompt_dismissed")
        private val KEY_GRADUAL_VOLUME_DEFAULT = booleanPreferencesKey("gradual_volume_default")
        private val KEY_VIBRATION_DEFAULT = booleanPreferencesKey("vibration_default")
    }
```
- Add `longPreferencesKey("last_update_check_at_ms")` (default `0L`) and `stringPreferencesKey("dismissed_update_version")` (default `null` / `""`), with matching `Flow` properties and `suspend fun` setters.
- `DataStore<Preferences>` is already provided as a `@Singleton` in `app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt` (lines 36-41) using `"cheguei_preferences"`.

---

### `app/src/main/java/dev/carloslira/cheguei/data/update/GitHubReleaseClient.kt` (service, request-response / file-I/O)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/data/geo/ReverseGeocoder.kt`

**Dual-constructor Hilt + unit-test pattern** (lines 24-36):
```kotlin
@Singleton
class ReverseGeocoder internal constructor(
    private val isGeocoderPresent: () -> Boolean,
    private val lookupAddress: suspend (Double, Double) -> Address?,
    private val lookupByName: suspend (String, Int) -> List<Address> = { _, _ -> emptyList() },
) {

    @Inject
    constructor(@ApplicationContext context: Context) : this(
        isGeocoderPresent = { Geocoder.isPresent() },
        lookupAddress = { lat, lng -> platformLookup(context, lat, lng) },
        lookupByName = { query, maxResults -> platformSearch(context, query, maxResults) },
    )
```

**Timeout, CancellationException rethrow, and `Dispatchers.IO` pattern** (lines 38-51, 118-127):
```kotlin
        val address = withTimeoutOrNull(GEOCODE_TIMEOUT_MS) {
            try {
                lookupAddress(lat, lng)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } ?: return null
```
- Use `@Singleton` with `internal constructor(...)` accepting injectable `clockMs: () -> Long` / HTTP transport or `Context` so `GitHubReleaseClient` can be unit-tested on JVM without Robolectric or real network calls.
- If introducing an interface (e.g., `AppUpdateRepository`), bind it in `app/src/main/java/dev/carloslira/cheguei/di/RepositoryModule.kt` using `@Module @InstallIn(SingletonComponent::class)` with `@Binds @Singleton` (lines 10-16).

---

### `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` & `HomeUiState.kt` (viewmodel & model)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` & `HomeUiState.kt`

**Testable `@HiltViewModel` constructor pattern** (lines 27-53):
```kotlin
@HiltViewModel
class HomeViewModel internal constructor(
    private val alarmRepository: AlarmRepository,
    monitorStateHolder: MonitorStateHolder,
    private val preferencesDataStore: PreferencesDataStore,
    private val locationServiceController: LocationServiceController,
    private val isIgnoringBatteryOptimizationsProvider: () -> Boolean,
    private val canUseFullScreenIntentProvider: () -> Boolean = { true },
) : ViewModel() {

    @Inject
    constructor(
        alarmRepository: AlarmRepository,
        monitorStateHolder: MonitorStateHolder,
        preferencesDataStore: PreferencesDataStore,
        locationServiceController: LocationServiceController,
        @ApplicationContext context: Context,
    ) : this(
        alarmRepository = alarmRepository,
        monitorStateHolder = monitorStateHolder,
        preferencesDataStore = preferencesDataStore,
        locationServiceController = locationServiceController,
        isIgnoringBatteryOptimizationsProvider = {
            readIsIgnoringBatteryOptimizations(context)
        },
        canUseFullScreenIntentProvider = {
            readCanUseFullScreenIntent(context)
        },
    )
```

**Reactive `combine` + `stateIn` pattern** (lines 72-93):
```kotlin
    val uiState: StateFlow<HomeUiState> = combine(
        alarmRepository.observeAlarms(),
        monitorStateHolder.state,
        _editorTarget,
        bannerPermissionsFlow,
    ) { alarms, monitorState, editorTarget, permissions ->
        ...
        HomeUiState(...)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )
```
- Note: Kotlin's `combine` supports up to 5 flows cleanly; group related flows into a private `data class` (like `BannerPermissions` at lines 127-131) before combining into `uiState`.
- Add `canRequestPackageInstallsProvider: () -> Boolean = { true }` (reading `context.packageManager.canRequestPackageInstalls()`) and refresh it in `refreshPermissionAndBatteryStatus()` (lines 95-98) on `ON_RESUME`.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` (component, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt`

**`ON_RESUME` lifecycle observer pattern** (lines 113-123):
```kotlin
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionAndBatteryStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
```

**Top-bar header pattern** (lines 166-197):
```kotlin
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                if (BuildConfig.DEBUG) {
                    AssistChip( ... )
                }
            }
```
- Place the update `IconButton` (with `BadgedBox` / `Badge` when an update is available) in a trailing `Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp))` alongside the `BuildConfig.DEBUG` `AssistChip`.

**Non-blocking banner pattern** (`BatteryOptimizationBanner`, lines 352-422):
```kotlin
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.battery_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismissClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.battery_banner_dismiss),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.battery_banner_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            FilledTonalButton(
                onClick = onConfigureClick,
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(text = stringResource(R.string.battery_banner_configure))
            }
        }
    }
```

**Settings intent fallback pattern** (lines 435-456):
```kotlin
private fun openFullScreenIntentSettings(context: Context) {
    val packageUri = Uri.fromParts("package", context.packageName, null)
    val fsiIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
    }
    try {
        context.startActivity(fsiIntent)
    } catch (_: ActivityNotFoundException) {
        openAppDetailsSettings(context)
    }
}
```
- Mirror this for `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` with `Uri.fromParts("package", context.packageName, null)` and `openAppDetailsSettings(context)` fallback.

---

### `app/src/main/java/dev/carloslira/cheguei/ui/update/UpdateDialog.kt` (component, event-driven)

**Analog:** `app/src/main/java/dev/carloslira/cheguei/ui/permissions/MonitoringPermissions.kt`

**AlertDialog pattern** (lines 17-48):
```kotlin
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.permission_rationale_title),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.permission_rationale_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.permission_rationale_dismiss))
            }
        },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(text = stringResource(R.string.permission_rationale_continue))
            }
        },
    )
```
- Alternative if using a bottom sheet instead of `AlertDialog`: `DebugSimulatorSheet.kt` (lines 68-79) uses `ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow)`.

---

### `app/src/main/AndroidManifest.xml` (config)

**Analog:** `app/src/main/AndroidManifest.xml`

**Permissions & `<application>` pattern** (lines 4-15):
```xml
    <uses-permission android:name="android.permission.INTERNET" />
    ...
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />

    <application
        android:name=".ChegueiApp"
        ...
```
- Add `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />` and `<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">` with `<meta-data android:name="android.support.FILE_PROVIDER_PATHS" android:resource="@xml/file_paths" />` inside `<application>`.

---

### `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` (test, unit-test)

**Analog:** `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt`

**Test setup & Turbine `StateFlow` assertion pattern** (lines 35-77, 191-218):
```kotlin
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var preferencesDataStore: PreferencesDataStore
    ...

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        preferencesDataStore = mockk(relaxed = true)
        every { preferencesDataStore.batteryPromptDismissed } returns batteryDismissedFlow
        coEvery { preferencesDataStore.setBatteryPromptDismissed(any()) } coAnswers {
            batteryDismissedFlow.value = firstArg()
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }
```
- Use `app.cash.turbine.test` (`viewModel.uiState.test { assertEquals(HomeUiState(), awaitItem()); ... cancelAndIgnoreRemainingEvents() }`) and `io.mockk.coVerify` / `verify`.
- For pure/data-layer coroutine tests (`GitHubReleaseClientTest.kt`), follow `app/src/test/java/dev/carloslira/cheguei/data/geo/ReverseGeocoderTest.kt` (lines 13-48): `runTest { ... }` with constructor-injected lambdas and `mockk<...>`.

## Shared Patterns

### Testable Hilt Injection
**Source:** `HomeViewModel.kt` (lines 27-53) & `ReverseGeocoder.kt` (lines 24-36)
**Apply to:** `GitHubReleaseClient`, `HomeViewModel`
- Primary `internal constructor(...)` takes pure function/interface dependencies for JVM unit tests; secondary `@Inject constructor(@ApplicationContext context: Context, ...)` delegates to platform APIs.

### DataStore Preferences
**Source:** `PreferencesDataStore.kt` (lines 14-46) & `DatabaseModule.kt` (lines 36-41)
**Apply to:** `PreferencesDataStore.kt`
- Expose `Flow<T>` via `dataStore.data.map { prefs -> prefs[KEY_...] ?: default }`, mutate via `suspend fun set...(value: T) { dataStore.edit { ... } }`, and declare keys in `companion object`.

### M3 Dark Banners & Dialogs
**Source:** `HomeScreen.kt` (lines 352-422) & `MonitoringPermissions.kt` (lines 17-48)
**Apply to:** `HomeScreen.kt`, `UpdateDialog.kt`
- Banners use `Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)))` and `FilledTonalButton(shape = RoundedCornerShape(12.dp))`.
- Dialogs use `AlertDialog(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, ...)` with `TextButton` actions.
- All user-facing strings live in `app/src/main/res/values/strings.xml` in `pt-BR`.

### Lifecycle `ON_RESUME` Permission Refresh
**Source:** `HomeScreen.kt` (lines 113-123)
**Apply to:** `HomeScreen.kt`
- Use `DisposableEffect(lifecycleOwner, viewModel)` with `LifecycleEventObserver` on `Lifecycle.Event.ON_RESUME` so returning from `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` immediately updates permission state and resumes installation.

## No Analog Found

Files with no close match (planner should use `08-CONTEXT.md` and AndroidX/JDK APIs directly):

| File | Role | Data Flow | Reason |
|------|------|-----------|--------|
| `app/src/main/res/xml/file_paths.xml` | config | config | No `FileProvider` configuration exists yet in `app/src/main/res/xml/` |

## Metadata

**Analog search scope:** `app/src/main/`, `app/src/test/`, `scripts/`, `app/build.gradle.kts`
**Files scanned:** 12
**Pattern extraction date:** 2026-12-29
