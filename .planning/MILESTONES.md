# Milestones

## v1.0 v1.0 MVP (Shipped: 2026-12-29)

**Phases completed:** 5 phases, 15 plans, 35 tasks
**Closeout type:** `override_closeout` (Phases 1–4 `verification_status: stale` after post-phase refactor `a147a80` and Phase `04.1` fix `f7c68e3`, superseded by `v1.0-MILESTONE-AUDIT.md` `passed` 22/22)

**Key accomplishments:**
- Gradle 9.3.1 wrapper, AGP 9.1.1 built-in Kotlin build configuration, centralized `libs.versions.toml` catalog, and security-hardened `AndroidManifest.xml` for `dev.carloslira.cheguei`
- Hilt `@HiltAndroidApp` + `MapLibre.getInstance(this)` startup (`ChegueiApp`), fixed night-friendly Material 3 Dark Mode (`ChegueiTheme`), edge-to-edge `MainActivity` + `HomeScreen` shell, and verified `app-debug.apk` assembly
- Pure-Kotlin domain models (`TriggerMode`, `LocationAlarm`, `MonitorState`), Room `location_alarms` schema with exported `1.json`, active-first `AlarmDao`, and Hilt `DatabaseModule` providing Room and `DataStore<Preferences>`
- Implemented sanitized `AlarmRepositoryImpl`, `PreferencesDataStore`, Hilt `RepositoryModule`, and `@Singleton MonitorStateHolder` with passing JVM unit tests.
- Implemented `HomeViewModel`, `HomeUiState`, animated `ActiveMonitorCard`, and reactive Material 3 Dark Mode `HomeScreen` with passing unit tests and full Phase 1 build verification.
- 64-vertex spherical GeoJSON polygon math, Haversine distance, D-03 stepped radius mapping (200m–5000m), and non-blocking native `ReverseGeocoder` with 4-second timeout and offline fallback
- Hilt-injected `AlarmEditorViewModel` orchestrating permission-safe camera initialization, async reverse geocoding with cancellation, stepped radius updates, nickname/address sanitization, and confirmed delete, backed by full JVM unit tests
- Built `MapLibreEditorView` with `textureMode(true)` and 64-vertex GeoJSON perimeter, `AlarmEditorSheet` (`ModalBottomSheet`), and wired the editor directly into `HomeScreen`.
- Wired Play Services Location `21.4.0`, atomic `AlarmRepository.disableAll()`, distance-adaptive `PollingPolicy` with 200m upward hysteresis, and pure-Kotlin `TriggerValidator` with monotonic freshness, accuracy, speed, and 2-hit `ENTER`/`EXIT` confirmation.
- Wired `LocationServiceController` into `HomeViewModel` and `AlarmEditorViewModel`, added Just-in-Time `ACCESS_FINE_LOCATION` / `POST_NOTIFICATIONS` (API 33+) rationale and launchers with `isEnabled = false` denial fallback, and added the discreet OEM battery optimization banner to `HomeScreen`.
- `AlarmAudioController` (`USAGE_ALARM` + 6s fade-in + `VibratorManager` waveform), silent `arrival_alarm_channel` with `FullScreenIntent`, and `LocationMonitorService` trigger bridge keeping triggered alarms enabled until `SlideToDismiss`.
- Lock-screen `AlarmTriggerActivity`, sleepy-safe `AlarmTriggerScreen` with `>= 85%` `SlideToDismiss` and `BackHandler` lock, `AlarmTriggerViewModel` dismissal orchestration, and foreground `MonitorState.Triggered` / Android 14+ `canUseFullScreenIntent()` Home integration.
- `BuildConfig.DEBUG`-only `MockRouteSimulator`, `LocationMonitorService.ACTION_INJECT_MOCK_LOCATION` bridge, and `DebugSimulatorSheet` launched from a discreet `HomeScreen` debug chip.
- Resolved all 8 v1.0 milestone audit tech debt items: fixed the Kotlin 2.2 `@param:ApplicationContext` warning in `MonitoringNotificationHelper.kt` (69/69 tests green), reconciled Phase 1–3 requirement traceability and UAT/verification status, and promoted all four `VALIDATION.md` contracts to `validated`.

---
