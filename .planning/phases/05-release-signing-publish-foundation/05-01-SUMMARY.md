---
phase: 05-release-signing-publish-foundation
plan: 01
subsystem: infra
tags: [release-signing, gradle, bash, github-releases, sha256, apksigner]
status: complete

requires: []
provides:
  - Fixed external release keystore (`~/.android/cheguei-release.jks`) and gitignored `keystore.properties`
  - Documented `keystore.properties.example` template and `.gitignore` rules for secrets and `dist/`
  - `signingConfigs.release` and strict `gradle.taskGraph.whenReady` release guard in `app/build.gradle.kts`
  - `BuildConfig.GITHUB_REPO` (`Andrelirasp/Cheguei`) in `defaultConfig` for Phase 8 auto-update reuse
  - Reproducible local test, signed build, checksum, signature verification, and GitHub Release script (`scripts/release.sh`)
affects:
  - 08-auto-update-via-github-releases

tech-stack:
  added: []
  patterns:
    - "External release keystore (~/.android/cheguei-release.jks) loaded via gitignored keystore.properties"
    - "Gradle taskGraph.whenReady guard failing release packaging without valid signing config while keeping debug builds unblocked"
    - "Local reproducible release pipeline (scripts/release.sh) with --dry-run, apksigner verify, and sha256sum checksum.txt"

key-files:
  created:
    - keystore.properties.example
    - scripts/release.sh
  modified:
    - .gitignore
    - app/build.gradle.kts

key-decisions:
  - "Centralized GITHUB_REPO = \"Andrelirasp/Cheguei\" in app/build.gradle.kts defaultConfig for Phase 8 UPD-01 reuse"
  - "Enforced release signing via gradle.taskGraph.whenReady GradleException so debug tasks succeed without keystore.properties while assembleRelease/bundleRelease fail fast"
  - "Generated dist/checksum.txt inside dist/ so sha256sum -c checksum.txt validates clean basename cheguei-vX.Y.Z.apk"

patterns-established:
  - "Secret hygiene: keystore.properties, *.jks, *.keystore, and dist/ excluded via .gitignore"
  - "Release verification: testDebugUnitTest -> assembleRelease -> apksigner verify -> sha256sum"

requirements-completed:
  - REL-01
  - REL-02

actuals:
  tokens: 2969
  tasks: 2
  commits: 2
plan_head_before: 50e93a3849bd0a37ece844a2146f0052d6a4d66c
plan_head_after: c8dfd4e9a7993190508aa688f2cb185d988f6635

duration: 3min
completed: 2026-12-29
---

# Phase 05 Plan 01: Release Signing & Publish Foundation Summary

**Fixed external release keystore (`~/.android/cheguei-release.jks`), strict Gradle release signing guard with `BuildConfig.GITHUB_REPO`, and verified `scripts/release.sh --dry-run` pipeline producing signed `dist/cheguei-v1.0.0.apk` + `dist/checksum.txt`**

## Performance

- **Duration:** 3 min
- **Started:** 2026-12-29T20:44:05Z
- **Completed:** 2026-12-29T20:47:14Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- Configured `.gitignore` to exclude `keystore.properties`, `*.jks`, `*.keystore`, and `dist/`, and added documented `keystore.properties.example`.
- Added `signingConfigs.release`, `BuildConfig.GITHUB_REPO = "Andrelirasp/Cheguei"`, and a `gradle.taskGraph.whenReady` guard in `app/build.gradle.kts` that blocks release packaging when `keystore.properties` or its `storeFile` is missing while keeping debug compilation/tests unblocked.
- Created executable `scripts/release.sh` supporting `--dry-run`, semver tag validation against `versionName`, pre-flight checks (`keystore.properties`, `gh auth status`, `origin` / `Andrelirasp/Cheguei`), `./gradlew testDebugUnitTest assembleRelease`, `dist/` packaging, `sha256sum` `checksum.txt`, and `apksigner verify --verbose`.
- Generated `~/.android/cheguei-release.jks` and local `keystore.properties` outside Git and verified `./scripts/release.sh --dry-run` + `(cd dist && sha256sum -c checksum.txt)` end-to-end.

## Task Commits

1. **Task 1: Configure release signing, strict guard, gitignore, and BuildConfig.GITHUB_REPO (REL-01)** - `a955451` (chore)
2. **Task 2: Create scripts/release.sh, set up external keystore + remote check, and verify --dry-run (REL-02)** - `c8dfd4e` (feat)

## Files Created/Modified

- `.gitignore` - Added ignore rules for `keystore.properties`, `*.jks`, `*.keystore`, and `dist/`.
- `keystore.properties.example` - Documented template with placeholder `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
- `app/build.gradle.kts` - Added `BuildConfig.GITHUB_REPO`, `signingConfigs.release`, and `gradle.taskGraph.whenReady` signing guard.
- `scripts/release.sh` - Executable release pipeline script with `--dry-run` and `gh release create` support.

## Decisions Made

- Centralized `BuildConfig.GITHUB_REPO = "Andrelirasp/Cheguei"` in `app/build.gradle.kts` for Phase 8 (`UPD-01`) reuse.
- Used `gradle.taskGraph.whenReady` in `app/build.gradle.kts` so `compileDebugKotlin` / `testDebugUnitTest` run without `keystore.properties` while `assembleRelease` / `bundleRelease` fail with an actionable `GradleException`.
- Generated `dist/checksum.txt` inside `dist/` (`sha256sum cheguei-v1.0.0.apk > checksum.txt`) so verification via `sha256sum -c checksum.txt` works cleanly with relative filename.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

- Remote `origin` and GitHub repo `Andrelirasp/Cheguei` are not yet created; `scripts/release.sh --dry-run` detected this cleanly, printed the exact `git remote add origin` and `gh repo create` setup commands, and completed local build, signature verification, and checksum validation without publishing.

## Next Phase Readiness

- Release signing foundation and `scripts/release.sh` are ready; once `Andrelirasp/Cheguei` remote is created/pushed, `./scripts/release.sh` can publish signed GitHub Releases for Phase 8 auto-update (`UPD-01`, `UPD-02`).
- Ready to proceed to Phase 6 (`Headphone-Only Audio Routing`).

## Self-Check: PASSED

- Verified `.gitignore`, `keystore.properties.example`, `app/build.gradle.kts`, and `scripts/release.sh` exist on disk.
- Verified commits `a955451` and `c8dfd4e` exist in `HEAD` history.
- Verified `git check-ignore` ignores `keystore.properties`, `*.jks`, `*.keystore`, and `dist/`.
- Verified `./gradlew compileDebugKotlin testDebugUnitTest`, `./scripts/release.sh --dry-run`, and `(cd dist && sha256sum -c checksum.txt)` passed.
