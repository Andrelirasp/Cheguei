---
name: adb-route-sim
description: Inject simulated GPS route coordinates via ADB or MockRouteSimulator to test arrival/exit triggers and lock-screen wake-up.
disable-model-invocation: true
---

# ADB Route Simulator for Cheguei

Use this workflow to test Phase 3 (`LocationMonitorService`, `PollingPolicy`, `TriggerValidator`) and Phase 4 (`AlarmTriggerActivity`, `SlideToDismiss`, `AlarmAudioController`) without leaving your desk.

## 1. Verify Connected Device / Emulator
```bash
adb devices
```

## 2. Inspect Active Service & Permissions
```bash
# Check LocationMonitorService state
adb shell dumpsys activity services com.cheguei | grep -A 20 "LocationMonitorService"

# Verify granted runtime permissions
adb shell dumpsys package com.cheguei | grep -E "ACCESS_FINE_LOCATION|POST_NOTIFICATIONS|USE_FULL_SCREEN_INTENT"
```

## 3. Simulate Approach Route on Emulator (`adb emu geo fix <lon> <lat>`)
Remember `adb emu geo fix` takes **longitude first, then latitude**!

Example (approaching a target at `-23.550520, -46.633308` with 1000m radius):
```bash
# 1. Far (> 5 km) -> triggers BALANCED_POWER_ACCURACY (30-60s)
adb emu geo fix -46.700000 -23.550520

# 2. Mid-range (1-5 km) -> triggers HIGH_ACCURACY (10-15s)
adb emu geo fix -46.660000 -23.550520

# 3. Close (< 1 km outside border) -> triggers HIGH_ACCURACY (2-3s)
adb emu geo fix -46.645000 -23.550520

# 4. Hit #1 inside radius (should NOT trigger yet due to 2-hit hysteresis)
adb emu geo fix -46.635000 -23.550520

# 5. Hit #2 inside radius (after ~3s -> MUST trigger AlarmTriggerActivity!)
sleep 3
adb emu geo fix -46.633500 -23.550520
```

## 4. Test Lock-Screen Trigger
Lock the emulator screen before Hit #2:
```bash
adb shell input keyevent KEYCODE_POWER
```
Verify `AlarmTriggerActivity` wakes the screen and `SlideToDismiss` stops audio/vibration cleanly.
