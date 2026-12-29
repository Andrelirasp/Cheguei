# Phase 4: Lock-Screen Trigger, Audio & Debug Simulator - Research

**Researched:** 2026-12-29
**Domain:** Android Lock-Screen `FullScreenIntent` (API 26–36), `USAGE_ALARM` Audio Fade-In & `VibratorManager`, Jetpack Compose `SlideToDismiss` + `BackHandler`, and `BuildConfig.DEBUG` Location Simulation
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

### D-01: Som do Alarme e Fade-in (`TRIG-03`)
- Usar o toque de alarme padrão do sistema (`RingtoneManager.TYPE_ALARM`, com fallback para `TYPE_RINGTONE`).
- Reproduzir na stream `AudioAttributes.USAGE_ALARM` (contornando modo Silencioso / DND).
- Fade-in gradual de **0.1f até 1.0f em 6 segundos** (`AlarmAudioController`), acompanhado de vibração rítmica via `VibratorManager` (com fallback para `Vibrator` em APIs < 31).

### D-02: Conteúdo da Tela de Alarme (`AlarmTriggerActivity` — `TRIG-02`)
- Layout ultra-minimalista e legível para usuário sonolento:
  - Pulso animado no centro.
  - Nome do destino em destaque + indicação do modo (`Entrada` / `Saída`).
  - Barra `SlideToDismiss` no rodapé.
- Sem botões secundários (ex: sem soneca) para evitar toques acidentais.

### D-03: Comportamento de `SlideToDismiss` e Botão Voltar (`TRIG-04`)
- Bloquear o botão/gesto Voltar (`BackHandler`) na `AlarmTriggerActivity` para exigir o gesto completo de `SlideToDismiss` (>= 85% do trilho).
- Ao completar `SlideToDismiss`:
  - Parar áudio e vibração imediatamente.
  - Desativar o alarme disparado no Room (`isEnabled = false`).
  - Encerrar `LocationMonitorService` caso não existam outros alarmes ativos.
  - Resetar `MonitorStateHolder` e finalizar a `AlarmTriggerActivity`.

### D-04: `FullScreenIntent` e Android 14+ (`TRIG-01`)
- Quando `TriggerValidator` confirmar chegada/saída, o serviço posta notificação `IMPORTANCE_HIGH` em canal silencioso (`setSound(null, null)` no canal, pois o `AlarmAudioController` gerencia o áudio) com `setFullScreenIntent` para lançar `AlarmTriggerActivity` mesmo sobre a tela bloqueada (`setShowWhenLocked(true)`, `setTurnScreenOn(true)`, `FLAG_KEEP_SCREEN_ON`).
- No Android 14+ (API 34+), se `NotificationManager.canUseFullScreenIntent()` for `false`, exibir um aviso discreto na Home com atalho para `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` e manter a notificação `IMPORTANCE_HIGH` como fallback.

### D-05: `MockRouteSimulator` em `BuildConfig.DEBUG` (`TRIG-05`)
- Exibir um ícone/chip discreto de debug na barra superior da Home (visível exclusivamente quando `BuildConfig.DEBUG == true`).
- Ao tocar, abrir um painel simples para selecionar um alarme ativo e simular aproximação automática em etapas (ex: `2 km → 800 m → dentro do raio` com 2 leituras válidas) ou injeção manual de coordenada direto no motor do `LocationMonitorService`.

### the agent's Discretion
- Detalhes visuais do pulso animado na `AlarmTriggerActivity`, espaçamento e cores dentro do tema Material 3 Dark existente (`ChegueiTheme`).
- Estrutura interna do painel de debug (`ModalBottomSheet` ou `AlertDialog`) e cadência exata de tempo entre etapas no `MockRouteSimulator`.

