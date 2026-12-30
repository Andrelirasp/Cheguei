# Roadmap: Cheguei

## Milestones

- ✅ **v1.0 MVP** — Phases 1–4.1 (shipped 2026-12-29)
- 🚧 **v1.1 Fone, Auto-Update & Agenda** — Phases 5–8 (in progress)

## Phases

<details>
<summary>✅ v1.0 MVP (Phases 1–4.1) — SHIPPED 2026-12-29</summary>

- [x] Phase 1: Foundation, Persistence & Reactive Home (5/5 plans) — completed 2026-12-29
- [x] Phase 2: Modal Map Editor & Geo Math (3/3 plans) — completed 2026-12-29
- [x] Phase 3: Adaptive Background Location Engine (3/3 plans) — completed 2026-12-29
- [x] Phase 4: Lock-Screen Trigger, Audio & Debug Simulator (3/3 plans) — completed 2026-12-29
- [x] Phase 4.1: Address tech debt: audit & nyquist (1/1 plan) — completed 2026-12-29

</details>

### 🚧 v1.1 Fone, Auto-Update & Agenda (In Progress)

**Milestone Goal:** Tornar o Cheguei mais prático no uso diário com áudio exclusivo para fones, agendamentos recorrentes por dia/horário, atualização in-app via GitHub Releases e fluxo de release local assinada.

- [x] **Phase 5: Release Signing & Publish Foundation** - Fixed external release keystore and reproducible local GitHub Release publish script (completed 2026-12-29)
- [x] **Phase 6: Schema Migration v1→v2 & Headphone Audio Routing** - Non-destructive Room v2 migration and headphone-only audio routing with automatic speaker fallback (completed 2026-12-29)
- [x] **Phase 7: Recurring Commute Schedules** - Weekday/time-window auto-arming and disarming via AlarmManager and BOOT_COMPLETED (completed 2026-12-29)
- [x] **Phase 8: GitHub Releases In-App Auto-Update** - Throttled GitHub Releases check, SHA-256 verified APK download, and FileProvider installation flow (completed 2026-12-29)

## Phase Details

### Phase 5: Release Signing & Publish Foundation
**Goal**: Establish a fixed, gitignored release signing identity and a reproducible local publish pipeline for signed GitHub Releases.
**Depends on**: Phase 4.1
**Requirements**: REL-01, REL-02
**Success Criteria** (what must be TRUE):
  1. Building `assembleRelease` signs the APK using an external `.jks` keystore configured via gitignored `keystore.properties`, with `.jks` and credential files excluded from Git tracking.
  2. Running `scripts/release.sh` executes unit tests, builds the signed release APK, generates a matching SHA-256 `checksum.txt`, and publishes both artifacts to a GitHub Release via `gh release create`.
**Plans**: 1/1 plans complete

Plans:
- [x] 05-01-PLAN.md — Configure external release signing, strict guard, and reproducible `scripts/release.sh` publish pipeline

### Phase 6: Schema Migration v1→v2 & Headphone Audio Routing
**Goal**: Preserve existing v1.0 alarms across a Room v1→v2 migration while letting users route alarm audio exclusively to connected headphones with automatic speaker fallback.
**Depends on**: Phase 4.1
**Requirements**: AUDIO-01, AUDIO-02, AUDIO-03
**Success Criteria** (what must be TRUE):
  1. Existing v1.0 alarms survive upgrading to Room schema v2 without data loss, and user can toggle *"Tocar só no fone"* per alarm in `AlarmEditorSheet`.
  2. When *"Tocar só no fone"* is enabled and headphones (Bluetooth A2DP/BLE or wired/USB) are connected, the triggered alarm plays `USAGE_ALARM` audio exclusively through the connected headphones, using a bundled `res/raw/` tone fallback if system alarm URIs fail.
  3. If headphones disconnect during active alarm playback, audio automatically falls back to the device speaker while preserving gradual fade-in and vibration.
**Plans**: 2/2 plans complete

Plans:
- [x] 06-01-PLAN.md — Room v1→v2 non-destructive migration (`MIGRATION_1_2`) & `AlarmEditorSheet` *"Tocar só no fone"* toggle
- [x] 06-02-PLAN.md — Headphone-only `USAGE_ALARM` routing, `res/raw/` fallback & `AudioDeviceCallback` speaker recovery

### Phase 7: Recurring Commute Schedules
**Goal**: Automate daily commute protection with recurring weekday and time-window schedules that reliably arm and disarm alarms without overriding manual user stops.
**Depends on**: Phase 6
**Requirements**: SCHED-01, SCHED-02
**Success Criteria** (what must be TRUE):
  1. User can configure recurring weekdays (`Seg–Dom`, including *Seg–Sex* and *Fins de semana* presets) and a start/end time window for any alarm in `AlarmEditorSheet`, persisted in Room v2.
  2. At the scheduled start time (and after device reboot via `BOOT_COMPLETED`), the alarm arms automatically—or, on Android 14+ when background FGS start is restricted, arms in Room and posts a high-priority tap-to-start notification.
  3. At the scheduled end time, only schedule-armed alarms disarm automatically, while alarms manually stopped by the user mid-window stay disarmed.
**Plans**: TBD

### Phase 8: GitHub Releases In-App Auto-Update
**Goal**: Let users discover, verify, and install newer signed Cheguei releases directly from GitHub Releases without interrupting normal alarm usage.
**Depends on**: Phase 5, Phase 7
**Requirements**: UPD-01, UPD-02
**Success Criteria** (what must be TRUE):
  1. User can manually tap *"Verificar atualizações"* on the home screen, and automatic checks against GitHub `releases/latest` run at most once every 24 hours without blocking alarm management or monitoring.
  2. When a newer release is available, the user sees a non-blocking update prompt, can download the APK to `cacheDir` with visible progress, and cannot proceed if SHA-256 verification against `checksum.txt` fails.
  3. After checksum verification passes, the app guides Android 8+ *"Install unknown apps"* permission if needed and launches the system package installer via `FileProvider`.
**Plans**: 2/2 plans complete

Plans:
- [x] 08-01-PLAN.md — Domain & data/service update engine (`SemVer`, `ChecksumVerifier`, `GitHubReleaseClient`, `UpdateRepository`, `FileProvider`, `ApkInstaller`)
- [x] 08-02-PLAN.md — UI & lifecycle wiring (`HomeUiState`, `HomeViewModel`, `HomeScreen` banner/badge, `UpdateDialog`, `ON_RESUME` installer)
**UI hint**: yes

## Progress

**Execution Order:**
Phases execute in numeric order: 5 → 6 → 7 → 8

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 5. Release Signing & Publish Foundation | v1.1 | 1/1 | Complete    | 2026-12-29 |
| 6. Schema Migration v1→v2 & Headphone Audio Routing | v1.1 | 2/2 | Complete    | 2026-12-29 |
| 7. Recurring Commute Schedules | v1.1 | 3/3 | Complete    | 2026-12-29 |
| 8. GitHub Releases In-App Auto-Update | v1.1 | 2/2 | Complete    | 2026-12-29 |
