---
phase: 06-schema-migration-v1-v2-headphone-audio-routing
plan: 01
subsystem: database-and-editor
tags: [room, migration, ksp, compose, editor, audio-routing]
dependency_graph:
  requires: []
  provides:
    - ChegueiDatabase v2 with MIGRATION_1_2
    - app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json
    - LocationAlarm.headphoneOnly & schedule metadata fields
    - AlarmEditorSheet "Tocar só no fone" toggle
  affects:
    - Phase 06 Plan 02 (AlarmAudioController headphone routing)
    - Phase 07 (Recurring Schedules UI & AlarmManager)
tech_stack:
  added: []
  patterns:
    - Explicit non-destructive Room Migration(1, 2) with NOT NULL DEFAULT 0
    - Lossless schedule metadata preservation in AlarmEditorViewModel
key_files:
  created:
    - app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json
    - app/src/test/java/dev/carloslira/cheguei/data/local/ChegueiDatabaseMigrationTest.kt
  modified:
    - app/src/main/java/dev/carloslira/cheguei/domain/model/LocationAlarm.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/AlarmEntity.kt
    - app/src/main/java/dev/carloslira/cheguei/data/local/ChegueiDatabase.kt
    - app/src/main/java/dev/carloslira/cheguei/di/DatabaseModule.kt
    - app/src/main/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImpl.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorUiState.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModel.kt
    - app/src/main/java/dev/carloslira/cheguei/ui/editor/AlarmEditorSheet.kt
    - app/src/main/res/values/strings.xml
    - app/src/test/java/dev/carloslira/cheguei/data/repository/AlarmRepositoryImplTest.kt
    - app/src/test/java/dev/carloslira/cheguei/ui/editor/AlarmEditorViewModelTest.kt
decisions:
  - "Combined AUDIO-01 (headphone_only) and SCHED-01 (5 schedule columns) into single non-destructive MIGRATION_1_2 (D-01)."
  - "Preserved existing schedule fields in AlarmEditorUiState during Edit -> Save so editing an alarm in Phase 6 does not reset Phase 7 schedule columns."
requirements-completed:
  - AUDIO-01
metrics:
  duration: "~2m"
  completed_date: "2026-12-29"
status: complete
commits: 2
plan_head_before: 419fe695084ef3833fffc60ff26bc43afe69864a
plan_head_after: a9e2963b7d2cbb3f56d385ef30540d0d3d55b38e
actuals:
  tasks: 2
  commits: 2
---

# Phase 6 Plan 01: Room v1→v2 Migration & Headphone-Only Editor Toggle Summary

Non-destructive Room v1→v2 migration (`MIGRATION_1_2`) adding `headphone_only` and all 5 `SCHED-01` columns, KSP schema `2.json` export, and *"Tocar só no fone"* toggle in `AlarmEditorSheet`.

## Tasks Completed

1. **Task 1 — Room v1→v2 non-destructive migration (`MIGRATION_1_2`), domain/entity/repo wiring, and migration test** (`2402f8f`)
   - Added `ChegueiDatabaseMigrationTest.kt` verifying `MIGRATION_1_2` version `1 -> 2` and all 6 `ALTER TABLE location_alarms ADD COLUMN ... INTEGER NOT NULL DEFAULT 0` statements in order.
   - Added `headphoneOnly` and the 5 schedule fields (`scheduleEnabled`, `scheduleDaysMask`, `scheduleStartMinutes`, `scheduleEndMinutes`, `armedBySchedule`) with defaults (`false`/`0`) to `LocationAlarm` and `AlarmEntity`.
   - Bumped `ChegueiDatabase` to `version = 2` (`exportSchema = true`), defined `MIGRATION_1_2`, and registered `.addMigrations(ChegueiDatabase.MIGRATION_1_2)` in `DatabaseModule`.
   - Updated `AlarmRepositoryImpl.toDomain()` / `toEntity()` and `AlarmRepositoryImplTest.kt` for bidirectional mapping.
   - Verified KSP exported `app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json`.

2. **Task 2 — Add *"Tocar só no fone"* toggle to `AlarmEditorSheet`, `AlarmEditorUiState`, and `AlarmEditorViewModel`** (`a9e2963`)
   - Added `editor_headphone_only` (*"Tocar só no fone"*) and `editor_headphone_only_subtitle` (*"Se o fone desconectar, toca no alto-falante"*) to `strings.xml`.
   - Added `headphoneOnly` (and schedule preservation fields) to `AlarmEditorUiState`, hydrated in `AlarmEditorViewModel.openFor(EditorTarget.Edit)`, and persisted in `onSaveClick()` without blocking when no headphones are connected.
   - Extended `EditorSwitchRow` in `AlarmEditorSheet.kt` with optional `subtitle: String?` and rendered the *"Tocar só no fone"* switch below vibration.
   - Extended `AlarmEditorViewModelTest.kt` to cover toggle, edit hydration, save, and schedule field preservation.

## Verification

- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.data.local.ChegueiDatabaseMigrationTest" --tests "dev.carloslira.cheguei.data.repository.AlarmRepositoryImplTest"` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --tests "dev.carloslira.cheguei.ui.editor.AlarmEditorViewModelTest"` — PASSED
- `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` — PASSED (full unit test suite)
- `test -f app/schemas/dev.carloslira.cheguei.data.local.ChegueiDatabase/2.json` — FOUND

## Deviations from Plan

None - plan executed as written (with `AlarmEditorUiState` also carrying the 5 schedule fields during edit/save to prevent resetting them on save).

## Self-Check: PASSED
