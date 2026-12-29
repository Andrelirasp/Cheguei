# Phase 08: GitHub Releases In-App Auto-Update - Research

**Researched:** 2026-12-29
**Domain:** Android In-App Self-Update via GitHub Releases REST API, SHA-256 Verification, and FileProvider Installation
**Confidence:** MEDIUM (official AndroidX FileProvider docs via Context7; GitHub REST API & HyperOS behavior via web search; in-repo contracts verified directly from source files)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

#### 1. Manual Entry Point on Home (`UPD-01`)
- Add a discrete icon/action in the `HomeScreen` top bar (alongside the title / debug chip) that opens a compact modal/dialog (`UpdateSheet` or `AlertDialog`) showing the current installed version (`v${BuildConfig.VERSION_NAME}`), a *"Verificar atualizações"* button, last-check status, and download/verification progress.
- Avoid creating a dedicated Settings screen or cluttering the bottom of the alarm list for a single update feature.

#### 2. Automatic 24-Hour Check & Non-Blocking Prompt (`UPD-01`)
- On Home launch/start, if `>= 24h` have elapsed since the last check timestamp persisted in `PreferencesDataStore`, silently query GitHub `https://api.github.com/repos/Andrelirasp/Cheguei/releases/latest` on `Dispatchers.IO` without blocking alarm usage or monitoring.
- If a newer release tag is found (`SemVer` comparison against `BuildConfig.VERSION_NAME`) and hasn't been dismissed for this version, display a discrete non-blocking banner on `HomeScreen` (*"Nova versão disponível"*) with *"Atualizar"* and *"Depois"* actions (also accessible from the top-bar update icon/badge).
- Respect `24h` cooldown and network errors silently on auto-check (show clear error messages only when triggered manually).

#### 3. APK Download, Cache Hygiene & Strict SHA-256 Verification (`UPD-02`)
- Download the release `.apk` asset (matching `cheguei-v*.apk` or single `.apk` asset) and `checksum.txt` into `context.cacheDir/updates/` only after explicit user tap (*"Atualizar"* / *"Baixar e instalar"*).
- Clean up stale `.apk` / temporary files in `cacheDir/updates/` before starting a new download.
- Expose determinate download progress (`0f..1f` or bytes/MB) and a *"Cancelar"* action.
- Strictly verify the downloaded APK's SHA-256 (`MessageDigest.getInstance("SHA-256")`) against `checksum.txt`. If `checksum.txt` is missing, malformed, or the hash mismatches, delete the downloaded APK immediately, block installation, and display a clear error with *"Tentar novamente"*.

