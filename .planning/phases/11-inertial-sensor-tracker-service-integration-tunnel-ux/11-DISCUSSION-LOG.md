# Phase 11: Inertial Sensor Tracker, Service Integration & Tunnel UX - Discussion Log

**Date:** 2026-12-29
**Mode:** Smart Discuss (Autonomous)

## Area: Tunnel Status Copy (`LOC-V2-04`)

| # | Question | Options | Selected |
|---|----------|---------|----------|
| 1 | Qual cópia em português prefere para o status de dead-reckoning em túnel? | Em túnel — acompanhando seu trajeto; Sinal de GPS perdido — estimando trajeto em túnel; Estimando posição em túnel…; Você decide | "Sinal de GPS perdido" (freeform: short, no extra explanation to avoid text clutter) |

## Decided autonomously

[auto] [Lazy Sensors] — Q: "When and how should 'InertialSensorTracker' register 'SensorManager'?" → Selected: "Register TYPE_LINEAR_ACCELERATION + TYPE_GAME_ROTATION_VECTOR (TYPE_ROTATION_VECTOR fallback) at SENSOR_DELAY_UI with maxReportLatencyUs = 500_000 only after > 10s of GPS loss" (reversible technical — decided autonomously: isolated in InertialSensorTracker.kt and LocationMonitorService.kt)
[auto] [WakeLock Safety] — Q: "How should 'PARTIAL_WAKE_LOCK' be bounded?" → Selected: "Acquire with acquire(130_000L) only while DR is active and release explicitly on GPS recovery, DR expiry, or onDestroy()" (reversible technical — decided autonomously: local lifecycle guard in LocationMonitorService.kt)
[auto] [State Contract] — Q: "How should 'MonitorState.Monitoring' expose DR status?" → Selected: "Add 'val isDeadReckoning: Boolean = false', falling back to isWeakSignal = true on DR expiry" (reversible technical — decided autonomously: backward-compatible default parameter in MonitorState.kt)
[auto] [Debug Tunnel Sim] — Q: "How should 'BuildConfig.DEBUG' simulate a tunnel GPS gap?" → Selected: "Add a 'Simular túnel (sem GPS)' option/segment in MockRouteSimulator and DebugSimulatorSheet" (reversible technical — decided autonomously: debug-only UI/simulator code)
