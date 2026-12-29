# Phase 3: Adaptive Background Location Engine - Discussion Log

**Date:** 2026-12-29
**Mode:** Batched plain-text discussion

## Decisions Captured

1. **Runtime Permissions (`D-01`):** Selected `1a` — Just-in-Time request for `ACCESS_FINE_LOCATION` and `POST_NOTIFICATIONS` when activating/saving an active alarm, keeping alarm disabled (`isEnabled = false`) if denied.
2. **Battery Optimization Banner (`D-02`):** Selected `2a` — Show OEM battery optimization guidance on Home only when at least one alarm is active and not dismissed (`batteryPromptDismissed`).
3. **Notification Stop Action (`D-03`):** Selected `3a` — *"Parar"* disables active alarms in Room, resets `MonitorStateHolder` to `Idle`, and stops `LocationMonitorService`.
4. **EXIT Mode Validation (`D-04`):** Selected `4a` — Same quality filters and 2 consecutive valid hits (`distance > radiusMeters`) for `EXIT` mode.
5. **Phase 3 Trigger Bridge (`D-05`):** Selected `5a` — Update `MonitorStateHolder` to `Triggered` and post a temporary arrival notification before Phase 4 couples `AlarmTriggerActivity` and audio.
