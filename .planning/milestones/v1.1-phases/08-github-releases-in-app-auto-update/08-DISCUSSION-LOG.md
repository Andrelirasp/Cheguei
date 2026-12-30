# Phase 8: GitHub Releases In-App Auto-Update - Discussion Log

**Date:** 2026-12-29
**Phase:** 08 — GitHub Releases In-App Auto-Update
**Decisions:** `1a, 2a, 3a, 4a`

## Summary of Questions & Answers

1. **Manual Entry Point on Home (`UPD-01`) -> `1a`**
   - Discrete icon in `HomeScreen` top bar opening a compact update sheet/dialog with current version (`vX.Y.Z`), *"Verificar atualizações"* button, and status/progress.
2. **Automatic 24h Check & Prompt (`UPD-01`) -> `2a`**
   - Silent check at most once per 24h (persisted in `PreferencesDataStore`) on Home open; shows a discrete non-blocking banner (*"Nova versão disponível"*) with *"Atualizar"* and *"Depois"*.
3. **Download & Strict SHA-256 Verification (`UPD-02`) -> `3a`**
   - Download `.apk` and `checksum.txt` to `cacheDir/updates/` (cleaning stale APKs first) with progress bar & cancel; delete APK and block install on missing/mismatched SHA-256 with retry option.
4. **Android 8+ Unknown Apps Permission (`UPD-02`) -> `4a`**
   - Short explanation before `ACTION_MANAGE_UNKNOWN_APP_SOURCES`, then auto-resume installer via `FileProvider` on `ON_RESUME` using the cached verified APK.