#### 4. Android 8+ Unknown Apps Permission & `FileProvider` Install (`UPD-02`)
- Add `REQUEST_INSTALL_PACKAGES` permission to `AndroidManifest.xml` and configure `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) exposing `cacheDir/updates/` via `res/xml/file_paths.xml`.
- After SHA-256 verification succeeds, check `packageManager.canRequestPackageInstalls()` (API 26+):
  - If `false`, show a short explanation (*"Permita que o Cheguei instale atualizações"*) before launching `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` (`package:${context.packageName}`).
  - Observe lifecycle `ON_RESUME` so that when the user returns from system settings with permission granted, the app automatically launches the system package installer (`Intent.ACTION_VIEW` with `application/vnd.android.package-archive` and `FLAG_GRANT_READ_URI_PERMISSION`) using the already-verified cached APK without re-downloading.

### Claude's Discretion
- Semantic version comparison helper (`SemVer` parsing stripping leading `v` and any `-debug` / `-suffix` safely).
- Exact HTTP timeout (`10s` connect/read) and `User-Agent` header (`Cheguei-Android/${BuildConfig.VERSION_NAME}`) for GitHub REST API requests using standard `HttpURLConnection` (zero new third-party HTTP dependencies needed unless justified).
- Exact icon choice (`Icons.Rounded.SystemUpdate` / `Icons.Rounded.NewReleases`) and M3 Dark styling matching existing `HomeScreen` banners.

### Deferred Ideas (OUT OF SCOPE)
- Dead-reckoning for tunnels/subways (`LOC-V2-01`) — deferred to v2.0.
- Full Settings screen — not needed while only update check lives outside alarm cards.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| UPD-01 | User can tap *"Verificar atualizações"* (plus automatic check max 1x/24h persisted in `PreferencesDataStore`) querying public GitHub `releases/latest` API without blocking normal alarm usage. | GitHub `releases/latest` `HttpURLConnection` client with `Accept: application/vnd.github+json`, `User-Agent`, `10_000` ms timeouts, `SemVer` comparator, `PreferencesDataStore` `last_update_check_ms` & `dismissed_update_tag`, non-blocking `HomeViewModel` coroutine + `HomeScreen` top-bar action & banner. |
| UPD-02 | When a newer version is available, the app downloads the APK to `cacheDir` with progress state, verifies SHA-256 against `checksum.txt`, guides Android 8+ `canRequestPackageInstalls()` permission, and launches the installer via `FileProvider` (`REQUEST_INSTALL_PACKAGES`). | Streaming `HttpURLConnection` downloader with HTTPS-only redirect handling (`objects.githubusercontent.com`), `Job` cancellation, `cacheDir/updates/` cleanup, `MessageDigest.getInstance("SHA-256")` strict verification against `sha256sum` `checksum.txt`, `REQUEST_INSTALL_PACKAGES` + `FileProvider` + `res/xml/file_paths.xml` + `ON_RESUME` auto-resume install flow. |
</phase_requirements>

## Summary

Phase 08 adds self-contained, zero-dependency in-app update discovery, cryptographic verification, and installation for Cheguei's direct GitHub Releases distribution (`BuildConfig.GITHUB_REPO = "Andrelirasp/Cheguei"`, verified at [app/build.gradle.kts:26](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts#L26)). Because Cheguei is distributed outside Google Play via `scripts/release.sh`, adding `REQUEST_INSTALL_PACKAGES` to `AndroidManifest.xml` does not conflict with Play Store policy and aligns with the project's offline-first, zero-billing architecture.

All networking, JSON parsing, SHA-256 hashing, and APK sharing can be implemented using standard JDK/Android SDK primitives (`HttpURLConnection`, `org.json.JSONObject`, `java.security.MessageDigest`, and `androidx.core.content.FileProvider`) with zero new Gradle dependencies. Keeping `HttpURLConnection` + `org.json.JSONObject` behind an injectable `UpdateDataSource` / `UpdateRepository` boundary ensures that `SemVer`, `ChecksumVerifier`, 24-hour cooldown logic, and `HomeViewModel` / `UpdateManager` state transitions remain 100% unit-testable on the JVM without Robolectric.

**Primary recommendation:** Implement an injectable `@Singleton UpdateManager` (or `UpdateRepository` + `UpdateStateHolder`) backed by `HttpURLConnection` (HTTPS-only, manual redirect loop, `10s` timeouts), pure-Kotlin `SemVer` + `ChecksumVerifier`, `PreferencesDataStore` keys for 24h throttling and dismissed version tags, and `FileProvider` (`${applicationId}.fileprovider`) with `ON_RESUME` permission resumption on `HomeScreen`.

## Project Constraints (from GEMINI.md)

- **UI Stack:** Jetpack Compose + Material 3 Dark Mode (`HomeScreen` top bar, `Surface` banners, `AlertDialog` / `ModalBottomSheet`).
- **DI & Persistence:** Hilt + Room + DataStore Preferences (`PreferencesDataStore`).
- **Toolchain (AGP 9.1.1):** Built-in Kotlin `2.2.10` with KSP `2.3.16`; do not apply `org.jetbrains.kotlin.android` or `kapt`.
- **Verification Gate:** After editing `.kt` files, run `./gradlew compileDebugKotlin` (and `./gradlew testDebugUnitTest`).
- **Codebase Config:** `app/build.gradle.kts` enables `isMinifyEnabled = true` for `release` builds ([app/build.gradle.kts:42](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts#L42)) and `unitTests.isIncludeAndroidResources = false` ([app/build.gradle.kts:58](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts#L58)).

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| GitHub `releases/latest` fetch & JSON parsing | Data (`data/update/`) | Domain (`domain/update/`) | Network I/O on `Dispatchers.IO` belongs in a data source; DTO mapping produces clean domain `ReleaseInfo`. |
| SemVer comparison & `checksum.txt` parsing | Domain (`domain/update/`) | — | Pure Kotlin logic with zero Android framework dependencies, enabling fast deterministic JVM unit tests. |
| Streaming APK download, cancellation & SHA-256 verification | Data (`data/update/`) | UI State (`ui/home/`) | File I/O in `context.cacheDir/updates/` and `MessageDigest` streaming run on `Dispatchers.IO` and emit `UpdateState` progress. |
| 24h cooldown & dismissed tag persistence | Data (`PreferencesDataStore`) | ViewModel (`HomeViewModel`) | `PreferencesDataStore` (`cheguei_preferences`) is the existing single source of truth for app-level preferences. |
| Update banner, modal dialog, `ON_RESUME` permission check & `FileProvider` install intent | UI (`ui/home/` / `HomeScreen`) | Android Manifest / `res/xml/file_paths.xml` | `canRequestPackageInstalls()`, `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, and `ACTION_VIEW` require an `Activity` `Context` and lifecycle observation. |

