# Stack Research — Milestone v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)

**Domain:** Android Kotlin/Compose location alarm — headphone audio routing, recurring scheduling, GitHub Releases self-update, and signed local release publishing
**Researched:** 2026-12-29
**Confidence:** MEDIUM (verified against Android SDK API 26–36, Context7 Room docs, and existing `app/build.gradle.kts` / `gradle/libs.versions.toml`)

## Executive Decision: Zero New Gradle Dependencies

Milestone v1.1 requires **zero new third-party libraries** in `gradle/libs.versions.toml`. Every capability for `AUDIO-01`, `SCHED-01`, `UPD-01`, and `REL-01` is covered by the Android platform SDK (API 26–36), existing AndroidX libraries (`core-ktx:1.18.0`, `room:2.8.5`, `datastore-preferences:1.3.0`), AGP `9.1.1`, and the `gh` CLI. Avoiding OkHttp/Retrofit/WorkManager/kotlinx-serialization keeps APK size minimal, eliminates dependency surface, and avoids unnecessary background-execution complexity.

---

## Recommended Stack by Feature

### 1. `AUDIO-01` — Headphone-Only Audio Routing & Speaker Fallback

| API / Component | Availability | Purpose | Why Recommended | Confidence |
|-----------------|--------------|---------|-----------------|------------|
| `android.media.AudioManager` (`getDevices(GET_DEVICES_OUTPUTS)`) | API 23+ (minSdk 26) | Enumerate connected output sinks | Standard platform API to detect wired headsets (`TYPE_WIRED_HEADSET`, `TYPE_WIRED_HEADPHONES`), USB (`TYPE_USB_HEADSET`, API 26+), Bluetooth A2DP (`TYPE_BLUETOOTH_A2DP`), and BLE Audio (`TYPE_BLE_HEADSET`, API 31+). | MEDIUM |
| `android.media.AudioDeviceCallback` | API 23+ (minSdk 26) | Live connect/disconnect listener | Registers via `registerAudioDeviceCallback(callback, handler)` so `AlarmAudioController` immediately detects headphone unplug/Bluetooth disconnect during playback and clears routing (`setPreferredDevice(null)`) to fall back to the built-in speaker. | MEDIUM |
| `MediaPlayer.setPreferredDevice(AudioDeviceInfo?)` (`AudioRouting`) | API 24+ (minSdk 26) | Force playback to headphone sink | By default, `AudioAttributes.USAGE_ALARM` plays through **both** speaker and headphones. Calling `mediaPlayer.setPreferredDevice(headphoneDevice)` restricts alarm audio to the selected headphone device; passing `null` restores default speaker routing. | MEDIUM |

**Integration note for `AlarmAudioController.kt`:**
- Cheguei's v1.0 `AlarmAudioController` currently has a `RingtoneManager.getRingtone` fallback (`4101c97` for HyperOS/MIUI `SecurityException` on restricted alarm URIs). Note that `android.media.Ringtone` does **not** implement `AudioRouting.setPreferredDevice()`.
- For `AUDIO-01`, `MediaPlayer` (with `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION`) is the primary path for `setPreferredDevice(...)`; if `MediaPlayer` falls back to `Ringtone`, headphone-only isolation cannot be guaranteed on that OEM fallback unless a bundled `res/raw/` alarm tone is played via `MediaPlayer` (no `SecurityException` because it is an app-internal raw resource).

---

### 2. `SCHED-01` — Recurring Weekday/Time-Window Scheduling & Room Migration

