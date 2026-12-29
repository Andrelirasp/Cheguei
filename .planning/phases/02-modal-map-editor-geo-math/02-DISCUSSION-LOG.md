# Phase 2: Modal Map Editor & Geo Math - Discussion Log

**Date:** 2026-12-29
**Mode:** Batched plain-text discussion

## Decisions Captured

1. **Initial Camera Position (`D-01`):** Selected `1a` — Center on current/last-known position if `ACCESS_FINE_LOCATION` is already granted; otherwise open at national default coordinate without intrusive permission dialogs.
2. **Pin Placement (`D-02`):** Selected `2a` — Direct map tap (`onMapClick`) places the pin and triggers native `Geocoder`.
3. **Radius Default & Steps (`D-03`):** Selected `3a` — `500 m` default radius; stepped slider (`50 m` steps up to `1000 m`, `100 m` steps above `1000 m`).
4. **Delete Confirmation (`D-04`):** Selected `4a` — Quick confirmation dialog (*"Excluir este alarme?"*) before deleting from Room.
5. **Default Enabled State on Save (`D-05`):** Selected `5a` — Newly created alarms save with `isEnabled = true`.