## Standard Stack

### Core (All Built-in — Zero New Dependencies)

| Component | Source / Version | Purpose | Why Standard |
|-----------|-----------------|---------|--------------|
| `java.net.HttpURLConnection` | Android SDK / JDK 17 | Query GitHub REST API & stream APK + `checksum.txt` | Native, zero-dependency HTTP client with explicit timeout, header, and redirect control. |
| `org.json.JSONObject` | Android SDK | Parse `releases/latest` JSON payload | Built into Android; sufficient for 4 top-level fields + `assets[]` array without adding `kotlinx-serialization` or `Gson`. |
| `java.security.MessageDigest` | JDK 17 (`SHA-256`) | Compute SHA-256 digest of downloaded APK | Streaming `8192`-byte buffer digest matches `sha256sum` output in `scripts/release.sh`. |
| `androidx.core.content.FileProvider` | `androidx.core:core-ktx:1.18.0` [VERIFIED: gradle/libs.versions.toml:6] | Expose `cacheDir/updates/*.apk` as `content://` URI | Required on Android 7+ (API 24+) to avoid `FileUriExposedException` when launching `ACTION_VIEW`. |
| `androidx.datastore.preferences` | `1.3.0` [VERIFIED: gradle/libs.versions.toml:12] | Persist `last_update_check_ms` and `dismissed_update_tag` | Already injected via `DatabaseModule` and `PreferencesDataStore`. |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `HttpURLConnection` + `org.json` | OkHttp + Retrofit / Ktor | Adds ~500KB+ dependencies and R8 rules for 2 simple GET endpoints; unnecessary bloat for Cheguei. |
| `Intent(Intent.ACTION_VIEW)` | `PackageInstaller` session API | `PackageInstaller` requires extra `BroadcastReceiver` status callbacks and `PendingIntent` boilerplate; `ACTION_VIEW` with `FileProvider` is standard, simpler, and explicitly specified in `08-CONTEXT.md`. |
| Raw `androidx.core.content.FileProvider` | Subclass `ChegueiFileProvider : FileProvider()` | Context7 AndroidX docs note extending `FileProvider` avoids rare manifest/OEM quirks, though `${applicationId}.fileprovider` with `androidx.core.content.FileProvider` also works. Either is trivial; subclassing `ChegueiFileProvider` is 1 line and extra safe. |

**Installation:** No new Gradle dependencies required.

## Package Legitimacy Audit

No external packages are being added in Phase 08. All capabilities use existing dependencies in `gradle/libs.versions.toml` and Android/JDK platform APIs.

## Architecture Patterns

### System Architecture Diagram

