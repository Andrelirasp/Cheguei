---
phase: 01-foundation-persistence-reactive-home
plan: 02
subsystem: ui
tags: [hilt-2.61, maplibre-13.7.1, compose-material3, dark-mode, edge-to-edge, android-app]

requires:
  - phase: 01-01
    provides: "Gradle 9.3.1 wrapper, AGP 9.1.1 built-in Kotlin build config, libs.versions.toml, AndroidManifest.xml"
provides:
  - "ChegueiApp (@HiltAndroidApp) initializing Hilt and MapLibre.getInstance(this) at process startup"
  - "Fixed night-friendly Material 3 Dark Mode theme (ChegueiTheme, dynamicColor = false) with centralized Color.kt and Type.kt"
  - "Edge-to-edge MainActivity (@AndroidEntryPoint) hosting the HomeScreen walking-skeleton shell"
  - "Verified debug APK assembly (app/build/outputs/apk/debug/app-debug.apk) and compileSdk 36 compatible AndroidX versions"
affects:
  - 01-04-PLAN.md
  - 01-05-PLAN.md
  - 02-maplibre-modal-editor

actuals:
  tokens: 2068
  tasks: 2
  commits: 2
plan_head_before: 92cb18a8d498fd36581342a076f91c01ee6ac36e
plan_head_after: 155c6254c2fe8a0c3ecc465fa3996e9401fb6ba8

tech-stack:
  added:
    - "Hilt @HiltAndroidApp / @AndroidEntryPoint"
    - "MapLibre.getInstance(this) initialization"
    - "Jetpack Compose Material 3 Dark Mode (composeBom 2026.03.01)"
  patterns:
    - "Centralized night-friendly darkColorScheme tokens in ui/theme/Color.kt (no hardcoded hexes in composables)"
    - "Fixed dark theme (dynamicColor = false) per D-05"

key-files:
  created:
    - app/src/main/java/dev/carloslira/cheguei/ChegueiApp.kt
    - app/src/main/java/dev/carloslira/cheguei/MainActivity.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/theme/Color.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/theme/Type.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/theme/Theme.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  modified:
    - gradle/libs.versions.toml

key-decisions:
  - "D-05: Fixed night-friendly Material 3 Dark Mode palette (#0B0F14 background, #121821/#19222E surfaces, #5EC2E6 calm cyan primary, #E5A93C discreet amber) with dynamicColor disabled"
  - "Aligned AndroidX versions in gradle/libs.versions.toml (composeBom 2026.03.01, coreKtx 1.18.0, activityCompose 1.12.4, lifecycle 2.10.0, hiltCompose 1.3.0) to match locked compileSdk = 36 (D-02)"

patterns-established:
  - "ChegueiTheme wraps root Compose content without dynamic color fallback"
  - "MainActivity uses SystemBarStyle.dark(Color.TRANSPARENT) for edge-to-edge dark rendering"

requirements-completed:
  - FOUND-01

coverage:
  - id: D1
    description: "ChegueiApp initializes Hilt (@HiltAndroidApp) and MapLibre.getInstance(this) at application startup."
    requirement: FOUND-01
    verification:
      - kind: other
        ref: "./gradlew compileDebugKotlin"
        status: pass
    human_judgment: false
  - id: D2
    description: "Fixed night-friendly Material 3 Dark Mode theme (ChegueiTheme) and edge-to-edge MainActivity + HomeScreen shell assemble into app-debug.apk."
    requirement: FOUND-01
    verification:
      - kind: other
        ref: "./gradlew assembleDebug"
        status: pass
    human_judgment: false

duration: 3min
completed: 2026-12-29
status: complete
---

# Phase 1 Plan 2: Walking Skeleton & Dark Theme Summary

**Hilt `@HiltAndroidApp` + `MapLibre.getInstance(this)` startup (`ChegueiApp`), fixed night-friendly Material 3 Dark Mode (`ChegueiTheme`), edge-to-edge `MainActivity` + `HomeScreen` shell, and verified `app-debug.apk` assembly**

## Performance

- **Duration:** 3 min
- **Started:** 2026-12-29T15:09:12Z
- **Completed:** 2026-12-29T15:12:40Z
- **Tasks:** 2
- **Files modified:** 7 (6 created, 1 modified)

