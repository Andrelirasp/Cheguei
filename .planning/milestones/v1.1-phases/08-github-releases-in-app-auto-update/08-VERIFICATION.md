---
phase: 08-github-releases-in-app-auto-update
verified: 2026-12-29T22:20:00Z
status: passed
score: 9/9 must-haves verified
covered_files:
  - ".planning/phases/08-github-releases-in-app-auto-update/08-01-PLAN.md"
  - ".planning/phases/08-github-releases-in-app-auto-update/08-01-SUMMARY.md"
  - ".planning/phases/08-github-releases-in-app-auto-update/08-02-PLAN.md"
  - ".planning/phases/08-github-releases-in-app-auto-update/08-02-SUMMARY.md"
  - "app/src/main/AndroidManifest.xml"
  - "app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt"
  - "app/src/main/java/dev/carloslira/cheguei/data/update/GitHubReleaseClient.kt"
  - "app/src/main/java/dev/carloslira/cheguei/data/update/UpdateRepository.kt"
  - "app/src/main/java/dev/carloslira/cheguei/domain/update/ChecksumVerifier.kt"
  - "app/src/main/java/dev/carloslira/cheguei/domain/update/SemVer.kt"
  - "app/src/main/java/dev/carloslira/cheguei/domain/update/UpdateModels.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/update/ApkInstaller.kt"
  - "app/src/main/java/dev/carloslira/cheguei/ui/update/UpdateDialog.kt"
  - "app/src/main/res/values/strings.xml"
  - "app/src/main/res/xml/file_paths.xml"
  - "app/src/test/java/dev/carloslira/cheguei/data/update/UpdateRepositoryTest.kt"
  - "app/src/test/java/dev/carloslira/cheguei/domain/update/ChecksumVerifierTest.kt"
  - "app/src/test/java/dev/carloslira/cheguei/domain/update/SemVerTest.kt"
  - "app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt"
covered_digest: "v4:sha256:25264ebac69a19705f995f3b1d503e1f34d4af67cab3f790e0c7d232f0d8941f"
behavior_unverified: 0
overrides_applied: 0
human_verification:
  - test: "End-to-end GitHub Release download, SHA-256 verification, and Android 8+ unknown-apps permission flow on physical device"
    expected: "Tapping 'Atualizar' downloads the signed APK with determinate progress, verifies SHA-256 against checksum.txt, prompts for 'Instalar apps desconhecidos' if disabled, and upon returning from Android Settings (ON_RESUME) automatically launches the system PackageInstaller via FileProvider without re-downloading."
    why_human: "Requires live GitHub Releases network download and Android OS PackageInstaller / Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES UI on a physical device."
  - test: "HomeScreen update icon badge, non-blocking banner, and UpdateDialog M3 Dark visual layout"
    expected: "Top-bar update icon shows a subtle badge dot when a newer release exists; 'Nova versão disponível' banner ('Atualizar' / 'Depois') does not block alarm toggling/creation; UpdateDialog displays vX.Y.Z, last-check status, and clear Portuguese copy."
    why_human: "Compose UI layout, contrast, and interaction feel require visual inspection on device."
---

# Phase 08: GitHub Releases In-App Auto-Update Verification Report

