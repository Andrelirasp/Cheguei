# Phase 04 — External API & SDK Coverage Matrix

| Capability | Decision | Reason |
|---|---|---|
| NotificationManager silent arrival_alarm_channel & FullScreenIntent | INTEGRATE | Silent IMPORTANCE_HIGH channel + FullScreenIntent to AlarmTriggerActivity (TRIG-01, D-04) |
| NotificationManager.canUseFullScreenIntent & Settings intent | INTEGRATE | Android 14+ full-screen intent permission check with Home guidance banner (TRIG-01, D-04) |
| Activity lock-screen flags (setShowWhenLocked, setTurnScreenOn) | INTEGRATE | Wake and display AlarmTriggerActivity over locked screens with FLAG_KEEP_SCREEN_ON (TRIG-01) |
| MediaPlayer (AudioAttributes.USAGE_ALARM) & RingtoneManager | INTEGRATE | 6s gradual fade-in (0.1f..1.0f) bypassing Silent/DND via AudioFocus (TRIG-03, D-01) |
| VibratorManager & VibrationEffect.createWaveform | INTEGRATE | Rhythmic vibration alongside alarm audio with Vibrator fallback below API 31 (TRIG-03, D-01) |
| BuildConfig.DEBUG MockRouteSimulator & service intent injection | INTEGRATE | Stepped/manual mock coordinate injection into LocationMonitorService in debug only (TRIG-05, D-05) |
| GeofencingClient | OPT-OUT | Excluded by locked constraint due to 2–5 min Doze/OEM delays (LOC-01) |
| LocalBroadcastManager | OPT-OUT | Deprecated; replaced by Singleton MonitorStateHolder StateFlow (LOC-01) |
| ACCESS_BACKGROUND_LOCATION | OPT-OUT | Excluded in MVP; foreground-started ForegroundService suffices (LOC-01) |
| REQUEST_IGNORE_BATTERY_OPTIMIZATIONS | OPT-OUT | Excluded to preserve locked MVP permissions and avoid Play policy friction (LOC-05) |