### Deferred Ideas (OUT OF SCOPE)
- Substituição do `ActiveMonitorCard` por bolinha de status ao lado do título do alarme (registrado em `.planning/todos/pending/home-status-dot-replacing-monitor-card.md`).
- Roteamento exclusivo para fones com fallback para alto-falante (`AUDIO-01`, v2).
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|------------------|
| **TRIG-01** | When `TriggerValidator` confirms arrival/exit, the service posts an `IMPORTANCE_HIGH` notification (with `setSound(null, null)` on the channel) and `setFullScreenIntent` launching `AlarmTriggerActivity` even on locked screens (`setShowWhenLocked`, `setTurnScreenOn`, `FLAG_KEEP_SCREEN_ON`). | Silent `IMPORTANCE_HIGH` channel (`setSound(null, null)`), `setFullScreenIntent(pendingIntent, true)`, `AlarmTriggerActivity` lock-screen flags, Android 14+ `canUseFullScreenIntent()` check + Home banner (`ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`). |
| **TRIG-02** | User sees a clean trigger screen with animated pulse, large destination nickname, and a `SlideToDismiss` gesture to prevent accidental groggy-tap dismissal. | `AlarmTriggerActivity` Compose screen reusing `ActiveMonitorCard` radar pulse pattern, `TriggerMode` (`Entrada`/`Saída`) badge, large destination label, and `SlideToDismiss` (`>= 85%` threshold) at bottom with no secondary buttons. |
| **TRIG-03** | `AlarmAudioController` plays audio on `AudioAttributes.USAGE_ALARM` (bypassing Silent/DND) with a 5–8s gradual fade-in (`0.1f` to target) and rhythmic `VibratorManager` waveform. | `@Singleton AlarmAudioController` using `RingtoneManager.TYPE_ALARM` (fallback `TYPE_RINGTONE`), `MediaPlayer` + `AudioAttributes.USAGE_ALARM` + `AUDIOFOCUS_GAIN_TRANSIENT`, 6s coroutine fade-in (`0.1f -> 1.0f`), and `VibratorManager` (API 31+) / `Vibrator` (API 26–30) waveform. |
| **TRIG-04** | Completing `SlideToDismiss` stops audio/vibration immediately, disables the alarm in Room, and stops `LocationMonitorService` if no other alarms remain active. | `BackHandler(enabled = true)` lock in `AlarmTriggerActivity`; dismissal handler stops `AlarmAudioController`, cancels arrival notification, calls `alarmRepository.setEnabled(alarmId, false)`, calls `locationServiceController.syncMonitoring(hasOtherActive)`, resets `MonitorStateHolder` if idle, and calls `finish()`. |
| **TRIG-05** | In `BuildConfig.DEBUG` builds, a `MockRouteSimulator` allows injecting mock coordinates to test the full end-to-end trigger flow without riding transit. | `BuildConfig.DEBUG`-gated debug chip in `HomeScreen` top bar opening a simulator sheet/dialog that injects stepped approach (`2 km -> 800 m -> inside radius` with 2 valid hits) or manual coordinates into `LocationMonitorService` via debug-only `Intent` action. |
</phase_requirements>

## Project Constraints (from GEMINI.md)

