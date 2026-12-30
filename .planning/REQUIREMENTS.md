# Requirements: Cheguei

**Defined:** 2026-12-29
**Milestone:** v1.1 — Fone, Auto-Update & Agenda
**Core Value:** Absolute reliability on arrival without battery drain or false triggers — wake the user on time, even on locked screens and in silent/DND mode.

## v1.1 Requirements

Requirements for the v1.1 release. Each maps to roadmap phases.

### Release & Distribution

- [x] **REL-01**: `app/build.gradle.kts` configures `signingConfigs.release` reading gitignored `keystore.properties` pointing to a fixed external `.jks` keystore outside Git (with `.gitignore` protection).
- [x] **REL-02**: Local publish script (`scripts/release.sh`) runs unit tests, builds `assembleRelease`, generates SHA-256 `checksum.txt`, and publishes the signed APK + checksum via `gh release create`.

### Headphone-Only Audio Routing

- [x] **AUDIO-01**: User can toggle *"Tocar só no fone"* per alarm (`headphoneOnly: Boolean` in `LocationAlarm` / Room v2 and `AlarmEditorSheet`).
- [x] **AUDIO-02**: `AlarmAudioController` routes `USAGE_ALARM` playback to connected headphones (Bluetooth A2DP/BLE or wired/USB) via `AudioManager.getDevices()` + `MediaPlayer.setPreferredDevice()`, using a bundled `res/raw/` audio asset fallback if system alarm URIs fail.
- [x] **AUDIO-03**: If headphones disconnect during active playback, `AudioDeviceCallback` automatically falls back to speaker (`setPreferredDevice(null)`) while preserving gradual fade-in and vibration.

### Recurring Commute Schedules

- [x] **SCHED-01**: User can configure recurring weekdays (`Seg–Dom`, with *Seg–Sex* / *Fins de semana* quick presets) and start/end time window per alarm in `AlarmEditorSheet`, persisted in Room via a single non-destructive `MIGRATION_1_2` shared with `AUDIO-01`.
- [x] **SCHED-02**: `AlarmManager` (`setExactAndAllowWhileIdle` guarded by `canScheduleExactAlarms()` on API 31+) and `BOOT_COMPLETED` schedule window start/end; on Android 14+ when background FGS start is blocked without `ACCESS_BACKGROUND_LOCATION`, the app arms in Room and posts a high-priority tap-to-start notification; window end disarms only schedule-armed alarms (respecting manual user stops).

### GitHub Releases In-App Auto-Update

- [x] **UPD-01**: User can tap *"Verificar atualizações"* (plus automatic check max 1x/24h persisted in `PreferencesDataStore`) querying public GitHub `releases/latest` API without blocking normal alarm usage.
- [x] **UPD-02**: When a newer version is available, the app downloads the APK to `cacheDir` with progress state, verifies SHA-256 against `checksum.txt`, guides Android 8+ `canRequestPackageInstalls()` permission, and launches the installer via `FileProvider` (`REQUEST_INSTALL_PACKAGES`).

## v2.0 Requirements (Deferred)

- **LOC-V2-01**: Tunnel/subway dead-reckoning using inertial sensors, last known speed, and heading.

## Out of Scope

| Feature | Reason |
|---------|--------|
| Silent failure when headphones disconnect | Violates Cheguei's Core Value; automatic speaker fallback ensures users never miss a stop |
| `WorkManager` for scheduled alarm arming | 15-min minimum periodicity & Doze delays miss exact commute window starts |
| Background auto-downloading APKs without tap | Wastes mobile data on transit; check metadata only and download on user action |
| Play Store `REQUEST_INSTALL_PACKAGES` | Policy-prohibited for self-updaters; scoped to direct GitHub Releases distribution |
| Committing `.jks` or secrets to Git | Public repo security risk |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| REL-01 | Phase 5 | Complete |
| REL-02 | Phase 5 | Complete |
| AUDIO-01 | Phase 6 | Complete |
| AUDIO-02 | Phase 6 | Complete |
| AUDIO-03 | Phase 6 | Complete |
| SCHED-01 | Phase 7 | Complete |
| SCHED-02 | Phase 7 | Complete |
| UPD-01 | Phase 8 | Complete |
| UPD-02 | Phase 8 | Complete |

**Coverage:**
- v1.1 requirements: 9 total
- Mapped to phases: 9
- Unmapped: 0

---
*Requirements defined: 2026-12-29*
*Last updated: 2026-12-29 for milestone v1.1*
