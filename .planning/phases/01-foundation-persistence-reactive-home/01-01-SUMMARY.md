---
phase: 01-foundation-persistence-reactive-home
plan: 01
subsystem: infra
tags: [gradle-9.3.1, agp-9.1.1, kotlin-2.2.10, ksp-2.3.16, hilt-2.61, compose-bom-2026.12.00, maplibre-13.7.1, android-manifest]

requires: []
provides:
  - "Gradle 9.3.1 wrapper and AGP 9.1.1 root build configuration with built-in Kotlin 2.2.10"
  - "Centralized gradle/libs.versions.toml catalog (KSP 2.3.16, Hilt 2.61, Room 2.8.5, DataStore 1.3.0, Compose BOM 2026.12.00, MapLibre 13.7.1)"
  - ":app module build script for dev.carloslira.cheguei (minSdk 26, compileSdk 36, targetSdk 36)"
  - "Locked-permission AndroidManifest.xml with allowBackup=false and MainActivity launcher"
affects:
  - 01-02-PLAN.md
  - 01-03-PLAN.md
  - 02-maplibre-modal-editor

actuals:
  tokens: 5757
  tasks: 2
  commits: 2
plan_head_before: efe74c3bdc9d6b2fd4a730a5e99a3752002bf512
plan_head_after: ed09d6dc44f2f5d903ef2f7f76458365a5a9f21c

tech-stack:
  added:
    - "Gradle 9.3.1"
    - "AGP 9.1.1 (built-in Kotlin 2.2.10)"
    - "KSP 2.3.16"
    - "Jetpack Compose BOM 2026.12.00"
    - "Hilt 2.61"
    - "Room 2.8.5"
    - "DataStore Preferences 1.3.0"
    - "MapLibre Android SDK 13.7.1"
  patterns:
    - "AGP 9.1.1 built-in Kotlin without org.jetbrains.kotlin.android or kapt"
    - "Centralized version catalog (gradle/libs.versions.toml) with FAIL_ON_PROJECT_REPOS"
    - "Security-hardened Manifest: allowBackup=false, single exported launcher MainActivity, locked MVP permissions"

key-files:
  created:
    - .gitignore
    - local.properties
    - gradle.properties
    - settings.gradle.kts
    - build.gradle.kts
    - gradle/libs.versions.toml
    - gradle/wrapper/gradle-wrapper.properties
    - gradlew
    - gradlew.bat
    - app/build.gradle.kts
    - app/proguard-rules.pro
    - app/src/main/AndroidManifest.xml
    - app/src/main/res/values/strings.xml
    - app/src/main/res/values/themes.xml
  modified: []

key-decisions:
  - "D-01: Base package and applicationId set to dev.carloslira.cheguei"
  - "D-02: SDK floor set to minSdk 26, compileSdk 36, targetSdk 36 with Java 17"

patterns-established:
  - "AGP 9.1.1 built-in Kotlin + KSP 2.3.16 for Hilt and Room annotation processing"
  - "Room schema export configured via ksp { arg(\"room.schemaLocation\", \"$projectDir/schemas\") }"

requirements-completed:
  - FOUND-01

coverage:
  - id: D1
    description: "Gradle 9.3.1 wrapper, libs.versions.toml, and AGP 9.1.1 build scripts configured with built-in Kotlin 2.2.10, KSP 2.3.16, Hilt 2.61, Room 2.8.5, DataStore 1.3.0, Compose BOM 2026.12.00, and MapLibre 13.7.1 without kotlin-android or kapt."
    requirement: FOUND-01
    verification:
      - kind: other
        ref: "./gradlew --version && ./gradlew tasks --group=\"build\""
        status: pass
    human_judgment: false
  - id: D2
    description: "AndroidManifest.xml sets android:allowBackup=\"false\", exports only MainActivity, and declares only locked MVP permissions (no ACCESS_BACKGROUND_LOCATION)."
    requirement: FOUND-01
    verification:
      - kind: other
        ref: "app/src/main/AndroidManifest.xml inspection"
        status: pass
    human_judgment: false

