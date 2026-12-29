# Pitfalls Research: Cheguei v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)

**Domain:** Android Location-Based Alarm App — Adding Headphone Audio Routing, Recurring Schedules, In-App APK Auto-Update, and Signed Release Pipeline to an existing `ForegroundService` + Room + Hilt app (Android 8–16 / HyperOS / MIUI / One UI)
**Researched:** 2026-12-29
**Confidence:** MEDIUM (verified against current Android 14–16 platform docs, AudioRouting/MediaPlayer behavior, and Cheguei's existing codebase)

---

## Critical Pitfalls

### Pitfall 1: `USAGE_ALARM` Speaker Override & `Ringtone` Fallback Breaking Headphone-Only Mode (`AUDIO-01`)

**What goes wrong:**
On Android, `AudioAttributes.USAGE_ALARM` is routed by the system audio policy to the **built-in speaker** (or both speaker and headphones simultaneously on some OEMs like HyperOS/MIUI/One UI) so users don't miss alarms. Even more critically for Cheguei: `AlarmAudioController` currently falls back to `RingtoneManager.getRingtone()` when `MediaPlayer.setDataSource()` hits a `SecurityException` on HyperOS/MIUI (`4101c97`). Unlike `MediaPlayer` and `AudioTrack`, **`Ringtone` does not implement `AudioRouting` and has no `setPreferredDevice()` method**. If headphone-only mode triggers the `Ringtone` fallback, the alarm blasts out of the phone's loudspeaker on a crowded bus or train.

**Why it happens:**
Developers assume `USAGE_ALARM` automatically respects connected Bluetooth/wired headphones like `USAGE_MEDIA` does, or they only check `AudioManager.isBluetoothA2dpOn()` (deprecated) and forget LE Audio (`TYPE_BLE_HEADSET`), USB-C headsets (`TYPE_USB_HEADSET`), and the `Ringtone` API limitation.

**How to avoid:**
1. **Query all headphone device types via `AudioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)`:**
   Check for `TYPE_BLUETOOTH_A2DP`, `TYPE_BLE_HEADSET`, `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, and `TYPE_USB_HEADSET` (avoid `BLUETOOTH_CONNECT` permission unless reading device names from `BluetoothAdapter`—`AudioManager.getDevices()` does not require it).
2. **Use `MediaPlayer.setPreferredDevice(headphoneDevice)` (or `AudioTrack.setPreferredDevice()`):**
   When headphone-only mode is active and a headphone `AudioDeviceInfo` is present, call `mediaPlayer.setPreferredDevice(device)`. Note that if `MediaPlayer` fails with `SecurityException` on a system alarm URI, fall back to a **bundled raw resource** (`R.raw.alarm_tone` via `MediaPlayer.create()` / `AssetFileDescriptor`) rather than `Ringtone`, so `setPreferredDevice()` remains available.
3. **Register `AudioDeviceCallback` for live disconnect fallback:**
   Register `audioManager.registerAudioDeviceCallback(...)` during active playback. In `onAudioDevicesRemoved()`, re-check `getConnectedHeadphoneDevice()`. If `null`, immediately call `mediaPlayer.setPreferredDevice(null)` so `USAGE_ALARM` seamlessly routes back to the built-in speaker instead of playing into a dead sink. Unregister the callback in `AlarmAudioController.stop()`.
4. **Verify OEM dual-routing behavior:**
   On some MIUI/HyperOS/One UI builds, `USAGE_ALARM` still leaks to speaker even with `setPreferredDevice()` unless `USAGE_MEDIA` (with alarm-level volume management) or explicit `setPreferredDevice(headphone)` is verified on a physical device. Test both `USAGE_ALARM + setPreferredDevice` and disconnect fallback on the physical test device.

**Warning signs:**
- Alarm audio plays through the phone speaker while Bluetooth earbuds are connected.
- Unplugging wired headphones or turning off Bluetooth earbuds mid-alarm causes silence instead of speaker playback.
- `Ringtone` fallback path is hit on HyperOS/MIUI and ignores `setPreferredDevice`.

**Phase to address:**
Phase 1 of v1.1 (`AUDIO-01` — Headphone Routing & Fallback).

---

### Pitfall 2: `ForegroundServiceStartNotAllowedException` When Starting `LocationMonitorService` from Background Schedules (`SCHED-01`)

**What goes wrong:**
Cheguei's `AndroidManifest.xml` intentionally omits `ACCESS_BACKGROUND_LOCATION` and declares `LocationMonitorService` with `android:foregroundServiceType="location"`. On **Android 14–16 (API 34–36)**, attempting to start a `location` ForegroundService from a background `AlarmManager` `BroadcastReceiver`, `WorkManager` worker, or `BOOT_COMPLETED` receiver throws **`ForegroundServiceStartNotAllowedException`** or **`SecurityException`**. Even `AlarmManager.setAlarmClock()` does **not** bypass Android 14+'s "while-in-use" permission check for `location` ForegroundServices when no Activity is visible and `ACCESS_BACKGROUND_LOCATION` is not granted.

**Why it happens:**
In v1.0, `LocationServiceController.syncMonitoring(true)` is always called while `MainActivity` is visible in the foreground, so `ACCESS_FINE_LOCATION` ("while-in-use") satisfies the OS check. When `SCHED-01` adds background auto-arming via `AlarmManager` or `WorkManager`, the app process wakes up in the background without a visible Activity, and Android 14+ treats `ACCESS_FINE_LOCATION` as revoked in the background.

**How to avoid:**
Choose and enforce one explicit architectural contract before coding `SCHED-01`:
1. **Option A (Silent Auto-Arm — Requires `ACCESS_BACKGROUND_LOCATION`):**
   Keep `ACCESS_BACKGROUND_LOCATION` out of the core onboarding, but request it **Just-in-Time** only when the user enables a recurring schedule (`SCHED-01`), explaining why background auto-arming needs "Allow all the time". Guard `LocationServiceController.syncMonitoring()` with `hasBackgroundLocationPermission()` when called from a background `BroadcastReceiver`/`Worker`.
2. **Option B (Zero `ACCESS_BACKGROUND_LOCATION` — Notification / `FullScreenIntent` Trampoline):**
   If keeping `ACCESS_BACKGROUND_LOCATION` strictly out of the manifest, the background `AlarmManager`/`WorkManager` trigger **cannot** directly call `startForegroundService(LocationMonitorService)`. Instead, it must post a high-priority notification (e.g., *"Hora do alarme Trabalho — Toque para ativar monitoramento"*) whose `PendingIntent` opens `MainActivity` (which is a user-initiated foreground launch and can safely start `LocationMonitorService`).
3. **Always wrap background `startForegroundService` calls in `try/catch (ForegroundServiceStartNotAllowedException)` and `SecurityException`:**
   Fall back to posting an actionable notification to the user instead of crashing the background receiver.
4. **Handle `BOOT_COMPLETED` + HyperOS/MIUI Autostart:**
   Never start `LocationMonitorService` directly from `BOOT_COMPLETED` on Android 15+ (explicitly restricted). Instead, use `BOOT_COMPLETED` (with `goAsync()`) only to re-schedule `AlarmManager`/`WorkManager` triggers from Room, and surface OEM Autostart guidance if the device is MIUI/HyperOS.

**Warning signs:**
- Works on Android 10–11 or when the app is open in Android Studio, but crashes with `ForegroundServiceStartNotAllowedException` / `SecurityException` on Android 14–16 when the screen is off or app is swiped away.
- `LocationServiceController.syncMonitoring(true)` called from a `BroadcastReceiver` without checking foreground state or `ACCESS_BACKGROUND_LOCATION`.

**Phase to address:**
Phase 2 of v1.1 (`SCHED-01` — Recurring Schedules & Auto-Arming).

---

### Pitfall 3: `SCHEDULE_EXACT_ALARM` Revocation & `SecurityException` on Android 13–16 (`SCHED-01`)

**What goes wrong:**
On Android 14+ (API 34+), `SCHEDULE_EXACT_ALARM` is **denied by default** for newly installed apps (unless the app qualifies for `USE_EXACT_ALARM`, which is restricted by Play Store policy to calendar/alarm-clock apps). Calling `AlarmManager.setExactAndAllowWhileIdle()` without checking `alarmManager.canScheduleExactAlarms()` throws an immediate `SecurityException` crash.

**Why it happens:**
Developers test on an upgraded emulator or pre-Android 14 device where `SCHEDULE_EXACT_ALARM` was auto-granted, then ship to Android 14–16 where users haven't granted the "Alarms & reminders" special app access.

**How to avoid:**
1. **Check `alarmManager.canScheduleExactAlarms()` on API 31+ (`Build.VERSION_CODES.S`):**
   - If `true`: use `setExactAndAllowWhileIdle()` (or `setAlarmClock()`).
   - If `false`: either direct the user Just-in-Time to `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` (with `Uri.parse("package:$packageName")`) when creating a schedule, **or** gracefully fall back to `setAndAllowWhileIdle()` / `WorkManager` (accepting a ~5–15 min inexact window).
2. **Listen for `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED`:**
   Re-schedule pending alarms if the user grants/revokes the permission in Settings.

**Warning signs:**
- `SecurityException: Caller ... needs to hold android.permission.SCHEDULE_EXACT_ALARM` on Android 14–16 fresh installs.

**Phase to address:**
Phase 2 of v1.1 (`SCHED-01`).

---

### Pitfall 4: Room Schema Migration Missing or Destructive on `ChegueiDatabase` v1 → v2 (`SCHED-01`)

**What goes wrong:**
`ChegueiDatabase` is currently `version = 1` with `exportSchema = true`. Adding schedule fields/entities in `v1.1` without bumping `version = 2` and providing an explicit `Migration(1, 2)` causes either a `IllegalStateException: Room cannot verify the data integrity` crash on upgrade, or—if `fallbackToDestructiveMigration()` is used—**silently wipes all existing user alarms** when they update from v1.0 to v1.1 via `UPD-01`.

**Why it happens:**
During v1.0 greenfield development, schema changes were tested by uninstalling/reinstalling. In v1.1, existing users upgrading in-place have v1.0 SQLite tables on disk.

**How to avoid:**
1. Bump `@Database(version = 2)` in `ChegueiDatabase.kt` and add `Migration(1, 2)` in `DatabaseModule.kt` (`ALTER TABLE location_alarms ADD COLUMN ...` or `CREATE TABLE alarm_schedules ...`).
2. Never use `fallbackToDestructiveMigration()`.
3. Write a Room migration unit test (or SQLite schema verification test using the exported `app/schemas/` JSON) to verify v1 → v2 data preservation.

**Warning signs:**
- `IllegalStateException` on app launch after installing v1.1 over v1.0.
- `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json` missing or out of sync.

**Phase to address:**
Phase 2 of v1.1 (`SCHED-01`).

---

### Pitfall 5: In-App APK Update Failing Silently on `FileProvider`, `REQUEST_INSTALL_PACKAGES`, or GitHub Rate Limits (`UPD-01`)

**What goes wrong:**
Several independent failure points can break `UPD-01` right when a user taps "Atualizar":
1. **`FileUriExposedException` / Package Parser Error:** Missing `<provider>` in `AndroidManifest.xml`, mismatched `authorities` (`${applicationId}.fileprovider`), or `res/xml/file_paths.xml` not matching `context.cacheDir` (`<cache-path>`).
2. **Blocked Install on Android 8+:** Missing `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />` or skipping `packageManager.canRequestPackageInstalls()` → `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`.
3. **Unauthenticated GitHub API Rate Limit (60 req/hr per IP):** Mobile carrier CGNAT or shared Wi-Fi IPs share the 60 req/hr unauthenticated limit on `api.github.com/repos/.../releases/latest`, returning HTTP `403` or `429`.
4. **Missing SHA-256 Verification:** Truncated/corrupted APK downloads or MitM responses get passed to the installer, failing with "App not installed as package appears to be invalid" or worse.

**Why it happens:**
Developers test `UPD-01` once on a device that already has "Install unknown apps" enabled from ADB, on a home IP with 59 requests left, and without simulating a truncated download.

**How to avoid:**
1. **Configure `FileProvider` cleanly:**
   Declare `androidx.core.content.FileProvider` in `AndroidManifest.xml` with `android:authorities="${applicationId}.fileprovider"`, `android:exported="false"`, `android:grantUriPermissions="true"`, and `<cache-path name="apk_updates" path="." />` in `res/xml/file_paths.xml` matching `File(context.cacheDir, "cheguei-update.apk")`. Always pass `Intent.FLAG_GRANT_READ_URI_PERMISSION`.
2. **Handle `canRequestPackageInstalls()` lifecycle:**
   If `false` on Android 8+, open `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` with `Uri.parse("package:${context.packageName}")`, and re-trigger the install prompt when the user returns (`ON_RESUME`) rather than making them re-download the APK.
3. **Enforce 24h `DataStore` throttle & graceful `403`/`429` handling:**
   Store `last_update_check_epoch_ms` in `PreferencesDataStore`. Only auto-check if `now - lastCheck >= 24h`. On HTTP `403`/`429`, fail silently for background/auto-checks and show a calm message (*"Limite de consultas atingido, tente mais tarde"*) only on manual check.
4. **Mandatory SHA-256 check before `FileProvider` launch:**
   Download `checksum.txt` (from the same GitHub Release assets) alongside the `.apk`, compute `MessageDigest.getInstance("SHA-256")` over the downloaded file, and delete the file + abort if the hash does not match. Also delete stale `.apk` files in `cacheDir` on startup.

**Warning signs:**
- `FileUriExposedException` or `IllegalArgumentException: Failed to find configured root` when tapping Install.
- System installer flashes and disappears immediately (missing `REQUEST_INSTALL_PACKAGES` or `FLAG_GRANT_READ_URI_PERMISSION`).
- HTTP `403` from GitHub API during testing on mobile data.

**Phase to address:**
Phase 3 of v1.1 (`UPD-01` — In-App Auto-Update).

---

### Pitfall 6: Keystore Signing Mismatch (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) Breaking In-Place Upgrades (`REL-01` + `UPD-01`)

**What goes wrong:**
Android enforces that an update APK must be signed by the **exact same certificate** as the installed app. If v1.0 on the user's phone was installed as a `debug` build (signed by `~/.android/debug.keystore`) or signed with a temporary keystore, and v1.1 is signed with a new release `.jks` keystore, **every in-app update via `UPD-01` will fail** with `INSTALL_FAILED_UPDATE_INCOMPATIBLE` ("App not installed because package conflicts with an existing package"). Similarly, if the release `.jks` is lost or accidentally regenerated between v1.1 and v1.2, all existing users are stranded and must uninstall (losing their Room database).

**Why it happens:**
Release signing is often deferred to the very end, or keystore files/passwords are stored inconsistently across machines without a fixed `keystore.properties` contract.

**How to avoid:**
1. **Generate and back up ONE fixed release keystore (`.jks`) outside Git** (e.g., `~/.android/cheguei-release.jks` + secure backup) before shipping v1.1.
2. **Fail fast in `app/build.gradle.kts`:**
   Read signing credentials from `keystore.properties` (gitignored) or environment variables (`CHEGUEI_KEYSTORE_PATH`, etc.). Never silently fall back to `debug` signing for `release` builds—fail the `assembleRelease` task if signing config is missing.
3. **Verify signature parity in `publish.sh` (`REL-01`):**
   Use `apksigner verify --print-certs` (or `keytool -printcert`) in the local publish script to confirm the APK is signed by the expected SHA-256 certificate fingerprint before running `gh release create`, and verify `checksum.txt` matches the exact uploaded `.apk`.
4. **Uninstall any `debug`-signed v1.0 on test devices** before testing `v1.1` → `v1.1.1` in-app upgrades via `UPD-01`.

**Warning signs:**
- Package installer says *"App not installed as package appears to be invalid"* or *"conflicts with an existing package"* during `UPD-01` test.
- `app/build.gradle.kts` `release` buildType has no `signingConfig` configured (currently true in v1.0!).

**Phase to address:**
Phase 4 of v1.1 (`REL-01` — Signed Release & Local Publish Script) — or set up signing config early so `UPD-01` can be tested end-to-end with real release-signed APKs.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Using `fallbackToDestructiveMigration()` in Room v2 | Avoids writing `Migration(1, 2)` SQL | Wipes all user alarms on every app update | **Never** after v1.0 is on devices |
| Falling back to `RingtoneManager.getRingtone()` in headphone-only mode | Reuses v1.0 HyperOS workaround | `Ringtone` ignores `setPreferredDevice()`, blasting speaker on transit | **Never** in headphone-only mode; use bundled `R.raw` + `MediaPlayer` |
| Hardcoding `debug` signing in `release` buildType | Quick local `assembleRelease` | Breaks `UPD-01` updates forever once a real keystore is used | **Never** |
| Checking GitHub `releases/latest` on every `MainActivity.onCreate()` | Always fresh version | Exhausts 60 req/hr unauthenticated IP limit (`403`/`429`) | **Never**; enforce 24h `DataStore` throttle |

---

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| **GitHub Releases API** | Hitting `api.github.com` unauthenticated without caching or `User-Agent` header | Throttle auto-checks to 1x/24h in `DataStore`, send `Accept: application/vnd.github+json`, handle `403`/`429` gracefully |
| **`AudioManager` + Bluetooth** | Checking deprecated `isBluetoothA2dpOn()` and ignoring LE Audio / USB-C | Use `getDevices(GET_DEVICES_OUTPUTS)` checking `TYPE_BLUETOOTH_A2DP`, `TYPE_BLE_HEADSET`, `TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`, `TYPE_USB_HEADSET` |
| **`AlarmManager` + `LocationMonitorService`** | Calling `startForegroundService()` from `BroadcastReceiver` on Android 14+ without `ACCESS_BACKGROUND_LOCATION` | Either request `ACCESS_BACKGROUND_LOCATION` for scheduled alarms or post a high-priority notification to open `MainActivity` |
| **Android `FileProvider`** | Downloading APK to `filesDir` while `file_paths.xml` declares `<cache-path>` | Match `File(context.cacheDir, ...)` with `<cache-path name="..." path="." />` |

---

## Performance & Resource Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| **Orphaned `.apk` files in `cacheDir`** | App cache grows by ~15–30 MB per update | Delete `cheguei-update*.apk` in `cacheDir` on app startup or after checksum failure | After 3–5 updates |
| **Leaked `AudioDeviceCallback`** | Memory leak & duplicate disconnect callbacks firing on old `MediaPlayer` | Unregister `AudioDeviceCallback` in `AlarmAudioController.stop()` | After 2+ alarm triggers in one process |
| **Unbounded `WorkManager` / `AlarmManager` reschedule loops** | Battery drain or duplicate `LocationMonitorService` starts | Use `ExistingPeriodicWorkPolicy.UPDATE` / unique `PendingIntent` request codes per schedule | Immediately on schedule edit |

---

## Security Mistakes

| Mistake | Risk | Prevention |
|---------|------|------------|
| **Installing downloaded APK without SHA-256 verification** | MitM or corrupted download installs tampered/broken APK | Verify `MessageDigest("SHA-256")` against `checksum.txt` from the GitHub release before `FileProvider` install |
| **Committing `.jks` keystore or `keystore.properties` to Git** | Anyone can sign malicious updates for Cheguei | Keep `.jks` outside repo (`~/.android/`), add `*.jks`, `*.keystore`, `keystore.properties` to `.gitignore` |
| **`FileProvider` with `android:exported="true"` or `<root-path>`** | Exposes internal app files to any installed app | Set `android:exported="false"`, `android:grantUriPermissions="true"`, and scope `file_paths.xml` strictly to `<cache-path>` |

---

## "Looks Done But Isn't" Checklist

- [ ] **AUDIO-01:** Headphone routing tested with **both** Bluetooth A2DP/LE Audio and wired/USB-C headphones — and verified that disconnecting mid-alarm falls back to speaker (not silence).
- [ ] **AUDIO-01:** Verified `Ringtone` fallback is **not** used when headphone-only mode is active.
- [ ] **SCHED-01:** Tested background schedule trigger on **Android 14–16** with screen locked and app swiped from recents (no `ForegroundServiceStartNotAllowedException`).
- [ ] **SCHED-01:** Tested `AlarmManager.canScheduleExactAlarms() == false` path (no `SecurityException` crash).
- [ ] **SCHED-01:** Verified `ChegueiDatabase` v1 → v2 migration preserves existing v1.0 alarms.
- [ ] **UPD-01:** Tested `canRequestPackageInstalls() == false` flow (redirects to Settings, resumes install on return).
- [ ] **UPD-01:** Tested corrupted APK / mismatched SHA-256 (aborts install, deletes bad file, shows error).
- [ ] **REL-01:** Verified `v1.1` APK and `v1.1.1` test APK signed with the same `.jks` install cleanly over each other via `UPD-01`.

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| `USAGE_ALARM` speaker override & `Ringtone` fallback (`AUDIO-01`) | Phase 1 (Audio Routing) | Physical device test: BT earbuds connected → audio only in earbuds; disconnect mid-alarm → falls back to speaker |
| `ForegroundServiceStartNotAllowedException` on Android 14–16 (`SCHED-01`) | Phase 2 (Schedules) | Test scheduled trigger on API 34–36 with app closed + screen off; verify no crash |
| `SCHEDULE_EXACT_ALARM` denied by default (`SCHED-01`) | Phase 2 (Schedules) | Test with "Alarms & reminders" permission revoked in Settings |
| Room v1 → v2 migration (`SCHED-01`) | Phase 2 (Schedules) | Migration unit test + upgrade install over v1.0 |
| `FileProvider` / `REQUEST_INSTALL_PACKAGES` / GitHub 403 / SHA-256 (`UPD-01`) | Phase 3 (In-App Update) | End-to-end sideload update from v1.1.0 to v1.1.1 with `canRequestPackageInstalls` initially false |
| Keystore signing mismatch (`REL-01`) | Phase 4 (Release Signing) | `apksigner verify --print-certs` + in-place upgrade test |

---

## Sources

- Android Developers: *Restrictions on starting a foreground service from the background (Android 14/15)* & *While-in-use permission restrictions for location FGS* (`developer.android.com`) — MEDIUM confidence
- Android Developers: *AudioRouting / MediaPlayer.setPreferredDevice / AudioDeviceCallback / USAGE_ALARM* (`developer.android.com`) — MEDIUM confidence
- Android Developers: *FileProvider / REQUEST_INSTALL_PACKAGES / canRequestPackageInstalls* & *GitHub REST API unauthenticated rate limits (60/hr)* — MEDIUM confidence
- Android Developers: *App signing & `INSTALL_FAILED_UPDATE_INCOMPATIBLE`* — MEDIUM confidence
- Cheguei codebase inspection: [AndroidManifest.xml](file:///home/carloslira/Projetos/Cheguei/app/src/main/AndroidManifest.xml), [AlarmAudioController.kt](file:///home/carloslira/Projetos/Cheguei/app/src/main/java/dev/carloslira/cheguei/service/AlarmAudioController.kt), [ChegueiDatabase.kt](file:///home/carloslira/Projetos/Cheguei/app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt), [app/build.gradle.kts](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts)

---
*Pitfalls research for: Cheguei v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)*
*Researched: 2026-12-29*