- **Map SDK & Style:** `org.maplibre.gl:android-sdk:13.7.1` with OpenFreeMap Dark style (not modified in Phase 4).
- **Location Architecture:** `FusedLocationProviderClient` inside `ForegroundService` (`LocationMonitorService`) + `@Singleton MonitorStateHolder` (`StateFlow<MonitorState>`). NEVER `GeofencingClient` or `LocalBroadcastManager`.
- **Permissions (MVP Locked):** `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`, `VIBRATE` only (all already declared in [AndroidManifest.xml](file:///home/carloslira/Projetos/Cheguei/app/src/main/AndroidManifest.xml#L4-L10)).
- **NotificationChannel:** Call `setSound(null, null)` on the alarm channel so the system notification chime never overlaps with `AlarmAudioController`.
- **Audio Routing:** Use `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SONIFICATION` + `AUDIOFOCUS_GAIN_TRANSIENT` with a 5–8s fade-in (`0.1f -> target`) and `VibratorManager` waveform.
- **Full-Screen Intent:** Check `NotificationManager.canUseFullScreenIntent()` on Android 14+ and provide a fallback link to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.
- **Toolchain:** AGP `9.1.1` with built-in Kotlin (`2.2.10`) and KSP (`2.3.16`); `buildConfig = true` is already enabled in [app/build.gradle.kts](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts#L36-L39).

## Summary

Phase 4 completes Cheguei's core value proposition: waking the commuter reliably on arrival even on locked screens and in Silent/DND mode, while preventing groggy accidental dismissals and enabling end-to-end testing without riding transit. All foundational pieces are already in place in the repository: `USE_FULL_SCREEN_INTENT` and `VIBRATE` are declared in [AndroidManifest.xml](file:///home/carloslira/Projetos/Cheguei/app/src/main/AndroidManifest.xml#L9-L10), `buildConfig = true` is enabled in [app/build.gradle.kts](file:///home/carloslira/Projetos/Cheguei/app/build.gradle.kts#L38), and `LocationMonitorService` already invokes `MonitoringNotificationHelper.showArrivalPreviewNotification()` and updates `MonitorStateHolder` to `MonitorState.Triggered` when `TriggerValidator` confirms 2 consecutive valid hits [VERIFIED: LocationMonitorService.kt:241-257].

Three architectural details are critical for rock-solid execution:
1. **Silent Channel ID Migration:** `MonitoringNotificationHelper` currently creates `CHANNEL_ID_ARRIVAL_PREVIEW = "arrival_channel"` without `setSound(null, null)` [VERIFIED: MonitoringNotificationHelper.kt:46-52]. Because Android caches notification channel sound settings on-device after first creation, Phase 4 should introduce a fresh channel ID (e.g. `CHANNEL_ID_ARRIVAL_ALARM = "arrival_alarm_channel"`) with `setSound(null, null)` and `enableVibration(false)`, and delete the legacy `"arrival_channel"` in `ensureChannels()` so `AlarmAudioController` never competes with a system notification chime.
2. **Singleton `AlarmAudioController` + Foreground Launch Bridge:** Starting `AlarmAudioController.start(...)` from `LocationMonitorService` upon trigger (rather than only inside `AlarmTriggerActivity.onCreate()`) guarantees that audio fade-in and vibration begin immediately even when Android 14+ `canUseFullScreenIntent()` is denied or the screen takes time to wake. Meanwhile, observing `MonitorState.Triggered` in `HomeScreen`/`MainActivity` ensures `AlarmTriggerActivity` also opens immediately when the user is actively looking at the app (including during `MockRouteSimulator` runs), where Android's heads-up notification would otherwise not auto-launch the activity.
3. **`TriggerValidator` Speed Guard in `MockRouteSimulator`:** `TriggerValidator` rejects fixes whose implied speed exceeds `MAX_SPEED_METERS_PER_SECOND = 50.0` m/s (180 km/h) [VERIFIED: TriggerValidator.kt:53-68, 119]. A fast stepped simulation (`2 km -> 800 m -> inside radius`) over ~1.5s intervals would be rejected as impossible speed unless the debug injection action resets `TriggerValidator` before large jumps and then sends two consecutive inside-radius fixes (~1.5s apart, 0 m/s) without resetting so the real 2-hit validation rule is exercised end-to-end.

**Primary recommendation:** Build `@Singleton AlarmAudioController`, upgrade `MonitoringNotificationHelper` to a silent `IMPORTANCE_HIGH` full-screen intent channel, implement `AlarmTriggerActivity` with `SlideToDismiss` + `BackHandler`, add the Android 14+ `canUseFullScreenIntent()` banner in `HomeScreen`, and wire `MockRouteSimulator` into `LocationMonitorService` behind `BuildConfig.DEBUG`.

## Architectural Responsibility Map

| Capability | Primary Tier | Secondary Tier | Rationale |
|------------|-------------|----------------|-----------|
| Arrival detection & `FullScreenIntent` dispatch | Service (`LocationMonitorService` + `MonitoringNotificationHelper`) | — | Service owns background lifecycle and posts `IMPORTANCE_HIGH` notification with `setFullScreenIntent` [CITED: developer.android.com] |
| Alarm audio (`USAGE_ALARM` 6s fade-in) & rhythmic vibration | Service / App Singleton (`AlarmAudioController`) | UI (`AlarmTriggerActivity` calls `stop()`) | Starting audio in `@Singleton` from service guarantees playback even if `canUseFullScreenIntent()` is `false` or Activity launch is delayed |
| Lock-screen wake, `SlideToDismiss`, `BackHandler` lock | UI (`AlarmTriggerActivity` + `AlarmTriggerViewModel`) | — | Activity owns window flags (`setShowWhenLocked`, `setTurnScreenOn`, `FLAG_KEEP_SCREEN_ON`) and Compose gesture state [CITED: developer.android.com] |
| Post-dismissal cleanup (Room disable + service stop) | UI (`AlarmTriggerViewModel` -> `AlarmRepository` & `LocationServiceController`) | Service (`LocationMonitorService` observes Room) | Ensures Room `isEnabled = false`, cancels arrival notification, stops service if no other alarms active, resets `MonitorStateHolder` |
| Android 14+ `FullScreenIntent` permission check & banner | UI (`HomeViewModel` + `HomeScreen`) | — | `HomeViewModel` checks `NotificationManager.canUseFullScreenIntent()` on `ON_RESUME` and links to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` |
| Debug route simulation (`BuildConfig.DEBUG`) | UI (`DebugSimulatorSheet`) -> Service (`LocationMonitorService`) | — | Debug UI triggers `ACTION_INJECT_MOCK_LOCATION` on `LocationMonitorService`, exercising the real `TriggerValidator` -> `MonitorStateHolder` -> trigger pipeline |

## Standard Stack

No new external libraries are required for Phase 4. All APIs are provided by the existing project dependencies and Android SDK (`minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`) [VERIFIED: app/build.gradle.kts:10-12].

### Core (Already Installed)
| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| `androidx.activity:activity-compose` | `1.13.1` [VERIFIED: gradle/libs.versions.toml] | `BackHandler`, `enableEdgeToEdge()` | Official Compose back-button/predictive-back interception [CITED: developer.android.com] |
| `androidx.core:core-ktx` | `1.20.0` [VERIFIED: gradle/libs.versions.toml] | `NotificationCompat.Builder.setFullScreenIntent` | Standard compat wrapper for `IMPORTANCE_HIGH` full-screen notifications |
| `android.media.MediaPlayer` + `AudioAttributes` + `AudioFocusRequest` | Android SDK (API 26+) | `USAGE_ALARM` playback & 6s volume fade-in | Native Android alarm stream routing; bypasses Silent/DND [CITED: developer.android.com] |
| `android.os.VibratorManager` (API 31+) / `Vibrator` (API 26–30) | Android SDK | Rhythmic `VibrationEffect.createWaveform` | Native haptic waveform with `USAGE_ALARM` attributes [CITED: developer.android.com] |
| `android.app.NotificationManager.canUseFullScreenIntent()` | Android SDK (API 34+) | Special permission check for full-screen intent | Mandatory Android 14+ check before relying on `FullScreenIntent` [CITED: developer.android.com] |

**Installation:** None required — zero dependency changes to `gradle/libs.versions.toml` or `app/build.gradle.kts`.

## Package Legitimacy Audit

No external packages are added in Phase 4. All dependencies (`activity-compose`, `core-ktx`, `hilt`, `room`, `coroutines`, `junit`, `mockk`, `turbine`, `kotlinx-coroutines-test`) were already audited and installed in Phases 1–3.

## Architecture Patterns

### System Architecture Diagram

```
[TriggerValidator: 2 valid hits]
         │
         ▼
[LocationMonitorService]
   ├──► [AlarmAudioController (@Singleton)] ──► MediaPlayer (USAGE_ALARM, 0.1f -> 1.0f / 6s)
   │                                         └─► VibratorManager / Vibrator (waveform)
   ├──► [MonitorStateHolder] ──► MonitorState.Triggered(alarmId, label, triggerMode)
   │                                   │ (if app in foreground)
   │                                   ▼
   └──► [MonitoringNotificationHelper] ──► Silent IMPORTANCE_HIGH Notification + setFullScreenIntent
                                       │ (if screen locked / off)
                                       ▼
                            [AlarmTriggerActivity]
                            (showWhenLocked, turnScreenOn, FLAG_KEEP_SCREEN_ON, BackHandler)
                                       │
                                       ▼ (SlideToDismiss >= 85%)
                            [AlarmTriggerViewModel.dismissAlarm()]
                               ├──► AlarmAudioController.stop()
                               ├──► MonitoringNotificationHelper.cancelArrivalNotification(id)
                               ├──► AlarmRepository.setEnabled(id, false)
                               ├──► LocationServiceController.syncMonitoring(hasOtherActive)
                               ├──► MonitorStateHolder.reset() (if no other active)
                               └──► Activity.finish()
```

### Recommended Project Structure

```
app/src/main/java/dev/carloslira/cheguei/
├── service/
│   ├── AlarmAudioController.kt          # @Singleton MediaPlayer (USAGE_ALARM, 6s fade-in) + VibratorManager
│   ├── LocationMonitorService.kt        # Updated: trigger -> AlarmAudioController + silent FSI + debug inject
│   └── MonitoringNotificationHelper.kt  # Updated: silent arrival_alarm_channel + setFullScreenIntent
├── ui/
│   ├── home/
│   │   ├── HomeScreen.kt                # Updated: FSI permission banner (API 34+) + Debug chip (BuildConfig.DEBUG)
│   │   ├── HomeViewModel.kt             # Updated: canUseFullScreenIntent state + debug simulator actions
│   │   └── HomeUiState.kt               # Updated: showFullScreenIntentBanner
│   ├── debug/
│   │   ├── MockRouteSimulator.kt        # BuildConfig.DEBUG-gated stepped approach & coordinate injector
│   │   └── DebugSimulatorSheet.kt       # ModalBottomSheet/Dialog to pick active alarm & run simulation
│   └── trigger/
│       ├── AlarmTriggerActivity.kt      # Lock-screen Activity (showWhenLocked, turnScreenOn, KEEP_SCREEN_ON)
│       ├── AlarmTriggerScreen.kt        # Pulse animation, destination label, mode badge, SlideToDismiss, BackHandler
│       ├── AlarmTriggerViewModel.kt     # @HiltViewModel handling dismiss sequence
│       └── SlideToDismiss.kt            # Custom Compose horizontal drag track (>= 85% threshold)
└── domain/model/
    └── MonitorState.kt                  # Optional: include triggerMode in MonitorState.Triggered
```

### Pattern 1: Silent `IMPORTANCE_HIGH` Channel + `FullScreenIntent`
**What:** Create a dedicated `IMPORTANCE_HIGH` channel with `setSound(null, null)` and `enableVibration(false)`, and attach `setFullScreenIntent(pendingIntent, true)` to the arrival notification.
**When to use:** Whenever `TriggerValidator` confirms `triggeredAlarms.isNotEmpty()`.
**Example:**
```kotlin
// In MonitoringNotificationHelper.ensureChannels()
manager.deleteNotificationChannel(CHANNEL_ID_ARRIVAL_PREVIEW) // clean up Phase 3 non-silent channel
val arrivalChannel = NotificationChannel(
    CHANNEL_ID_ARRIVAL_ALARM,
    context.getString(R.string.notification_channel_arrival_name),
    NotificationManager.IMPORTANCE_HIGH,
).apply {
    description = context.getString(R.string.notification_channel_arrival_description)
    setSound(null, null)
    enableVibration(false)
}
```
And on the notification builder:
```kotlin
NotificationCompat.Builder(context, CHANNEL_ID_ARRIVAL_ALARM)
    .setSmallIcon(R.mipmap.ic_launcher)
    .setContentTitle(context.getString(R.string.notification_arrival_title, label))
    .setContentText(context.getString(R.string.notification_arrival_body, label))
    .setPriority(NotificationCompat.PRIORITY_MAX)
    .setCategory(NotificationCompat.CATEGORY_ALARM)
    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
    .setOngoing(true)
    .setAutoCancel(false)
    .setContentIntent(fullScreenPendingIntent)
    .setFullScreenIntent(fullScreenPendingIntent, true)
    .build()
```
*(Sources: [developer.android.com](https://developer.android.com/develop/ui/views/notifications/time-sensitive), `cheguei-guardrails`)*

### Pattern 2: `AlarmAudioController` with `USAGE_ALARM` & 6s Coroutine Fade-In
**What:** `@Singleton` controller managing `MediaPlayer`, `AudioFocusRequest`, and `VibratorManager`/`Vibrator`.
**When to use:** Started by `LocationMonitorService` on trigger (using the triggered alarm's `gradualVolume` and `vibrationEnabled` flags), stopped immediately on `SlideToDismiss` or `ACTION_STOP_MONITORING`.
**Example:**
```kotlin
val audioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
    .setAudioAttributes(audioAttributes)
    .build()
audioManager.requestAudioFocus(focusRequest)

val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

val player = MediaPlayer().apply {
    setAudioAttributes(audioAttributes)
    setDataSource(context, uri)
    isLooping = true
    prepare()
    val startVolume = if (gradualVolume) 0.1f else 1.0f
    setVolume(startVolume, startVolume)
    start()
}
```
Fade-in coroutine (`6_000L` ms, `0.1f -> 1.0f`):
```kotlin
if (gradualVolume) {
    fadeJob = scope.launch {
        val steps = 30
        val stepDelayMs = FADE_DURATION_MS / steps // 200ms
        for (step in 1..steps) {
            delay(stepDelayMs)
            val fraction = step / steps.toFloat()
            val volume = 0.1f + (0.9f * fraction)
            mediaPlayer?.setVolume(volume, volume)
        }
    }
}
```

### Pattern 3: `SlideToDismiss` (`>= 85%` Threshold) + `BackHandler`
**What:** Horizontal draggable thumb inside a rounded pill track; snaps back to `0f` if released `< 85%`, triggers `onDismissed()` at `>= 85%`.
**Example:**
```kotlin
BackHandler(enabled = true) {
    // Locked per D-03: require full SlideToDismiss gesture
}
```

### Anti-Patterns to Avoid
- **Starting audio only in `AlarmTriggerActivity.onCreate()`:** If Android 14+ `canUseFullScreenIntent()` is `false`, the Activity won't auto-launch on the lock screen and the user won't hear the alarm. Start `AlarmAudioController` in `LocationMonitorService` when the trigger confirms.
- **Reusing `"arrival_channel"` without renaming:** Android ignores `setSound(null, null)` updates on an already-created `NotificationChannel`. Always migrate to a new channel ID and delete the old one.
- **Calling `MediaPlayer.create(context, uri)`:** `MediaPlayer.create()` prepares immediately with default `USAGE_MEDIA` attributes and cannot reliably switch to `USAGE_ALARM` afterward. Always construct `MediaPlayer()`, call `setAudioAttributes()`, then `setDataSource()`, `prepare()`, `start()`.
- **Injecting `2 km -> 800 m -> inside` jumps without resetting `TriggerValidator`:** `TriggerValidator.MAX_SPEED_METERS_PER_SECOND` (`50.0` m/s) will reject simulated teleports unless the debug action resets `lastAcceptedFix` before jumping, while keeping the final 2 inside-radius hits consecutive without reset.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| System alarm sound lookup | Bundled MP3 assets | `RingtoneManager.getDefaultUri(TYPE_ALARM)` with `TYPE_RINGTONE` fallback | Respects user's system alarm tone and keeps APK size minimal (`D-01`) |
| Back button interception | Overriding `onBackPressed()` | `androidx.activity.compose.BackHandler` | Lifecycle-aware, works with Android 13+ predictive back |
| Android 14+ FSI permission UI | Custom instructions without deep link | `NotificationManager.canUseFullScreenIntent()` + `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` | Direct OS settings toggle for Special App Access |
| Distance math for mock waypoints | Custom spherical trig | Existing `GeoUtils` / `SphericalUtil` offset math | Already tested in `GeoUtilsTest.kt` |

## Common Pitfalls

### Pitfall 1: `NotificationChannel` Sound Caching on Upgrades
**What goes wrong:** Phase 3 created `arrival_channel` with default notification sound. Updating `MonitoringNotificationHelper` to call `setSound(null, null)` on the same `"arrival_channel"` ID has no effect on devices/emulators that already installed Phase 3.
**How to avoid:** Delete `CHANNEL_ID_ARRIVAL_PREVIEW` (`"arrival_channel"`) and create `CHANNEL_ID_ARRIVAL_ALARM = "arrival_alarm_channel"` with `setSound(null, null)` and `enableVibration(false)`.

### Pitfall 2: `AlarmTriggerActivity` Not Opening When App Is in Foreground
**What goes wrong:** When the user has `HomeScreen` open (or is testing with `MockRouteSimulator`), Android's `setFullScreenIntent` posts a heads-up notification instead of launching `AlarmTriggerActivity` over the unlocked screen.
**How to avoid:** In `HomeScreen` / `MainActivity`, observe `MonitorStateHolder.state` (via `HomeUiState` or `MainActivity` lifecycle-aware collection). When `MonitorState.Triggered` is emitted while the app is resumed, launch `AlarmTriggerActivity` directly (and `launchMode="singleTop"` prevents duplicate instances if both notification tap and foreground launch occur).

### Pitfall 3: `TriggerValidator` Speed Filter Rejecting `MockRouteSimulator` Steps
**What goes wrong:** `TriggerValidator` rejects fixes where implied speed `> 50.0` m/s (`180 km/h`) [VERIFIED: TriggerValidator.kt:53-68, 119]. Stepping `2 km -> 800 m -> inside radius` every 1.5 seconds implies `800 m/s`, causing `ValidationResult.Rejected`.
**How to avoid:** Have `ACTION_INJECT_MOCK_LOCATION` accept `EXTRA_RESET_VALIDATOR` (default `false`, only honored when `BuildConfig.DEBUG`) so large simulated jumps (`2 km`, `800 m`, `inside hit 1`) reset `lastAcceptedFix`, while `inside hit 2` runs without reset to prove the 2-hit rule.

### Pitfall 4: `MediaPlayer` `IllegalStateException` or Null Ringtone URI
**What goes wrong:** Some emulators or stripped ROMs return `null` for `RingtoneManager.getDefaultUri(TYPE_ALARM)` or throw `IOException` / `IllegalStateException` if `stop()` is called when not playing.
**How to avoid:** Chain fallbacks (`TYPE_ALARM` -> `TYPE_RINGTONE` -> `TYPE_NOTIFICATION`), guard all `MediaPlayer` calls in `try/catch (Exception)`, and always release + null out `mediaPlayer` in `stop()`.

### Pitfall 5: `LocationMonitorService` Stopping Before `AlarmTriggerActivity` Finishes or Vice Versa
**What goes wrong:** Look at `LocationMonitorService.kt` lines 146-163: `alarmRepository.observeAlarms()` stops `LocationMonitorService` as soon as `enabledAlarms.isEmpty()`. In `handleLocation()` (lines 242-255), `LocationMonitorService` currently calls `alarmRepository.setEnabled(alarm.id, false)` immediately when triggered! That causes `observeAlarms()` to emit `emptyList()` and call `stopForegroundAndSelf()` *before* the user even dismisses the alarm!
**How to avoid:** Either:
1. Keep the triggered alarm enabled in Room until `SlideToDismiss` completes (`D-03`: "Ao completar `SlideToDismiss`: ... Desativar o alarme disparado no Room (`isEnabled = false`)") and mark it as triggered/suppressed in `LocationMonitorService` (or `MonitorState.Triggered`), OR
2. Have `LocationMonitorService` only disable the alarm on `SlideToDismiss` (which literally matches `D-03` and `TRIG-04`: *"Completing `SlideToDismiss` stops audio/vibration immediately, disables the alarm in Room, and stops `LocationMonitorService` if no other alarms remain active"*).
Keeping `isEnabled = true` until `SlideToDismiss` completes (while ignoring re-triggers for that `alarmId` in `LocationMonitorService` once `MonitorState.Triggered` is active) aligns 100% with `D-03` and prevents premature service shutdown!

## Code Examples

### Lock-Screen Activity Setup (`AlarmTriggerActivity.kt`)
```kotlin
// Source: developer.android.com/reference/android/app/Activity#setShowWhenLocked(boolean)
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
    } else {
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
        )
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    enableEdgeToEdge()
    // ...
}
```

### Android 14+ Full-Screen Intent Permission Check & Settings Intent
```kotlin
// Source: developer.android.com/reference/android/app/NotificationManager#canUseFullScreenIntent()
fun canUseFullScreenIntent(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
    val manager = context.getSystemService(NotificationManager::class.java) ?: return true
    return manager.canUseFullScreenIntent()
}

fun openFullScreenIntentSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        context.startActivity(fallback)
    }
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED` / `FLAG_TURN_SCREEN_ON` | `Activity.setShowWhenLocked(true)` / `setTurnScreenOn(true)` | API 27 (Android 8.1) | Direct Activity APIs; keep deprecated flags only for API 26 |
| `AudioManager.STREAM_ALARM` on `MediaPlayer.setAudioStreamType()` | `AudioAttributes.Builder().setUsage(USAGE_ALARM)` + `AudioFocusRequest` | API 21 / 26 | `setAudioStreamType` is deprecated; `AudioAttributes` is required |
| `Context.VIBRATOR_SERVICE` (`Vibrator`) | `Context.VIBRATOR_MANAGER_SERVICE` (`VibratorManager.defaultVibrator`) | API 31 (Android 12) | Use `VibratorManager` on API 31+ with `Vibrator` fallback for API 26–30 |
| Implicit `USE_FULL_SCREEN_INTENT` install grant | `NotificationManager.canUseFullScreenIntent()` + `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` | API 34 (Android 14) | Play Store may auto-revoke for non-exempt apps; must check and guide user |

## Assumptions Log

| # | Claim | Section | Risk if Wrong |
|---|-------|---------|---------------|
| A1 | `MonitorState.Triggered` can carry `triggerMode: TriggerMode` (or `AlarmTriggerActivity` can read `alarmRepository.getById(alarmId)` as fallback) | Architecture Patterns | Low — `AlarmTriggerActivity` receives `EXTRA_TRIGGER_MODE` in Intent extras and can default to `TriggerMode.ENTER` |

## Open Questions

None — all requirements (`TRIG-01..05`) and locked decisions (`D-01..05`) have clear, verified Android SDK and codebase integration paths.

## Environment Availability

| Dependency | Required By | Available | Version | Fallback |
|------------|------------|-----------|---------|----------|
| OpenJDK | Gradle / Android build & unit tests | ✓ | 17.0.21.1 | — |
| Gradle Wrapper | `./gradlew testDebugUnitTest` | ✓ | 9.3.1 | — |
| Android Emulator / Physical Device | Instrumented / manual lock-screen & audio E2E | — (not probed) | — | JVM unit tests + `MockRouteSimulator` on device |

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (`4.13.2`), MockK (`1.14.13`), Turbine (`1.2.1`), `kotlinx-coroutines-test` (`1.11.0`) [VERIFIED: app/build.gradle.kts:75-78] |
| Config file | `app/build.gradle.kts` (`testOptions { unitTests.isIncludeAndroidResources = false }`) |
| Quick run command | `./gradlew testDebugUnitTest` |
| Full suite command | `./gradlew testDebugUnitTest` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TRIG-01 | Silent `IMPORTANCE_HIGH` channel (`setSound(null, null)`), `setFullScreenIntent`, `canUseFullScreenIntent` banner state | unit | `./gradlew testDebugUnitTest --tests "*.MonitoringNotificationHelperTest"` / `HomeViewModelTest` | ✅ (extend existing) |
| TRIG-02 | `SlideToDismiss` >= 85% threshold calculation & `TriggerMode` display mapping | unit | `./gradlew testDebugUnitTest --tests "*.SlideToDismissTest"` | ❌ Wave 0 |
| TRIG-03 | `AlarmAudioController` fade-in volume curve (`0.1f -> 1.0f` over 6s) & `gradualVolume = false` immediate `1.0f` | unit | `./gradlew testDebugUnitTest --tests "*.AlarmAudioControllerTest"` | ❌ Wave 0 |
| TRIG-04 | `AlarmTriggerViewModel.dismissAlarm()` stops audio/vibration, cancels notification, disables alarm in Room, stops service if no other active alarms, resets state | unit | `./gradlew testDebugUnitTest --tests "*.AlarmTriggerViewModelTest"` | ❌ Wave 0 |
| TRIG-05 | `MockRouteSimulator` coordinate generation (`2 km -> 800 m -> inside radius` with 2 hits) | unit | `./gradlew testDebugUnitTest --tests "*.MockRouteSimulatorTest"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** `./gradlew compileDebugKotlin && ./gradlew testDebugUnitTest`
- **Per wave merge:** `./gradlew testDebugUnitTest`
- **Phase gate:** Full suite green before `/gsd-verify-work` + physical/emulator E2E checklist for lock-screen `FullScreenIntent` & `USAGE_ALARM` audio.

