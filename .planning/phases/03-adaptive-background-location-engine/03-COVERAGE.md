# Phase 03 — External API & SDK Coverage Matrix

| Capability | Decision | Reason |
|---|---|---|
| FusedLocationProviderClient.requestLocationUpdates | INTEGRATE | Adaptive distance-based polling inside LocationMonitorService (LOC-01, LOC-02) |
| GeofencingClient | OPT-OUT | Excluded by locked constraint due to 2–5 min Doze/OEM batching delays (LOC-01) |
| LocalBroadcastManager | OPT-OUT | Deprecated; replaced by Singleton MonitorStateHolder StateFlow (LOC-01) |
| ACCESS_BACKGROUND_LOCATION | OPT-OUT | Excluded in MVP; foreground-started ForegroundService suffices (LOC-01) |
| ServiceCompat.startForeground & NotificationManager | INTEGRATE | Persistent monitoring notification with Parar action and Phase 3 arrival preview (LOC-01, LOC-04) |
| PowerManager.isIgnoringBatteryOptimizations & Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS | INTEGRATE | Discreet OEM battery optimization guidance banner with fallback to application details (LOC-05) |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS permission & Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | OPT-OUT | Excluded to preserve locked MVP permissions and avoid Play policy friction (LOC-05) |