| API / Component | Availability | Purpose | Why Recommended | Confidence |
|-----------------|--------------|---------|-----------------|------------|
| `android.app.AlarmManager` (`setExactAndAllowWhileIdle` / `setWindow`) | API 23+ (minSdk 26) | Trigger schedule start/end windows | Fires at exact commute window boundaries even in Doze mode. `WorkManager` is unsuitable because it enforces a 15-minute minimum periodic interval and defers under App Standby. | MEDIUM |
| `SCHEDULE_EXACT_ALARM` + `canScheduleExactAlarms()` | API 31+ / 33+ | Exact alarm permission guard | On Android 13+ (API 33+), `SCHEDULE_EXACT_ALARM` is denied by default on fresh installs. Always check `alarmManager.canScheduleExactAlarms()` before calling `setExactAndAllowWhileIdle()`, and fall back to `setAndAllowWhileIdle()` or prompt `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` if denied. | MEDIUM |
| `RECEIVE_BOOT_COMPLETED` + `BroadcastReceiver` | API 26–36 | Reschedule after device reboot | `AlarmManager` clears all pending alarms on reboot. A `BootCompletedReceiver` (`android:exported="true"`) listening to `ACTION_BOOT_COMPLETED` re-registers active schedules from Room. | MEDIUM |
| `androidx.room:room-runtime` (`2.8.5`) `@AutoMigration(from = 1, to = 2)` | Already installed | Persist schedule columns | `ChegueiDatabase` already has `exportSchema = true` and `app/build.gradle.kts` already sets `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`. Adding nullable or `@ColumnInfo(defaultValue = ...)` schedule fields to `AlarmEntity` supports clean `@AutoMigration(from = 1, to = 2)` (or explicit `Migration(1, 2)`). | HIGH |
| `java.time.DayOfWeek` / `LocalTime` / `ZonedDateTime` | API 26+ (minSdk 26) | Next-window calculation | `minSdk = 26` gives native `java.time` without core library desugaring. Store weekday bitmask (`Int`) + `startMinuteOfDay` / `endMinuteOfDay` (`Int`) in Room for simple, timezone-safe `ZonedDateTime` next-occurrence math. | HIGH |

**Critical Android 14+ (`API 34–36`) Constraint for `SCHED-01`:**
- Cheguei locks permissions to `ACCESS_FINE_LOCATION` + `FOREGROUND_SERVICE_LOCATION` (**no `ACCESS_BACKGROUND_LOCATION`**).
- On Android 14+ (API 34+), calling `startForegroundService()` for `foregroundServiceType="location"` from a background `BroadcastReceiver` (such as an `AlarmManager` trigger while the screen is off) throws `SecurityException` unless `ACCESS_BACKGROUND_LOCATION` is held or the app has a foreground/user-initiated state.
- **Recommended pattern:** When the start-window `BroadcastReceiver` fires in the background on API 34+ without `ACCESS_BACKGROUND_LOCATION`, mark the alarm armed in Room and post a high-priority notification (*"Horário do trajeto — toque para iniciar monitoramento"*) whose `PendingIntent` launches `MainActivity` / starts `LocationMonitorService` upon user tap (satisfying the While-In-Use location requirement). On window end, `BroadcastReceiver` can safely call `stopService()` from background with no restriction.

---

### 3. `UPD-01` — Lightweight GitHub Releases In-App Auto-Update

| API / Component | Availability | Purpose | Why Recommended | Confidence |
|-----------------|--------------|---------|-----------------|------------|
| `java.net.HttpURLConnection` | JDK / Android stdlib | Fetch `releases/latest` JSON & stream APK | Zero-dependency HTTPS client. Handles GitHub Releases' HTTPS-to-HTTPS CDN redirects (`api.github.com` / `github.com` → `objects.githubusercontent.com`) and exposes `contentLengthLong` for download progress `Flow`. | HIGH |
| `org.json.JSONObject` / `JSONArray` | Android stdlib | Parse GitHub Releases API JSON | Built into Android; trivial to extract `tag_name`, `body`, and `assets` (`name`, `browser_download_url`, `size`) without adding `kotlinx-serialization` or `Gson`. | HIGH |
| `java.security.MessageDigest` (`"SHA-256"`) | JDK / Android stdlib | Verify downloaded APK integrity | Streams downloaded APK bytes in `cacheDir` against the release's `checksum.txt` / `.sha256` asset before triggering install. | HIGH |
| `androidx.datastore:datastore-preferences` (`1.3.0`) | Already installed | 24h update-check throttle | Store `last_update_check_epoch_ms` in existing `PreferencesDataStore` to enforce max 1x/24h automatic check while allowing manual bypass. | HIGH |
| `androidx.core.content.FileProvider` (`core-ktx:1.18.0`) | Already installed | Share APK via `content://` URI | Required on API 24+ (throws `FileUriExposedException` on `file://`). Configure `<cache-path name="updates" path="updates/" />` in `res/xml/file_paths.xml` with authority `${applicationId}.fileprovider`. | MEDIUM |
| `REQUEST_INSTALL_PACKAGES` + `canRequestPackageInstalls()` + `Intent(ACTION_VIEW)` | API 26–36 | Prompt system package installer | Check `packageManager.canRequestPackageInstalls()`. If false, launch `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` (`package:${packageName}`). If true, fire `Intent(Intent.ACTION_VIEW)` with `application/vnd.android.package-archive`, `FLAG_GRANT_READ_URI_PERMISSION`, and `FLAG_ACTIVITY_NEW_TASK`. (`ACTION_INSTALL_PACKAGE` was deprecated in API 29.) | MEDIUM |