**Phase Goal:** Let users discover, verify, and install newer signed Cheguei releases directly from GitHub Releases without interrupting normal alarm usage.
**Verified:** 2026-12-29T22:20:00Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | ------- | -------- | ---------- |
| 1 | `SemVer` parses leading `'v'`, build metadata (`+`), and `-debug`/`-rc` suffixes safely and compares `(major, minor, patch)` numerically | ✓ VERIFIED | `SemVer.kt` strips `v`/`V`, `+build`, `-prerelease`; 3 tests in `SemVerTest.kt` pass |
| 2 | `ChecksumVerifier` parses `sha256sum` lines (`<64-hex>  <filename>`) or raw 64-hex strings and verifies APK files via `MessageDigest` SHA-256 | ✓ VERIFIED | `ChecksumVerifier.kt` streams 8192-byte chunks into `MessageDigest.getInstance("SHA-256")`; 4 tests in `ChecksumVerifierTest.kt` pass |
| 3 | `UpdateRepository` enforces 24-hour cooldown via `PreferencesDataStore`, cleans `cacheDir/updates/` before downloading, and deletes the APK immediately if `checksum.txt` is missing, malformed, or mismatches | ✓ VERIFIED | `UpdateRepository.kt` enforces `CHECK_COOLDOWN_MS = 24h`, calls `cleanDirectory(updatesDir)`, and deletes `.tmp`/`.apk` in `catch (t: Throwable)`; 6 tests in `UpdateRepositoryTest.kt` pass |
| 4 | `GitHubReleaseClient` uses `HttpURLConnection` with 10s timeouts, `Cheguei-Android` User-Agent, HTTPS-only manual redirect loop, and isolated `org.json` parsing | ✓ VERIFIED | `GitHubReleaseClient.kt` sets `TIMEOUT_MS = 10_000`, `MAX_REDIRECTS = 5`, `instanceFollowRedirects = false`, rejects non-`https://` URLs/redirects and non-`https://` assets |
| 5 | `AndroidManifest` declares `REQUEST_INSTALL_PACKAGES` and `FileProvider` (`${applicationId}.fileprovider`) scoped strictly to `cacheDir/updates/` via `res/xml/file_paths.xml` | ✓ VERIFIED | `AndroidManifest.xml` lines 13, 59-67; `res/xml/file_paths.xml` `<cache-path name="updates" path="updates/" />` |
| 6 | `HomeViewModel` silently triggers the 24h auto-check on launch without blocking alarm management or monitoring | ✓ VERIFIED | `HomeViewModel.kt` calls `launchSilentUpdateCheck()` in `init`; verified in `HomeViewModelTest.kt` |
| 7 | `HomeScreen` displays a discrete top-bar update icon with badge/dot when an update is available and a non-blocking *"Nova versão disponível"* banner with *"Atualizar"* and *"Depois"* actions | ✓ VERIFIED | `HomeScreen.kt` renders `BadgedBox` + `Icons.Rounded.SystemUpdate` and `UpdateAvailableBanner` (`Atualizar` / `Depois`) |
| 8 | `UpdateDialog` shows current installed version `vX.Y.Z`, *"Verificar atualizações"* button, last-check status, determinate download progress with *"Cancelar"*, and error/retry state | ✓ VERIFIED | `UpdateDialog.kt` renders all `UpdatePhase` states (`Idle`, `Checking`, `UpToDate`, `Available`, `Downloading`, `Verifying`, `AwaitingInstallPermission`, `ReadyToInstall`, `Error`) |
| 9 | After SHA-256 verification succeeds, if `canRequestPackageInstalls()` is false, the UI explains the permission before opening `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` and `ON_RESUME` auto-launches the `FileProvider` installer without re-downloading | ✓ VERIFIED | `HomeViewModel.refreshPermissionAndBatteryStatus()` transitions `AwaitingInstallPermission` -> `ReadyToInstall` on `ON_RESUME`; `HomeScreen` `LaunchedEffect` calls `ApkInstaller.launchApkInstaller` |

**Score:** 9/9 truths verified (physical-device UAT required for real GitHub release download + Android 8+ PackageInstaller)

### Required Artifacts