```
HomeScreen (ON_RESUME / Launch / Top-bar Icon)
    │
    ├──[>= 24h elapsed or Manual Tap]──► HomeViewModel / UpdateManager
    │                                         │
    │                                         ▼ (Dispatchers.IO)
    │                              GitHubReleaseClient (HttpURLConnection)
    │                              GET /repos/Andrelirasp/Cheguei/releases/latest
    │                                         │
    │                                         ▼
    │                              SemVer.isNewer(tag_name, VERSION_NAME)
    │                                         │
    │                    ┌────────────────────┴────────────────────┐
    │                    ▼ (Up to date / Silent error)             ▼ (Newer & not dismissed)
    │             UpdateState.UpToDate / Error              Non-blocking Banner / Dialog
    │                                                              │
    │                                                     [User taps "Atualizar"]
    │                                                              ▼
    │                                               Clean cacheDir/updates/
    │                                               Download APK + checksum.txt
    │                                               (Manual HTTPS redirect loop + progress)
    │                                                              │
    │                                                              ▼
    │                                               MessageDigest("SHA-256") == checksum.txt?
    │                                                   ┌──────────┴──────────┐
    │                                                   ▼ (Mismatch/Missing)  ▼ (Verified)
    │                                            Delete APK + Error     canRequestPackageInstalls()?
    │                                                                         ├── false ─► Explanation ─► Settings(ACTION_MANAGE_UNKNOWN_APP_SOURCES) ─► ON_RESUME
    │                                                                         └── true  ─► FileProvider.getUriForFile ─► Intent(ACTION_VIEW)
```

### Recommended Project Structure

```
app/src/main/
├── AndroidManifest.xml                    # REQUEST_INSTALL_PACKAGES + <provider> FileProvider
├── res/xml/file_paths.xml                 # <cache-path name="updates" path="updates/" />
└── java/dev/carloslira/cheguei/
    ├── domain/update/
    │   ├── SemVer.kt                      # Pure Kotlin SemVer parser & comparator
    │   ├── ChecksumParser.kt              # Pure Kotlin sha256sum line parser + hex validator
    │   └── UpdateModels.kt                # ReleaseInfo, UpdateState sealed interface
    ├── data/update/
    │   ├── GitHubReleaseClient.kt         # HttpURLConnection API + streaming download + SHA-256
    │   └── UpdateRepository.kt            # Coordinates DataStore cooldown, cache cleanup, download & verify
    └── ui/home/
        ├── HomeViewModel.kt               # Exposes UpdateState, triggers 24h auto-check & manual actions
        ├── HomeScreen.kt                  # Top-bar update icon/badge, non-blocking banner, ON_RESUME check
        └── UpdateDialog.kt                # Compact modal dialog with progress, cancel, error & install CTA
```

### Pattern 1: GitHub Releases REST API Client (`HttpURLConnection`)

**Endpoint & Headers** `[CITED: docs.github.com]`:
- URL: `https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest`
  - `BuildConfig.GITHUB_REPO` is `"Andrelirasp/Cheguei"` (`[VERIFIED: app/build.gradle.kts:26]`).
- Required/Recommended Headers:
  - `Accept: application/vnd.github+json`
  - `X-GitHub-Api-Version: 2022-11-28`
  - `User-Agent: Cheguei-Android/${BuildConfig.VERSION_NAME}` (GitHub rejects requests without `User-Agent` with `403`).
- Timeouts: `connectTimeout = 10_000`, `readTimeout = 10_000` (ms).
- Rate Limiting: Unauthenticated requests are limited to **60 requests/hour per IP** (`x-ratelimit-remaining`, `x-ratelimit-reset`). HTTP `403` (with `x-ratelimit-remaining: 0`) or `429` should map to a friendly rate-limit error on manual check and fail silently on 24h auto-check. HTTP `404` occurs if no non-draft/non-prerelease GitHub Release exists yet.
- JSON Fields to Parse (`org.json.JSONObject`):
  - `tag_name` (`String`, e.g. `"v1.1.0"`)
  - `body` (`optString("body", "")` — release notes)
  - `html_url` (`optString("html_url", "")`)
  - `draft` / `prerelease` (`optBoolean`, though `/releases/latest` already excludes drafts and prereleases)
  - `assets` (`JSONArray`): iterate objects reading `name`, `browser_download_url`, `size` (`optLong("size", -1L)`).
- Asset Matching against `scripts/release.sh` (`[VERIFIED: scripts/release.sh:144-146]`):
  - `APK_NAME="cheguei-${TAG}.apk"` and `CHECKSUM_FILE="$DIST_DIR/checksum.txt"`.
  - Match APK asset by `name == "cheguei-$tagName.apk"` or fallback to single asset ending with `.apk` (case-insensitive).
  - Match checksum asset by `name == "checksum.txt"`.
  - If either the `.apk` asset or `checksum.txt` is missing from the release, fail cleanly (cannot verify SHA-256 without `checksum.txt`).

