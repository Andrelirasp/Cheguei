# Phase 5: Release Signing & Publish Foundation - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Establish a fixed, gitignored release signing identity (`~/.android/cheguei-release.jks` + `keystore.properties`) and a reproducible local publish pipeline (`scripts/release.sh`) that runs tests, builds the signed release APK, generates `checksum.txt`, and publishes to GitHub Releases (`Andrelirasp/Cheguei`).

</domain>

<decisions>
## Implementation Decisions

### GitHub Repository & Remote
- **1a — Target repository:** Public repo `Andrelirasp/Cheguei` (matching authenticated `gh` user `Andrelirasp`). Configure `git remote origin` (and create the repo if missing) as part of Phase 5 setup.

### Keystore & Signing Configuration
- **2a — Keystore location & tracking:** Generate `~/.android/cheguei-release.jks` (outside the Git repository) and configure `keystore.properties` in the repo root. Add `keystore.properties`, `*.jks`, `*.keystore`, and local release output artifacts (`dist/` or `release-artifacts/`) to `.gitignore`. Commit `keystore.properties.example` as a documented template.
- **3a — Strict release signing guard:** In `app/build.gradle.kts`, configure `signingConfigs.release` reading `keystore.properties`. If `assembleRelease` (or any release task) is invoked without a valid `keystore.properties` / `.jks` file, fail the Gradle build with an explicit, actionable error rather than producing an unsigned or inconsistently signed APK (preserving in-place upgrade compatibility for `UPD-02`).

### Local Publish Script (`scripts/release.sh`)
- **4a — Script flow & artifacts:** `scripts/release.sh` reads `versionName` from `app/build.gradle.kts` (or accepts an explicit `vX.Y.Z` tag argument matching it), runs `./gradlew testDebugUnitTest assembleRelease`, copies the signed release APK to `cheguei-vX.Y.Z.apk`, generates `checksum.txt` via `sha256sum`, supports `--dry-run` for local verification without publishing, and publishes both `cheguei-vX.Y.Z.apk` and `checksum.txt` via `gh release create vX.Y.Z ... --generate-notes`.

### Claude's Discretion
- Keystore alias (`cheguei`), validity (e.g. 10000 days), and `keytool` generation helper or documented command.
- Exact `BuildConfig` / `resValue` constant if `GITHUB_REPO = "Andrelirasp/Cheguei"` is centralized in `app/build.gradle.kts` for Phase 8 (`UPD-01`) reuse.

</decisions>

<specifics>
## Specific Ideas

- Keep `.jks` and `keystore.properties` strictly out of Git; generate `keystore.properties.example` with placeholder keys (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`).
- `scripts/release.sh` must clean up or write output artifacts in a gitignored directory (e.g., `build/release/` or `dist/`).

</specifics>

<canonical_refs>
## Canonical References

- `.planning/REQUIREMENTS.md` — `REL-01`, `REL-02`
- `.planning/research/SUMMARY.md` — Phase 1 (`REL-01`) signing & publish findings
- `app/build.gradle.kts` — `defaultConfig`, `buildTypes.release` (`isMinifyEnabled = true`)
- `.gitignore` — existing ignore rules

</canonical_refs>

<deferred>
## Deferred Ideas

- In-app GitHub Releases update check & `FileProvider` install (`UPD-01`, `UPD-02`) — Phase 8.
- CI/CD GitHub Actions workflow — deliberately out of scope; local signed build + `gh release create` keeps signing keys off GitHub.

</deferred>

---

*Phase: 05-release-signing-publish-foundation*
*Context gathered: 2026-12-29*
