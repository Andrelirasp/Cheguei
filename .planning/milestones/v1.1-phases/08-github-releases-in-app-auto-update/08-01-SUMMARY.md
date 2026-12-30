---
phase: 08-github-releases-in-app-auto-update
plan: 01
subsystem: update-engine
tags: [android, update, semver, sha256, httpurlconnection, datastore, fileprovider]
dependency_graph:
  requires:
    - PreferencesDataStore
    - BuildConfig.GITHUB_REPO
    - BuildConfig.VERSION_NAME
  provides:
    - SemVer
    - ChecksumVerifier
    - ReleaseInfo
    - UpdateDownloadState
    - UpdateCheckResult
    - GitHubReleaseClient
    - UpdateRepository
    - ApkInstaller
    - FileProvider (${applicationId}.fileprovider)
  affects:
    - app/src/main/AndroidManifest.xml
    - app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt
tech_stack:
  added: []
  patterns:
    - Zero-dependency HttpsURLConnection with manual HTTPS-only redirect loop
    - Streaming MessageDigest SHA-256 verification with delete-on-failure
    - Dual-constructor Hilt + JVM unit-testable repository pattern
key_files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/domain/update/SemVer.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/update/ChecksumVerifier.kt
    - app/src/main/java/dev/carloslira/cheguei/domain/update/UpdateModels.kt
    - app/src/main/java/dev/carloslira/cheguei/data/update/GitHubReleaseClient.kt
    - app/src/main/java/dev/carloslira/cheguei/data/update/UpdateRepository.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/update/ApkInstaller.kt
    - app/src/main/res/xml/file_paths.xml
    - app/src/test/java/dev/carloslira/cheguei/domain/update/SemVerTest.kt
    - app/src/test/java/dev/carloslira/cheguei/domain/update/ChecksumVerifierTest.kt
    - app/src/test/java/dev/carloslira/cheguei/data/update/UpdateRepositoryTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/data/local/PreferencesDataStore.kt
    - app/src/main/AndroidManifest.xml
decisions:
  - "Zero new Gradle dependencies: used JDK HttpsURLConnection, org.json.JSONObject, and MessageDigest('SHA-256')."
  - "Fixed internal APK filenames (cheguei-update.apk.tmp / cheguei-update.apk) inside cacheDir/updates/ so untrusted remote asset names never touch the filesystem path."
  - "FileProvider strictly scoped to cacheDir/updates/ via res/xml/file_paths.xml."
requirements-completed:
  - UPD-01
  - UPD-02
status: complete
plan_head_before: a08ba6ff51f55f0313470b8894f5d26807f3956f
plan_head_after: d93cab3c2f4ac49216dae889da1b92659eedd46c
commits: 3
completed: 2026-12-29
---

# Phase 08 Plan 01: Update Engine & Verification Summary

Built the Phase 8 GitHub Releases update domain, data, and Android platform installer layer with zero new dependencies, HTTPS-only redirect handling, 24-hour cooldown, and strict SHA-256 APK verification.

## Tasks Completed

| Task | Name | Commit | Key Files |
| ---- | ---- | ------ | --------- |
| 1 | Domain update primitives (`SemVer`, `ChecksumVerifier`, `UpdateModels`) and `PreferencesDataStore` update keys | `68920a0` | `SemVer.kt`, `ChecksumVerifier.kt`, `UpdateModels.kt`, `PreferencesDataStore.kt`, `SemVerTest.kt`, `ChecksumVerifierTest.kt` |
| 2 | `GitHubReleaseClient` and `UpdateRepository` with 24h cooldown, cache cleanup, and SHA-256 delete-on-fail | `856361e` | `GitHubReleaseClient.kt`, `UpdateRepository.kt`, `UpdateRepositoryTest.kt` |
| 3 | `AndroidManifest.xml` (`REQUEST_INSTALL_PACKAGES`, `FileProvider`), `file_paths.xml`, and `ApkInstaller` | `d93cab3` | `AndroidManifest.xml`, `file_paths.xml`, `ApkInstaller.kt` |

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — **PASSED** (0 errors; `SemVerTest`, `ChecksumVerifierTest`, `UpdateRepositoryTest`, and all existing unit tests green).

## Deviations from Plan

None - plan executed as specified.

## Self-Check: PASSED