### Pattern 2: SemVer Comparison (`tag_name` vs `BuildConfig.VERSION_NAME`)

- `BuildConfig.VERSION_NAME` is `"1.0.0"` (`[VERIFIED: app/build.gradle.kts:24]`), and `scripts/release.sh` enforces `TAG="v${VERSION_NAME}"` with regex `^v[0-9]+\.[0-9]+\.[0-9]+(-[0-9A-Za-z.-]+)?$` (`[VERIFIED: scripts/release.sh:50-56]`).
- Parsing rules for `SemVer.parse(raw: String)`:
  1. `trim()` and strip a single leading `'v'` or `'V'`.
  2. Strip any `+buildMetadata` suffix first (`substringBefore('+')`).
  3. Split `-prerelease` suffix (`substringBefore('-')`) — e.g., `"1.0.0-debug"` or `"1.1.0-rc.1"` -> core `"1.0.0"`.
  4. Split core by `'.'` and require 3 non-negative integers (`major`, `minor`, `patch`).
  5. Compare `(major, minor, patch)` numerically.
  6. Note on prereleases: If core versions are equal (e.g., installed `1.1.0-debug` vs release `v1.1.0`, or `1.1.0-rc.1` vs `v1.1.0`), a non-prerelease release is newer than a prerelease, while `1.0.0-debug` vs `v1.0.0` in debug builds shouldn't loop infinitely unless intended; simplest safe rule: compare `(major, minor, patch)` numerically (`remote > local`), and optionally treat `localHasPrerelease && !remoteHasPrerelease && remoteCore == localCore` only if `BuildConfig.DEBUG` is false (or keep strict `remoteCore > localCore` so debug builds don't prompt for the same version). Documenting this clearly avoids debug-build annoyance!

### Pattern 3: Streaming Download, Redirects, Cancellation & Cache Hygiene

- **Directory:** `File(context.cacheDir, "updates")`.
- **Cleanup:** Before starting a new download, delete all existing files inside `cacheDir/updates/` (`updatesDir.listFiles()?.forEach { it.delete() }`).
- **Temp File:** Download to `cheguei-download.apk.tmp` (or `<sanitized>.tmp`) and rename/verify before exposing as `cheguei-update.apk`. On any exception, cancellation (`CancellationException`), HTTP error, or checksum mismatch, delete the `.tmp`/`.apk` file in a `finally` / `catch` block (rethrow `CancellationException`!).
- **Manual Redirect Loop (HTTPS-Only):**
  - GitHub release asset URLs (`https://github.com/Andrelirasp/Cheguei/releases/download/...`) respond with `302 Found` pointing to `https://objects.githubusercontent.com/...`.
  - Use `conn.instanceFollowRedirects = false` and follow up to 5 `301/302/303/307/308` redirects manually, **rejecting any non-`https://` `Location` URL** (security requirement!).
  - Do **not** forward `Accept: application/vnd.github+json` or auth headers to CDN redirects; only set `User-Agent`.
- **Progress & Cancellation:**
  - Read `contentLength = conn.contentLengthLong` (fallback to asset `size` from GitHub API if `<= 0L`).
  - Loop with `8192`-byte buffer, calling `currentCoroutineContext().ensureActive()` on each chunk so *"Cancelar"* aborts the stream immediately.
  - Throttle UI progress updates (e.g., emit every `>= 64 KB` or `>= 100 ms` or `1%` change) to avoid flooding Compose recompositions.

### Pattern 4: Strict SHA-256 Verification

- `scripts/release.sh` generates `checksum.txt` via:
  ```bash
  (cd "$DIST_DIR" && sha256sum "$APK_NAME" > checksum.txt)
  ```
  (`VERIFIED: scripts/release.sh:149`).
- Output format is `<64-lowercase-hex>  <filename>\n` (two spaces between hash and filename).
- `ChecksumParser.extractExpectedSha256(content: String, expectedFileName: String? = null)`:
  - Trim lines, ignore blank lines.
  - If multiple lines exist and `expectedFileName` is provided, prefer the line whose filename token matches `expectedFileName`; otherwise take the first valid line.
  - Extract the first whitespace-separated token (`line.trim().split(Regex("\\s+")).firstOrNull()`).
  - Validate with `Regex("^[0-9a-fA-F]{64}$")` and normalize to `.lowercase()`. Return `null` if invalid/missing.
