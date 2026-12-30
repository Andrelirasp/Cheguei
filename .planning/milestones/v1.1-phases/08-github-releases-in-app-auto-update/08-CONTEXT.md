# Phase 8: GitHub Releases In-App Auto-Update - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Let users discover, verify, and install newer signed Cheguei releases directly from GitHub Releases (`BuildConfig.GITHUB_REPO = "Andrelirasp/Cheguei"`) without interrupting normal alarm management or background GPS monitoring (`UPD-01`, `UPD-02`).

Does NOT include Play Store integration, background silent APK downloads without user tap, or dead-reckoning (`LOC-V2-01`).

</domain>

<decisions>
## Implementation Decisions

### 1. Manual Entry Point on Home (`UPD-01`)
- Add a discrete icon/action in the `HomeScreen` top bar (alongside the title / debug chip) that opens a compact modal/dialog (`UpdateSheet` or `AlertDialog`) showing the current installed version (`v${BuildConfig.VERSION_NAME}`), a *"Verificar atualizações"* button, last-check status, and download/verification progress.
- Avoid creating a dedicated Settings screen or cluttering the bottom of the alarm list for a single update feature.

### 2. Automatic 24-Hour Check & Non-Blocking Prompt (`UPD-01`)
- On Home launch/start, if `>= 24h` have elapsed since the last check timestamp persisted in `PreferencesDataStore`, silently query GitHub `https://api.github.com/repos/Andrelirasp/Cheguei/releases/latest` on `Dispatchers.IO` without blocking alarm usage or monitoring.
- If a newer release tag is found (`SemVer` comparison against `BuildConfig.VERSION_NAME`) and hasn't been dismissed for this version, display a discrete non-blocking banner on `HomeScreen` (*"Nova versão disponível"*) with *"Atualizar"* and *"Depois"* actions (also accessible from the top-bar update icon/badge).
- Respect `24h` cooldown and network errors silently on auto-check (show clear error messages only when triggered manually).

### 3. APK Download, Cache Hygiene & Strict SHA-256 Verification (`UPD-02`)
- Download the release `.apk` asset (matching `cheguei-v*.apk` or single `.apk` asset) and `checksum.txt` into `context.cacheDir/updates/` only after explicit user tap (*"Atualizar"* / *"Baixar e instalar"*).
- Clean up stale `.apk` / temporary files in `cacheDir/updates/` before starting a new download.
- Expose determinate download progress (`0f..1f` or bytes/MB) and a *"Cancelar"* action.
- Strictly verify the downloaded APK's SHA-256 (`MessageDigest.getInstance("SHA-256")`) against `checksum.txt`. If `checksum.txt` is missing, malformed, or the hash mismatches, delete the downloaded APK immediately, block installation, and display a clear error with *"Tentar novamente"*.

### 4. Android 8+ Unknown Apps Permission & `FileProvider` Install (`UPD-02`)
- Add `REQUEST_INSTALL_PACKAGES` permission to `AndroidManifest.xml` and configure `androidx.core.content.FileProvider` (`${applicationId}.fileprovider`) exposing `cacheDir/updates/` via `res/xml/file_paths.xml`.
- After SHA-256 verification succeeds, check `packageManager.canRequestPackageInstalls()` (API 26+):
  - If `false`, show a short explanation (*"Permita que o Cheguei instale atualizações"*) before launching `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` (`package:${context.packageName}`).
  - Observe lifecycle `ON_RESUME` so that when the user returns from system settings with permission granted, the app automatically launches the system package installer (`Intent.ACTION_VIEW` with `application/vnd.android.package-archive` and `FLAG_GRANT_READ_URI_PERMISSION`) using the already-verified cached APK without re-downloading.

### Claude's Discretion
- Semantic version comparison helper (`SemVer` parsing stripping leading `v` and any `-debug` / `-suffix` safely).
- Exact HTTP timeout (`10s` connect/read) and `User-Agent` header (`Cheguei-Android/${BuildConfig.VERSION_NAME}`) for GitHub REST API requests using standard `HttpURLConnection` (zero new third-party HTTP dependencies needed unless justified).
- Exact icon choice (`Icons.Rounded.SystemUpdate` / `Icons.Rounded.NewReleases`) and M3 Dark styling matching existing `HomeScreen` banners.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing:**
- `/home/carloslira/Projetos/Cheguei/.planning/REQUIREMENTS.md` — `UPD-01`, `UPD-02`, and Out of Scope constraints
- `/home/carloslira/Projetos/Cheguei/.planning/ROADMAP.md` — Phase 8 goal & success criteria
- `/home/carloslira/Projetos/Cheguei/app/build.gradle.kts` — `GITHUB_REPO`, `VERSION_NAME`, `VERSION_CODE`
- `/home/carloslira/Projetos/Cheguei/scripts/release.sh` — Exact release asset naming (`cheguei-vX.Y.Z.apk`) and `checksum.txt` (`sha256sum`) format
- `/home/carloslira/Projetos/Cheguei/app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt` — Existing DataStore preferences pattern
- `/home/carloslira/Projetos/Cheguei/app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` — Top bar, banners, and M3 Dark UI patterns

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `BuildConfig.GITHUB_REPO` (`"Andrelirasp/Cheguei"`), `BuildConfig.VERSION_NAME`, `BuildConfig.VERSION_CODE` already configured in `app/build.gradle.kts`.
- `scripts/release.sh` publishes `cheguei-vX.Y.Z.apk` and `checksum.txt` (generated via `sha256sum`) to GitHub Releases.
- `PreferencesDataStore` (`cheguei_preferences`) already manages `DataStore<Preferences>` via Hilt.
- `HomeScreen` already uses `AssistChip`, `FullScreenIntentBanner`, and `BatteryOptimizationBanner` patterns.

### Established Patterns
- Zero unnecessary external dependencies: `java.net.HttpURLConnection`, `org.json.JSONObject`, `java.security.MessageDigest`, and `androidx.core.content.FileProvider` cover all Phase 8 needs natively.
- `Dispatchers.IO` / `withContext` for network and file I/O, unit-tested with injectable `Clock` / HTTP or data source abstractions.

</code_context>

<specifics>
## Specific Ideas

- Use `sha256sum` line format compatibility when parsing `checksum.txt` (`<64-hex-chars>  <filename>` or raw `<64-hex-chars>`).
- Keep the top-bar icon subtle when up-to-date and highlight with a badge/dot or non-blocking banner when an update is available.

</specifics>

<deferred>
## Deferred Ideas

- Dead-reckoning for tunnels/subways (`LOC-V2-01`) — deferred to v2.0.
- Full Settings screen — not needed while only update check lives outside alarm cards.

</deferred>

---

*Phase: 08-github-releases-in-app-auto-update*
*Context gathered: 2026-12-29*
