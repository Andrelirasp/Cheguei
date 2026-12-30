# Milestones

## v1.1 Fone, Auto-Update & Agenda (Shipped: 2026-12-29)

**Phases completed:** 4 phases, 8 plans
**Closeout type:** `override_closeout` (Phases 6–7 `verification_status: stale` due to cross-phase edits in shared files `AlarmEditorSheet.kt`, `HomeScreen.kt`, `AndroidManifest.xml`, `strings.xml`; superseded by `v1.1-MILESTONE-AUDIT.md` `tech_debt` 9/9 satisfied and `./gradlew :app:testDebugUnitTest` 122/122 passing)

**Key accomplishments:**
- External release keystore (`~/.android/cheguei-release.jks`) with gitignored `keystore.properties`, strict `gradle.taskGraph.whenReady` release signing guard, `BuildConfig.GITHUB_REPO`, and `scripts/release.sh` producing signed `cheguei-vX.Y.Z.apk` + `checksum.txt` (`REL-01`, `REL-02`)
- Non-destructive Room v1→v2 `MIGRATION_1_2` (`2.json`), *"Tocar só no fone"* toggle in `AlarmEditorSheet`, `USAGE_ALARM` `MediaPlayer.setPreferredDevice()` routing with `res/raw/alarm_harmonic_loop.wav` fallback, and `AudioDeviceCallback` speaker recovery (`AUDIO-01..03`)
- DST-safe `ScheduleWindowCalculator`, weekday/time-window editor, `AlarmManager` + `BOOT_COMPLETED` scheduling, Android 14+ tap-to-start notification fallback, `armedBySchedule` isolation, and window-end trigger cleanup (`SCHED-01`, `SCHED-02`)
- Zero-dependency HTTPS-only `GitHubReleaseClient`, 24h `PreferencesDataStore` check cooldown, determinate download to `cacheDir/updates/`, mandatory SHA-256 `checksum.txt` validation, Android 8+ `canRequestPackageInstalls()` flow, and `FileProvider` install (`UPD-01`, `UPD-02`)

---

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