- Compute actual APK hash by streaming the downloaded file through `MessageDigest.getInstance("SHA-256")` with an `8192`-byte buffer and formatting bytes as `%02x`.
- Compare `actualHash == expectedHash` (case-insensitive / both lowercase). If `false` or `expectedHash == null`, **delete the APK immediately** and emit `UpdateState.Error`.

### Pattern 5: `REQUEST_INSTALL_PACKAGES`, `FileProvider` & `ON_RESUME` Flow

1. **`AndroidManifest.xml` (`[VERIFIED: app/src/main/AndroidManifest.xml:1-60]`):**
   - Add `<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />`.
   - Inside `<application>`, add:
     ```xml
     <provider
         android:name="androidx.core.content.FileProvider"
         android:authorities="${applicationId}.fileprovider"
         android:exported="false"
         android:grantUriPermissions="true">
         <meta-data
             android:name="android.support.FILE_PROVIDER_PATHS"
             android:resource="@xml/file_paths" />
     </provider>
     ```
     `[CITED: developer.android.com/reference/androidx/core/content/FileProvider]`
2. **`res/xml/file_paths.xml`:**
   ```xml
   <?xml version="1.0" encoding="utf-8"?>
   <paths>
       <cache-path
           name="updates"
           path="updates/" />
   </paths>
   ```
   `[CITED: developer.android.com/reference/androidx/core/content/FileProvider]`
3. **Permission Check & `ON_RESUME` Resumption:**
   - `HomeScreen.kt` already has a `DisposableEffect(lifecycleOwner, viewModel)` observing `Lifecycle.Event.ON_RESUME` (`[VERIFIED: app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt:112-122]`).
   - Track `pendingInstallAfterPermission: Boolean` (or `UpdateState.AwaitingInstallPermission(apkFile)`).
   - When SHA-256 succeeds:
     - If `context.packageManager.canRequestPackageInstalls()` is `true`: launch `Intent(Intent.ACTION_VIEW)` immediately.
     - If `false`: show explanation (*"Permita que o Cheguei instale atualizações"*) with action button launching:
       ```kotlin
       Intent(
           Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
           Uri.parse("package:${context.packageName}"),
       )
       ```
       and mark `pendingInstallAfterPermission = true`.
   - On `ON_RESUME`: if `pendingInstallAfterPermission` is `true` and `context.packageManager.canRequestPackageInstalls()` is now `true`, clear the flag and launch the installer using the already-verified cached APK.
4. **Launching the Installer:**
   ```kotlin
   val apkUri = FileProvider.getUriForFile(
       context,
       "${context.packageName}.fileprovider",
       verifiedApkFile,
   )
   val installIntent = Intent(Intent.ACTION_VIEW).apply {
       setDataAndType(apkUri, "application/vnd.android.package-archive")
       addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
       addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
   }
   context.startActivity(installIntent)
   ```

### Anti-Patterns to Avoid

- **Using `file://` URI:** Throws `FileUriExposedException` on API 24+ (`minSdk` is `26`). Always use `FileProvider.getUriForFile(...)`.
- **Using `WorkManager` or background silent APK downloads:** Explicitly out of scope (`REQUIREMENTS.md` / `08-CONTEXT.md`); only check metadata on 24h cadence and download APK on explicit user tap.
- **Calling `org.json.JSONObject` in pure JVM unit tests:** `app/build.gradle.kts` sets `unitTests.isIncludeAndroidResources = false`; `org.json` in `android.jar` is an unmocked stub in local JVM tests. Isolate `org.json` inside `GitHubReleaseClient` and test `SemVer`, `ChecksumParser`, `UpdateRepository`, and `HomeViewModel` via fakes/mocks.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Content URI sharing for APK | Custom `ContentProvider` or `file://` URI | `androidx.core.content.FileProvider` + `res/xml/file_paths.xml` | Handles `grantUriPermissions` and SELinux/scoped storage rules safely. |
| Cryptographic hashing | Custom CRC/MD5 or third-party hash lib | `java.security.MessageDigest.getInstance("SHA-256")` | Standard FIPS-approved JDK primitive matching `sha256sum`. |
| HTTP client / JSON parser | Custom socket HTTP or adding Retrofit/Ktor | `java.net.HttpURLConnection` + `org.json.JSONObject` | Zero APK size overhead and zero new R8 rules. |

