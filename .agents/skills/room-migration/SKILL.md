---
name: room-migration
description: Guides non-destructive Room schema migrations (v1 -> v2+) in Cheguei, preserving existing user alarms and exporting KSP schema JSONs.
user-invocable: true
---

# Cheguei Room Migration Workflow

Use this workflow whenever modifying `LocationAlarmEntity` or `ChegueiDatabase`:

1. **Never use `fallbackToDestructiveMigration()`**: User-configured alarms must survive app updates (`UPD-02`).
2. **Write explicit `Migration(from, to)`**:
   - Use `ALTER TABLE location_alarms ADD COLUMN ... NOT NULL DEFAULT ...` for every new column.
   - For v1 -> v2 (`AUDIO-01` + `SCHED-01`), add:
     - `headphoneOnly INTEGER NOT NULL DEFAULT 0`
     - `scheduleEnabled INTEGER NOT NULL DEFAULT 0`
     - `scheduleDaysMask INTEGER NOT NULL DEFAULT 0`
     - `scheduleStartMinutes INTEGER NOT NULL DEFAULT 0`
     - `scheduleEndMinutes INTEGER NOT NULL DEFAULT 0`
     - `armedBySchedule INTEGER NOT NULL DEFAULT 0`
3. **Register & Export Schema**:
   - Bump `@Database(version = <new>, exportSchema = true)` in `ChegueiDatabase`.
   - Register `.addMigrations(MIGRATION_1_2, ...)` in the Hilt database `@Provides` module.
   - Confirm KSP generates `app/schemas/.../<new>.json` on build.
4. **Verify**:
   - Run `./gradlew compileDebugKotlin testDebugUnitTest` and verify existing alarm rows migrate cleanly with default values.