## Accomplishments
- Created `ChegueiApp` (`@HiltAndroidApp`) calling `MapLibre.getInstance(this)` in `onCreate()` before any `MapView` inflation.
- Implemented fixed night-friendly Material 3 Dark Mode palette (`Color.kt`, `Type.kt`, `Theme.kt`) with `dynamicColor = false` (per D-05), centralized color tokens, and edge-to-edge `MainActivity` (`@AndroidEntryPoint`) hosting the `HomeScreen` shell.
- Verified end-to-end KSP/Hilt codegen, resource merging, and APK packaging via `./gradlew assembleDebug` (`app/build/outputs/apk/debug/app-debug.apk`), plus Manifest security posture (`android:allowBackup="false"`, single `android:exported="true"` entry).

## Task Commits

Each task was committed atomically:

1. **Task 1: Create ChegueiApp, fixed Dark Mode theme, MainActivity, and thin HomeScreen slice** - `798eece` (feat)
2. **Task 2: Assemble debug APK and verify Manifest security posture** - `155c625` (fix)

## Files Created/Modified
- `app/src/main/java/dev/carloslira/cheguei/ChegueiApp.kt` - Hilt Application entry point and `MapLibre.getInstance(this)` startup
- `app/src/main/java/dev/carloslira/cheguei/MainActivity.kt` - `@AndroidEntryPoint` Compose host with edge-to-edge dark system bars
- `app/src/main/java/dev/carloslira/cheguei/ui/theme/Color.kt` - Centralized night-friendly dark surface and calm cyan/amber tokens
- `app/src/main/java/dev/carloslira/cheguei/ui/theme/Type.kt` - Material 3 typography scale (`ChegueiTypography`)
- `app/src/main/java/dev/carloslira/cheguei/ui/theme/Theme.kt` - Fixed `darkColorScheme` (`ChegueiTheme`, no dynamic color)
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` - Minimal Compose `Scaffold` walking-skeleton shell
- `gradle/libs.versions.toml` - Aligned AndroidX versions to `compileSdk = 36` compatibility

## Decisions Made
- **AndroidX version alignment for `compileSdk = 36` (D-02):** Kept `compileSdk = 36` and `targetSdk = 36` locked per D-02 and downgraded the 5 AndroidX dependencies in `gradle/libs.versions.toml` that required `android-37` AAR metadata to their latest `compileSdk = 36` compatible releases (`composeBom = "2026.03.01"`, `coreKtx = "1.18.0"`, `activityCompose = "1.12.4"`, `lifecycle = "2.10.0"`, `hiltCompose = "1.3.0"`).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Aligned AndroidX versions in `gradle/libs.versions.toml` to `compileSdk = 36`**
- **Found during:** Task 2 (`./gradlew assembleDebug`)
- **Issue:** `:app:checkDebugAarMetadata` failed with 16 AAR metadata errors because `composeBom:2026.12.00`, `core-ktx:1.20.0`, `activity-compose:1.13.1`, `lifecycle-*:2.11.1`, and `hilt-lifecycle-viewmodel-compose:1.4.0` require `compileSdk >= 37`, whereas `:app` is locked to `compileSdk = 36` (D-02).
- **Fix:** Updated `gradle/libs.versions.toml` to the latest published versions compatible with `compileSdk = 36`: `composeBom = "2026.03.01"`, `coreKtx = "1.18.0"`, `activityCompose = "1.12.4"`, `lifecycle = "2.10.0"`, and `hiltCompose = "1.3.0"`.
- **Files modified:** `gradle/libs.versions.toml`
- **Verification:** `./gradlew assembleDebug` exited 0 and produced `app/build/outputs/apk/debug/app-debug.apk`.
- **Committed in:** `155c625` (Task 2 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking)
**Impact on plan:** Essential to satisfy `compileSdk = 36` (D-02) and pass `:app:checkDebugAarMetadata`. No scope creep.

## Issues Encountered
None beyond the `compileSdk = 36` AAR metadata mismatch documented above.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Walking skeleton compiles and packages cleanly into `app-debug.apk` with Hilt KSP codegen and MapLibre initialization active.
- Ready for `01-03-PLAN.md` (Room `AlarmEntity`/`AlarmDao`/`ChegueiDatabase`, DataStore preferences, and `MonitorStateHolder`) and `01-04-PLAN.md` / `01-05-PLAN.md` (full `HomeViewModel` and `HomeScreen` UI).

---
*Phase: 01-foundation-persistence-reactive-home*
*Completed: 2026-12-29*

## Self-Check: PASSED
- All 6 created Kotlin files verified present on disk.
- Task commits `798eece` and `155c625` verified in `HEAD`.