## Common Pitfalls

### Pitfall 1: Path Traversal / Arbitrary Filename from GitHub Asset `name`
**What goes wrong:** Writing the downloaded file using `File(updatesDir, asset.name)` without sanitizing `asset.name` could allow `../` if an asset name were crafted.
**How to avoid:** Always write to a fixed internal filename (e.g., `File(updatesDir, "cheguei-update.apk")` / `"cheguei-update.apk.tmp"`) rather than trusting remote `asset.name` for the local filesystem path.

### Pitfall 2: Non-HTTPS Redirects or Downgrade
**What goes wrong:** Relying blindly on `instanceFollowRedirects = true` can fail or allow unexpected redirects.
**How to avoid:** Set `instanceFollowRedirects = false`, validate every `Location` header starts with `https://` (`URL(location).protocol == "https"`), and cap redirects at `5`.

### Pitfall 3: `org.json.JSONObject` Stub Failure in JVM Unit Tests
**What goes wrong:** Running `./gradlew testDebugUnitTest` on a class that directly instantiates `JSONObject` fails with `java.lang.RuntimeException: Method ... in org.json.JSONObject not mocked` because `unitTests.isIncludeAndroidResources = false`.
**How to avoid:** Keep `JSONObject` parsing inside `GitHubReleaseClient` (behind an interface like `GitHubReleaseDataSource`), and unit-test `UpdateRepository`, `SemVer`, `ChecksumParser`, and `HomeViewModel` using fake/mocked `GitHubReleaseDataSource`.

### Pitfall 4: Xiaomi / HyperOS / MIUI Install Permission & Security Scanner
**What goes wrong:** On Xiaomi HyperOS/MIUI devices, `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` opens Xiaomi's custom *Special permissions > Install unknown apps* menu, and after granting it, HyperOS's built-in `Security` app (`com.miui.securitycenter`) intercepts `ACTION_VIEW` with a scan + 10-second countdown prompt. Additionally, if the user denies or backs out, `canRequestPackageInstalls()` remains `false`.
**How to avoid:**
- Wrap `startActivity(settingsIntent)` and `startActivity(installIntent)` in `try/catch (ActivityNotFoundException)` (consistent with existing `HomeScreen.kt` settings helpers).
- On `ON_RESUME`, check `canRequestPackageInstalls()` again: if still `false`, keep the verified APK cached and let the user re-tap *"Permitir e instalar"* without re-downloading.
- Do not assume `startActivity(installIntent)` means the user finished installing; keep the UI state clean (e.g., return to ready-to-install or dismiss dialog).

### Pitfall 5: R8 Shrinking in Release Builds
**What goes wrong:** `app/build.gradle.kts` has `isMinifyEnabled = true` for `release`.
**How to avoid:** Because we use `org.json.JSONObject` (no reflection-based Gson/Moshi DTOs) and `androidx.core.content.FileProvider` (manifest-declared), no extra ProGuard keep rules are needed beyond standard AndroidX consumer rules. Still verify `assembleRelease` passes if testing release builds.

## Security Domain

`security_enforcement` is enabled (`true` in `.planning/config.json`).

### Applicable ASVS Categories

| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Public GitHub `releases/latest` endpoint (no tokens/credentials embedded) |
| V3 Session Management | no | Stateless REST GET |
| V4 Access Control | yes | `FileProvider` `android:exported="false"`, `FLAG_GRANT_READ_URI_PERMISSION`, `<cache-path>` scoped strictly to `updates/` |
| V5 Input Validation | yes | Strict `SemVer` regex/numeric parsing, strict 64-hex SHA-256 regex, fixed local filenames (no path traversal) |
| V6 Cryptography | yes | `MessageDigest.getInstance("SHA-256")` strict verification before install; delete APK on mismatch |
| V10 / Transport | yes | HTTPS-only for API URL, `checksum.txt`, and all manual redirects (`https://`) |

### Known Threat Patterns for Android Self-Updater

| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Tampered or MITM APK replacement | Tampering | HTTPS-only + strict SHA-256 verification against `checksum.txt`; delete APK & block install on mismatch/missing checksum |
| Path traversal via asset filename | Tampering | Ignore remote `asset.name` when creating local `File` in `cacheDir/updates/`; use fixed filename |
| Exposed internal files via `FileProvider` | Information Disclosure | Scope `res/xml/file_paths.xml` to `<cache-path name="updates" path="updates/" />` (not `.`), `exported="false"` |
| DoS / unbounded disk usage | Denial of Service | Clean `cacheDir/updates/` before every download; cancelable coroutine `Job` |

## Validation Architecture

`workflow.nyquist_validation` is `true` in `.planning/config.json`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit `4.13.2` + MockK `1.14.13` + Turbine `1.2.1` + `kotlinx-coroutines-test` `1.11.0` [VERIFIED: gradle/libs.versions.toml:16-18] |
| Config file | `app/build.gradle.kts` (`unitTests.isIncludeAndroidResources = false`) |
| Quick run command | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.update.*"` |
| Full suite command | `./gradlew testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| UPD-01 | `SemVer` parses `v1.1.0`, `1.0.0-debug`, compares major/minor/patch safely | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.update.SemVerTest"` | ❌ Wave 0 |
| UPD-01 | 24h cooldown check (`< 24h` skips, `>= 24h` queries), silent auto-check error, manual error surfaced, dismiss version tag | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.data.update.UpdateRepositoryTest"` | ❌ Wave 0 |
| UPD-01 | `HomeViewModel` auto-check on init, manual check, dismiss banner, `UpdateState` transitions | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.ui.home.HomeViewModelTest"` | ✅ (extend existing) |
| UPD-02 | `ChecksumParser` parses `sha256sum` (`<hex>  <name>`) & raw hex, rejects malformed; `MessageDigest` SHA-256 verification deletes APK on mismatch | unit | `./gradlew testDebugUnitTest --tests "dev.carloslira.cheguei.domain.update.ChecksumVerifierTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin` + targeted unit test class
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd-verify-work`

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/update/SemVerTest.kt` — covers `UPD-01`
- [ ] `app/src/test/java/dev/carloslira/cheguei/domain/update/ChecksumVerifierTest.kt` — covers `UPD-02`
- [ ] `app/src/test/java/dev/carloslira/cheguei/data/update/UpdateRepositoryTest.kt` — covers `UPD-01` & `UPD-02` (24h cooldown, cleanup, SHA-256 fail deletes file)
- [ ] Extend `app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt` — covers `UPD-01` & `UPD-02` UI state transitions

## Environment Availability

Step 2.6: SKIPPED (no external tools, servers, or new SDKs required beyond existing JDK/Gradle/Android SDK).

## Open Questions

None — all technical decisions and repository contracts are verified.

## Sources

### Primary (HIGH/MEDIUM confidence)
- Context7 `/websites/developer_android_reference_androidx` — `FileProvider`, `<cache-path>`, `getUriForFile`, `grantUriPermissions` (MEDIUM confidence)
- In-repo files: `app/build.gradle.kts`, `scripts/release.sh`, `app/src/main/AndroidManifest.xml`, `PreferencesDataStore.kt`, `HomeScreen.kt`, `HomeViewModel.kt`, `gradle/libs.versions.toml`

### Secondary (MEDIUM/LOW confidence)
- Official GitHub REST API docs (`docs.github.com` via WebSearch) — `GET /repos/{owner}/{repo}/releases/latest`, `Accept: application/vnd.github+json`, 60 req/hr unauthenticated rate limit
- Android `REQUEST_INSTALL_PACKAGES`, `canRequestPackageInstalls()`, `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, `HttpURLConnection` redirect behavior (`objects.githubusercontent.com`), and Xiaomi HyperOS/MIUI install permission behavior via WebSearch

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; existing BOM/SDK versions verified in `gradle/libs.versions.toml`
- Architecture: HIGH — matches existing `PreferencesDataStore` + `HomeViewModel` + `HomeScreen` patterns
- Pitfalls: MEDIUM — `org.json` JVM test stub verified in `app/build.gradle.kts`; HyperOS behavior via web search

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (30 days — stable Android/GitHub APIs)
