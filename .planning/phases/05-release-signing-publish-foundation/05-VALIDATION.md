---
phase: 5
slug: release-signing-publish-foundation
status: draft
nyquist_compliant: true
wave_count: 1
created: 2026-12-29
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | Gradle (`./gradlew`), `git check-ignore`, `bash -n`, `sha256sum`, `apksigner` / `jarsigner` |
| **Config file** | `app/build.gradle.kts`, `.gitignore`, `scripts/release.sh` |
| **Quick run command** | `./gradlew compileDebugKotlin testDebugUnitTest` |
| **Full suite command** | `./scripts/release.sh --dry-run && (cd dist && sha256sum -c checksum.txt)` |
| **Estimated runtime** | ~45 seconds |

---

## Sampling Rate

- **After every task commit:** Run quick command (`./gradlew compileDebugKotlin testDebugUnitTest && git check-ignore -q keystore.properties test.jks test.keystore dist/app.apk`)
- **After every plan wave:** Run full suite (`./scripts/release.sh --dry-run && (cd dist && sha256sum -c checksum.txt)`)
- **Before `/gsd-verify-work`:** Full suite must be green

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Threat Ref | Secure Behavior | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|------------|-----------------|-----------|-------------------|-------------|--------|
| 5-01-01 | 01 | 1 | REL-01 | T-05-01, T-05-02 | Secrets ignored by Git; `assembleRelease` blocked without valid `keystore.properties` / `.jks`; debug builds remain unblocked | integration | `./gradlew compileDebugKotlin testDebugUnitTest && git check-ignore -q keystore.properties test.jks test.keystore dist/app.apk` | ✅ | ⬜ pending |
| 5-01-02 | 01 | 1 | REL-02 | T-05-03 | `scripts/release.sh --dry-run` runs unit tests, builds signed APK, verifies signature, and generates matching `dist/checksum.txt` without publishing | integration | `bash -n scripts/release.sh && test -x scripts/release.sh && ./scripts/release.sh --dry-run && (cd dist && sha256sum -c checksum.txt)` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers all phase requirements (no new test frameworks required).

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Create public GitHub repo `Andrelirasp/Cheguei` & push `origin` (when ready for live release) | REL-02 | Creating/pushing to a public GitHub repository is an external side effect that should be confirmed before publishing | Run `gh repo create Andrelirasp/Cheguei --public --source=. --remote=origin --push` when ready to publish the first release |

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 60s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