### Wave 0 Gaps
- [ ] `app/src/test/java/dev/carloslira/cheguei/service/AlarmAudioControllerTest.kt` — covers `TRIG-03` fade-in curve & stop behavior
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/trigger/SlideToDismissTest.kt` — covers `TRIG-02` 85% threshold logic
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/trigger/AlarmTriggerViewModelTest.kt` — covers `TRIG-04` dismissal orchestration
- [ ] `app/src/test/java/dev/carloslira/cheguei/ui/debug/MockRouteSimulatorTest.kt` — covers `TRIG-05` stepped waypoint generation

## Security Domain

`security_enforcement` is enabled (`ASVS Level 1`) [VERIFIED: .planning/config.json:37-38].

### Applicable ASVS Categories
| ASVS Category | Applies | Standard Control |
|---------------|---------|-----------------|
| V2 Authentication | no | Offline-first single-user app, no auth |
| V3 Session Management | no | No sessions |
| V4 Access Control | yes | `AlarmTriggerActivity` MUST be `android:exported="false"` in `AndroidManifest.xml` so external apps cannot spoof alarm triggers |
| V5 Input Validation | yes | Validate `alarmId` (`> 0L`) and coordinates (`lat in -90..90`, `lng in -180..180`) in `AlarmTriggerActivity` and `MockRouteSimulator` |
| V6 Cryptography | no | No secrets or crypto |

