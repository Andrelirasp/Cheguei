# Phase 1: Foundation, Persistence & Reactive Home - Context

**Gathered:** 2026-12-29
**Status:** Ready for planning

<domain>
## Phase Boundary

Deliver the Android project foundation (AGP 9.1.1, Kotlin 2.2.10 built-in, KSP 2.3.16, Hilt 2.61, Room 2.8.5, DataStore 1.3.0, Jetpack Compose Material 3 Dark Mode) along with the local persistence layer (`AlarmEntity`, `AlarmDao`, `AlarmRepository`), reactive monitoring state (`MonitorStateHolder` via `StateFlow<MonitorState>`), and the calm, commuter-focused `HomeScreen` (active monitoring highlight card, saved alarms list with toggle, and single `+` FAB).

MapLibre modal editing (`ModalBottomSheet`) belongs to Phase 2; `LocationMonitorService` belongs to Phase 3; `AlarmTriggerActivity` and audio belong to Phase 4.

</domain>

<decisions>
## Implementation Decisions

### Android Project Identity & SDK Floor
- **D-01:** Base package and `applicationId` is `dev.carloslira.cheguei` — **Reversibility:** costly — renaming package/namespace later touches Manifest, Hilt modules, Room schema exports, and all Kotlin files.
- **D-02:** `minSdk` is API 26 (Android 8.0 Oreo), `compileSdk = 36`, `targetSdk = 36` — enables clean native `NotificationChannel` and `VibrationEffect` APIs without pre-Oreo legacy branching.

### Home Alarm Activation & List Management
- **D-03:** Multiple alarms can be active simultaneously (`multi-active`); toggling one alarm on does NOT disable other enabled alarms. The active monitoring highlight card on Home displays the nearest active alarm (`nearestAlarmId` / `activeAlarmsCount` from `MonitorState`).
- **D-04:** When no alarms exist yet, Home displays a calm empty state inviting the user to tap `+` to create their first stop. Alarm deletion lives strictly inside the modal editor (Phase 2) — no swipe-to-delete on the Home list to prevent accidental removal.

### Visual Theme & Dark Mode Palette
- **D-05:** Fixed night-friendly Material 3 Dark Mode palette (deep dark surfaces with calm blue/cyan accent) rather than Android 12+ Dynamic Color, ensuring consistent low-glare readability in dark buses/trains.

### Agent's Discretion
- Exact hex tokens for the deep dark surface hierarchy and calm blue/cyan primary/secondary accents (following Material 3 Dark tonal contrast).
- Exact spacing, typography scale, and radar pulse animation curve on the active monitoring card.
- Sample/empty-state illustration or icon choice (`Icons.Rounded.*`).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project Scope & Guardrails
- `.planning/PROJECT.md` — Core value, locked constraints (MapLibre 13.7.1, no `GeofencingClient`, no `LocalBroadcastManager`, no `ACCESS_BACKGROUND_LOCATION`), and UX philosophy
- `.planning/REQUIREMENTS.md` — Phase 1 requirements (`FOUND-01`..`FOUND-03`, `HOME-01`..`HOME-04`)
- `.agents/skills/cheguei-guardrails/SKILL.md` — Enforced architectural invariants

### Research & Architecture
- `.planning/research/STACK.md` — Exact compatible dependency versions (`libs.versions.toml`) for AGP 9.1.1, built-in Kotlin 2.2.10, KSP 2.3.16, Compose BOM 2026.12.00, Hilt 2.61, Room 2.8.5, DataStore 1.3.0
- `.planning/research/ARCHITECTURE.md` — Package layout (`di/`, `data/`, `domain/`, `ui/`), `AlarmEntity` / `AlarmDao` / `MonitorStateHolder` contracts, and `ChegueiApp` (`MapLibre.getInstance(this)`)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- Greenfield repository — no Kotlin/Gradle source files exist yet; Phase 1 establishes the root Gradle project, `gradle/libs.versions.toml`, `ChegueiApp`, Room database, Hilt modules, and Home Compose UI.
- `.claude/hooks/guardrails-check.sh` and `.claude/hooks/compile-check.sh` are active to enforce guardrails and run `./gradlew compileDebugKotlin` on edits once Gradle is scaffolded.

</code_context>

<deferred>
## Deferred Ideas

None — discussion stayed within Phase 1 scope.

</deferred>

---
*Phase: 01-foundation-persistence-reactive-home*
*Context gathered: 2026-12-29*