---

### 4. `REL-01` — Fixed-Keystore Local Release Signing & Publishing

| Tool / Config | Version | Purpose | Why Recommended | Confidence |
|---------------|---------|---------|-----------------|------------|
| AGP `signingConfigs` (Kotlin DSL) | AGP `9.1.1` | Deterministic release APK signing | Load `keystore.properties` from `rootProject.file(...)` (gitignored) into `signingConfigs.create("release")` and assign `signingConfig = signingConfigs.getByName("release")` in `buildTypes.release`. Guards against missing properties so CI/debug builds don't fail. | MEDIUM |
| Keystore (`.jks` / `.keystore`) | `keytool` (JDK 17+) | Fixed signing identity | Stored outside Git (e.g., `~/.android/keystores/cheguei-release.jks`). Required so `UPD-01` in-app updates pass Android's signature-match check over previously installed APKs. | HIGH |
| Local publish script (`scripts/release.sh`) | Bash + `sha256sum` + `gh` CLI | Build, checksum, and publish | Runs `./gradlew assembleRelease`, verifies APK exists, generates `checksum.txt` via `sha256sum`, and executes `gh release create v<version> app/build/outputs/apk/release/app-release.apk checksum.txt`. | HIGH |

---

## Installation (`gradle/libs.versions.toml` & `app/build.gradle.kts`)

**No new entries in `gradle/libs.versions.toml`.** Only configuration additions are needed:

1. **`app/build.gradle.kts`:** Add `signingConfigs.create("release")` reading `keystore.properties` (outside Git) and assign `signingConfig = signingConfigs.getByName("release")` in `buildTypes.release`.
2. **`.gitignore`:** Ensure `keystore.properties`, `*.jks`, and `*.keystore` are ignored.
3. **`AndroidManifest.xml`:**
   - `<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />`
   - `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />` (and/or `USE_EXACT_ALARM` — see What NOT to Use / Pitfalls)
   - `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />`
   - `<uses-permission android:name="android.permission.INTERNET" />` (verify already present for MapLibre tiles)
   - `<provider android:name="androidx.core.content.FileProvider" ... />` + `res/xml/file_paths.xml`
   - `<receiver android:name=".receiver.BootCompletedReceiver" android:exported="true">` + schedule trigger receivers.

---

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|-------------------------|
| **`HttpURLConnection` + `org.json.JSONObject`** | OkHttp + Retrofit + `kotlinx-serialization` | Use OkHttp/Retrofit only if the app adds multiple authenticated REST endpoints, retries/interceptors, or complex nested DTOs. Overkill for 2 GitHub Releases requests. |
| **`Intent(ACTION_VIEW)` + `FileProvider`** | `PackageInstaller.Session` API | Use `PackageInstaller.Session` only for split APKs (`.apks` / AAB) or silent enterprise/device-owner installs. For a single universal release APK, `ACTION_VIEW` is simpler and works uniformly across API 26–36. |
| **`AlarmManager` (`setExactAndAllowWhileIdle`)** | `WorkManager` (`PeriodicWorkRequest`) | Use `WorkManager` for deferrable background sync (e.g., periodic update checks), not for exact commute alarm windows. |
| **Room `@AutoMigration(from = 1, to = 2)`** | Manual `Migration(1, 2)` | Use manual `Migration(1, 2)` if transforming existing column data; `@AutoMigration` is cleaner for purely additive schedule columns with `@ColumnInfo(defaultValue = ...)`. |