| Artifact | Expected | Status | Details |
| ---------- | ---------- | -------- | --------- |
| `app/src/main/java/dev/carloslira/cheguei/domain/update/SemVer.kt` | Pure Kotlin SemVer parser and comparator | ✓ VERIFIED | Substantive, tested by `SemVerTest` |
| `app/src/main/java/dev/carloslira/cheguei/domain/update/ChecksumVerifier.kt` | Pure Kotlin checksum.txt parser and SHA-256 verifier | ✓ VERIFIED | Substantive, tested by `ChecksumVerifierTest` |
| `app/src/main/java/dev/carloslira/cheguei/domain/update/UpdateModels.kt` | `ReleaseInfo`, `UpdateDownloadState`, `UpdateCheckResult`, `UpdateErrorReason` | ✓ VERIFIED | Substantive, wired across domain/data/ui |
| `app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` | `lastUpdateCheckEpochMs` & `dismissedUpdateVersion` keys | ✓ VERIFIED | Substantive, wired to `UpdateRepository` & `HomeViewModel` |
| `app/src/main/java/dev/carloslira/cheguei/data/update/GitHubReleaseClient.kt` | Zero-dependency `HttpsURLConnection` client | ✓ VERIFIED | Substantive, HTTPS-only redirect loop, 10s timeouts |
| `app/src/main/java/dev/carloslira/cheguei/data/update/UpdateRepository.kt` | 24h cooldown, cache cleanup, progress Flow, SHA-256 verify | ✓ VERIFIED | Substantive, tested by `UpdateRepositoryTest` |
| `app/src/main/java/dev/carloslira/cheguei/ui/update/ApkInstaller.kt` | Unknown-apps permission check & `FileProvider` `ACTION_VIEW` | ✓ VERIFIED | Substantive, wired in `HomeScreen` & `HomeViewModel` |
| `app/src/main/AndroidManifest.xml` | `REQUEST_INSTALL_PACKAGES` & `FileProvider` | ✓ VERIFIED | `exported="false"`, `grantUriPermissions="true"` |
| `app/src/main/res/xml/file_paths.xml` | `<cache-path name="updates" path="updates/" />` | ✓ VERIFIED | Scoped strictly to `cacheDir/updates/` |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` | `UpdateUiState` & `UpdatePhase` | ✓ VERIFIED | Substantive, integrated into `HomeUiState` |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt` | Update state machine & `ON_RESUME` transition | ✓ VERIFIED | Substantive, tested by `HomeViewModelTest` |
| `app/src/main/java/dev/carloslira/cheguei/ui/update/UpdateDialog.kt` | M3 Dark `AlertDialog` for check/download/permission/error | ✓ VERIFIED | Substantive, plain `Text` rendering |
| `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` | Top-bar badge, non-blocking banner, `ON_RESUME` installer | ✓ VERIFIED | Substantive, wired to `HomeViewModel` & `ApkInstaller` |
| `app/src/main/res/values/strings.xml` | Portuguese (`pt-BR`) update strings | ✓ VERIFIED | All 29 `update_*` strings present |

### Key Link Verification

| From | To | Via | Status | Details |
| ------ | ---- | ----- | -------- | --------- |
| `UpdateRepository.kt` | `PreferencesDataStore.kt` | `lastUpdateCheckEpochMs`, `dismissedUpdateVersion` | ✓ WIRED | Reads/writes both keys directly |
| `UpdateRepository.kt` | `GitHubReleaseClient.kt` | `ReleaseRemoteDataSource` (`fetchLatestRelease`, `downloadText`, `downloadFile`) | ✓ WIRED | Hilt injects `GitHubReleaseClient` |
| `ApkInstaller.kt` | `res/xml/file_paths.xml` | `FileProvider.getUriForFile("${context.packageName}.fileprovider")` | ✓ WIRED | Matches `AndroidManifest.xml` `<provider>` |
| `HomeViewModel.kt` | `UpdateRepository.kt` | `checkForUpdate`, `dismissVersion`, `downloadAndVerify` | ✓ WIRED | Tested in `HomeViewModelTest` |
| `HomeScreen.kt` | `ApkInstaller.kt` | `launchApkInstaller` & `openUnknownAppSourcesSettings` | ✓ WIRED | Triggered on `ReadyToInstall` & permission button |
| `HomeScreen.kt` | `UpdateDialog.kt` | `isUpdateDialogOpen` & state/action callbacks | ✓ WIRED | Renders `UpdateDialog` cleanly |