### Known Threat Patterns for Android Alarm / Debug Components
| Pattern | STRIDE | Standard Mitigation |
|---------|--------|---------------------|
| Exported `AlarmTriggerActivity` / Service spoofing | Spoofing / Tampering | `android:exported="false"` on `AlarmTriggerActivity` and `LocationMonitorService`; `PendingIntent.FLAG_IMMUTABLE` |
| Debug simulator leaked to release APK | Elevation of Privilege / Tampering | Guard all debug UI and `ACTION_INJECT_MOCK_LOCATION` handling with `if (BuildConfig.DEBUG)` |

## Sources

### Primary (HIGH confidence)
- In-repo files read this session: `LocationMonitorService.kt`, `MonitoringNotificationHelper.kt`, `MonitorStateHolder.kt`, `TriggerValidator.kt`, `HomeScreen.kt`, `HomeViewModel.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`, `ActiveMonitorCard.kt`
- `developer.android.com` (via WebSearch): `NotificationManager.canUseFullScreenIntent()`, `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`, `Activity.setShowWhenLocked()`, `Activity.setTurnScreenOn()`, `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON`, `AudioAttributes.USAGE_ALARM`, `AudioFocusRequest`, `VibratorManager`, `androidx.activity.compose.BackHandler`

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; all APIs are standard Android SDK (`minSdk 26`, `compileSdk 36`)
- Architecture: HIGH — directly extends verified Phase 3 `LocationMonitorService`, `MonitorStateHolder`, and `MonitoringNotificationHelper`
- Pitfalls: HIGH — identified channel-caching, foreground-trigger, `TriggerValidator` 50 m/s speed-filter, and premature service-stop edge cases from reading actual source files

**Research date:** 2026-12-29
**Valid until:** 2027-01-28 (stable Android platform APIs)