---

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|-------------|
| **`Ringtone.play()` for headphone-only mode (`AUDIO-01`)** | `android.media.Ringtone` does not implement `AudioRouting.setPreferredDevice()`, so `USAGE_ALARM` leaks to the phone speaker. | `MediaPlayer` with `setPreferredDevice(AudioDeviceInfo)` + `AudioDeviceCallback` (and bundled `res/raw/` tone as fallback if system URI throws `SecurityException`). |
| **`Intent.ACTION_INSTALL_PACKAGE` (`UPD-01`)** | Deprecated in Android 10 (API 29). | `Intent(Intent.ACTION_VIEW)` with `FileProvider` `content://` URI and `application/vnd.android.package-archive`. |
| **`file://` URI in install `Intent` (`UPD-01`)** | Throws `FileUriExposedException` on API 24+. | `FileProvider.getUriForFile(...)` with `<cache-path>` in `res/xml/file_paths.xml`. |
| **`WorkManager` for commute windows (`SCHED-01`)** | Minimum 15-minute period and OS-deferred execution under Doze; misses exact commute start times. | `AlarmManager` (`setExactAndAllowWhileIdle` with `setAndAllowWhileIdle` fallback) + `BOOT_COMPLETED` receiver. |
| **Starting `foregroundServiceType="location"` directly from background receiver on API 34+ (`SCHED-01`)** | Throws `SecurityException` when `ACCESS_BACKGROUND_LOCATION` is not granted (Cheguei locks out `ACCESS_BACKGROUND_LOCATION`). | Arm alarm in Room + post user-tappable notification (`PendingIntent` to foreground) to start `LocationMonitorService`. |
| **Committing `keystore.properties` or `.jks` to Git (`REL-01`)** | Compromises app signing key and enables spoofed `UPD-01` updates. | Store `.jks` outside repo + gitignored `keystore.properties`. |

---

## Version Compatibility

| Component A | Compatible With | Notes |
|-------------|-----------------|-------|
| **AGP `9.1.1`** | `signingConfigs.create("release")` Kotlin DSL | Standard AGP 9 public DSL; no `kotlin-android` or legacy APIs needed. |
| **`minSdk = 26` / `targetSdk = 36`** | `AudioDeviceInfo` (`TYPE_USB_HEADSET` API 26+, `TYPE_BLE_HEADSET` API 31+) | Guard `TYPE_BLE_HEADSET` (and `TYPE_BLE_SPEAKER`) checks with `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` (API 31). |
| **`targetSdk = 36`** | `SCHEDULE_EXACT_ALARM` (API 31+ / denied by default API 33+) | Always guard `setExactAndAllowWhileIdle()` with `Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()`. |
| **`Room 2.8.5` + `KSP 2.3.16`** | `@AutoMigration(from = 1, to = 2)` | Requires `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/1.json` (already exported) and `2.json` generated at compile time. |

---

## Sources

- Context7 `/websites/developer_android_training_data-storage_room` — `@AutoMigration`, `exportSchema = true`, `room.schemaLocation` KSP setup (HIGH confidence)
- Official Android Developers (`developer.android.com`) via WebSearch:
  - `AudioManager.getDevices`, `AudioDeviceCallback`, `MediaPlayer.setPreferredDevice` (`AudioRouting`), `AudioDeviceInfo` API levels (MEDIUM confidence)
  - `AlarmManager` exact alarm restrictions (`SCHEDULE_EXACT_ALARM` vs `USE_EXACT_ALARM`), Android 14/15/16 background `ForegroundService` `location` WIU restriction, `ACTION_BOOT_COMPLETED` (MEDIUM confidence)
  - `FileProvider`, `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()`, `Intent.ACTION_VIEW` APK installation (MEDIUM confidence)
  - AGP Kotlin DSL `signingConfigs` with `keystore.properties` (MEDIUM confidence)

---
*Stack research for: Cheguei v1.1 (AUDIO-01, SCHED-01, UPD-01, REL-01)*
*Researched: 2026-12-29*