### Behavioral Spot-Checks

| Behavior | Command | Result | Status |
|----------|---------|--------|--------|
| Full Kotlin compilation & JVM unit test suite | `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --rerun-tasks` | `BUILD SUCCESSFUL in 15s` — 122 tests run, 0 failures, 0 errors, 0 skipped (`SemVerTest`: 3, `ChecksumVerifierTest`: 4, `UpdateRepositoryTest`: 6, `HomeViewModelTest`: 14) | ✓ PASS |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| `UPD-01` | `08-01`, `08-02` | Manual *"Verificar atualizações"* + max 1x/24h automatic check persisted in `PreferencesDataStore` querying public GitHub `releases/latest` | ✓ SATISFIED | `UpdateRepository`, `GitHubReleaseClient`, `PreferencesDataStore`, `HomeViewModel`, `HomeScreen`, `UpdateDialog` |
| `UPD-02` | `08-01`, `08-02` | Download APK to `cacheDir` with progress, verify SHA-256 against `checksum.txt`, guide Android 8+ `canRequestPackageInstalls()`, launch installer via `FileProvider` | ✓ SATISFIED (pending device UAT) | `UpdateRepository`, `ChecksumVerifier`, `ApkInstaller`, `AndroidManifest.xml`, `file_paths.xml`, `HomeScreen` |

### Security & Guardrails Audit

- **HTTPS-only redirects:** `GitHubReleaseClient.openHttpsConnectionFollowingRedirects` enforces `https://` on initial URL and every redirect `Location` (max 5 redirects, `instanceFollowRedirects = false`); `parseReleaseJson` skips non-`https://` asset URLs.
- **Fixed cache filename:** `UpdateRepository` writes strictly to `cheguei-update.apk.tmp` and renames to `cheguei-update.apk` inside `cacheDir/updates/`, ignoring remote `asset.name` as a filesystem path.
- **SHA-256 delete-on-failure:** `UpdateRepository.downloadAndVerify` deletes `tempFile` and `finalFile` in `catch (t: Throwable)` and before throwing `ChecksumMismatchException`.
- **`FileProvider` scoping:** `res/xml/file_paths.xml` exposes only `<cache-path name="updates" path="updates/" />`; `AndroidManifest.xml` sets `android:exported="false"` and `android:grantUriPermissions="true"`.
- **Zero new Gradle dependencies:** `gradle/libs.versions.toml` and `app/build.gradle.kts` unchanged in Phase 08.
- **No `ACCESS_BACKGROUND_LOCATION`:** Verified absent across `app/src/`.
- **No debt markers:** Zero `TBD`/`FIXME`/`XXX` markers in Phase 08 files.

### Human Verification Required

1. **End-to-end GitHub Release download & Android 8+ PackageInstaller handoff**
   - **Test:** Install build on a physical Android 8+ device, open `UpdateDialog` (or trigger update banner against a live GitHub release), tap *"Atualizar"* / *"Baixar e instalar"*, verify determinate progress, and exercise *"Instalar apps desconhecidos"* Settings flow + `ON_RESUME` auto-launch.
   - **Expected:** APK downloads, passes SHA-256 verification, prompts for unknown-apps permission if disabled, and automatically launches the system PackageInstaller on return without re-downloading.
   - **Why human:** Requires live GitHub Releases network download and Android OS PackageInstaller / Settings UI.

2. **HomeScreen M3 Dark banner, badge & dialog visual check**
   - **Test:** Inspect `HomeScreen` top-bar `SystemUpdate` badge, *"Nova versão disponível"* banner, and `UpdateDialog` on device.
   - **Expected:** Clean M3 Dark hierarchy, non-blocking alarm list interaction, and clear Portuguese copy.
   - **Why human:** Visual layout and contrast require human inspection.

---

*Verified: 2026-12-29T22:20:00Z*
*Verifier: the agent (gsd-verifier)*