duration: 2min
completed: 2026-12-29
status: complete
---

# Phase 1 Plan 1: Gradle & Manifest Scaffold Summary

**Gradle 9.3.1 wrapper, AGP 9.1.1 built-in Kotlin build configuration, centralized `libs.versions.toml` catalog, and security-hardened `AndroidManifest.xml` for `dev.carloslira.cheguei`**

## Performance

- **Duration:** 2 min (105s)
- **Started:** 2026-12-29T15:06:40Z
- **Completed:** 2026-12-29T15:08:25Z
- **Tasks:** 2
- **Files modified:** 14 created (plus gitignored `local.properties`)

## Accomplishments
- Bootstrapped Gradle 9.3.1 wrapper from local distribution cache and configured `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, and `gradle/libs.versions.toml` with AGP 9.1.1, KSP 2.3.16, Hilt 2.61, Room 2.8.5, DataStore 1.3.0, Compose BOM 2026.12.00, and MapLibre 13.7.1 (without `kotlin-android` or `kapt`).
- Configured `:app` module (`app/build.gradle.kts`) for `dev.carloslira.cheguei` (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, Java 17, `compose = true`, `buildConfig = true`, Room schema location).
- Created `AndroidManifest.xml` with `android:allowBackup="false"`, `MainActivity` as the sole exported component, and only the locked MVP permissions (no `ACCESS_BACKGROUND_LOCATION`), along with base dark theme resources (`strings.xml`, `themes.xml`).

## Task Commits

Each task was committed atomically:

1. **Task 1: Bootstrap Gradle 9.3.1 wrapper, root build files, and libs.versions.toml catalog** - `94574d3` (chore)
2. **Task 2: Configure app/build.gradle.kts, AndroidManifest.xml, and base dark theme resources** - `ed09d6d` (feat)

## Files Created/Modified
- `.gitignore` - Standard Android/Gradle ignores including `local.properties`
- `local.properties` - Local Android SDK path (`/home/carloslira/Android/Sdk`, gitignored)
- `gradle.properties` - JVM memory/encoding and AndroidX flags without legacy AGP 8 flags
- `settings.gradle.kts` - Google, MavenCentral, and GradlePluginPortal repositories and `:app` module inclusion
- `build.gradle.kts` - Root plugin aliases (`apply false`)
- `gradle/libs.versions.toml` - Pinned dependency and plugin version catalog
- `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar` - Gradle 9.3.1 wrapper
- `app/build.gradle.kts` - `:app` module build configuration
- `app/proguard-rules.pro` - Release ProGuard rules
- `app/src/main/AndroidManifest.xml` - App entry, `allowBackup="false"`, locked MVP permissions, `MainActivity`
- `app/src/main/res/values/strings.xml` - `app_name` ("Cheguei")
- `app/src/main/res/values/themes.xml` - `Theme.Cheguei` with `#0B0F14` dark background

## Decisions Made
None - followed plan as specified (implementing D-01 and D-02 from `01-CONTEXT.md`).

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
- Initial `gradle wrapper` invocation failed because `settings.gradle.kts` declared `include(":app")` before the `app/` directory existed; created `mkdir -p app` and re-ran wrapper generation, which succeeded cleanly.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Build toolchain (`./gradlew`) is operational and verified against AGP 9.1.1, KSP 2.3.16, and Hilt 2.61.
- Ready for `01-02-PLAN.md` (Room `AlarmEntity`/`AlarmDao`, DataStore, `MonitorStateHolder`, and `ChegueiApp` initialization).

---
*Phase: 01-foundation-persistence-reactive-home*
*Completed: 2026-12-29*

## Self-Check: PASSED
- All 14 created files verified present on disk.
- Task commits `94574d3` and `ed09d6d` verified in `HEAD`.
