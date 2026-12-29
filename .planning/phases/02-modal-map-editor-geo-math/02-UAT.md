---
status: testing
phase: 02-Modal Map Editor & Geo Math
source: [02-VERIFICATION.md]
started: 2026-12-29T15:49:30Z
updated: 2026-12-29T15:49:30Z
---

## Current Test

number: 1
name: MapLibre Rendering & Gesture Isolation inside ModalBottomSheet
expected: |
  Tap `+` on Home to open `AlarmEditorSheet`. Verify the OpenFreeMap Dark map renders cleanly inside the `260.dp` `MapView` (`textureMode(true)`), and panning/zooming vertically and horizontally on the map does NOT drag or dismiss the `ModalBottomSheet`.
awaiting: user response

## Tests

### 1. MapLibre Rendering & Gesture Isolation inside ModalBottomSheet
expected: Tap `+` on Home to open `AlarmEditorSheet`. OpenFreeMap Dark renders cleanly (`textureMode(true)`), and vertical/horizontal map panning/zooming does not drag or dismiss the sheet.
result: [pending]

### 2. Map Tap Geocoding & 60fps 64-Vertex Polygon Slider
expected: Tap the map to move the pin; street address auto-fills via native `Geocoder` (or shows coordinate fallback when offline). Drag the radius slider (`200 m`–`5 km`) and verify smooth 64-vertex polygon updates in geographic meters.
result: [pending]

### 3. Create, Edit, and Confirmed Delete Flow
expected: Set a nickname (e.g., "Trabalho"), pick `Avise ao chegar` (`ENTER`) or `Avise ao sair` (`EXIT`), toggle `Som gradual` / `Vibração`, and save (`isEnabled = true` on Home). Tap the saved alarm card on Home to reopen the editor, edit it, and test confirmed deletion (`Excluir este alarme?`).
result: [pending]

## Summary

total: 3
passed: 0
issues: 0
pending: 3
skipped: 0
blocked: 0

## Gaps
