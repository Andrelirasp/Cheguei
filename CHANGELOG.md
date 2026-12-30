# Changelog

Todas as mudanças notáveis deste projeto estão documentadas neste arquivo.
O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/) e o versionamento segue [SemVer](https://semver.org/lang/pt-BR/).

## [2.0.0] - 2026-12-30

### Adicionado
- **Dead-reckoning inercial para túneis e metrô (`DeadReckoningEstimator`, `InertialSensorTracker`):** estima posição e velocidade durante perda temporária de sinal GPS (teto de 120s / 2.000m) usando sensores inerciais (`TYPE_LINEAR_ACCELERATION`, `TYPE_ROTATION_VECTOR` / acelerômetro + magnetômetro) e detecção de parada (ZUPT).
- **Segurança de disparo em estimativa (`TriggerValidator`):** exige 3 leituras consecutivas para disparo em modo estimado (`isEstimated = true`) e bloqueia transição de `EXIT` com leituras sintéticas, retomando a validação normal ao recuperar o GPS real.
- **UX de túnel e simulador:** notificação persistente e indicador na `HomeScreen` exibem o estado de estimativa/túnel; `MockRouteSimulator` e `DebugSimulatorSheet` (somente `BuildConfig.DEBUG`) ganharam simulação de perda de GPS em túnel.
- **Robustez de agendamento (`ScheduleReceiver`):** supressão de rearmamento após parada manual dentro da janela ativa e armamento retroativo no `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` quando o aparelho já está dentro da janela configurada.

### Corrigido
- Silenciamento garantido do `AlarmAudioController` ao encerrar a janela agendada (`END`), mesmo com múltiplos alarmes ou tela de disparo ativa.
- Proteção contra inputs não finitos e timestamps não monotônicos no `DeadReckoningEstimator`.
- Preservação do estado de dead-reckoning no `LocationMonitorService` quando `observeAlarms` emite atualizações, e registro de sensores com `Handler` do `Looper.getMainLooper()`.
- Limpeza de código morto e acoplamentos (`drWakeLock` não utilizado, guarda de `Build.VERSION_CODES.P` no roteamento de áudio, throttle de progresso no download de atualização e centralização de `hasEnabledAlarms()` / `AlarmTriggerActivity.createIntent()`).

## [1.1.0] - 2026-12-29

### Adicionado
- **Áudio exclusivo para fone (`AlarmAudioController`):** opção *"Tocar só no fone"* por alarme com roteamento para Bluetooth/cabeado e fallback automático para alto-falante via `AudioDeviceCallback` se o fone desconectar durante o disparo.
- **Agendamento recorrente (`ScheduleWindowCalculator`, `ScheduleAlarmManager`, `ScheduleReceiver`):** seleção de dias da semana (`Seg–Dom`, atalhos úteis/fim de semana) e janela de horário (incluindo virada de meia-noite), com persistência em Room (`MIGRATION_1_2`) e fallback por notificação no Android 14+.
- **Auto-update via GitHub Releases (`GitHubReleaseClient`, `UpdateRepository`, `ApkInstaller`):** checagem manual e periódica (1x/24h via `DataStore`), download em `cacheDir`, verificação obrigatória de `SHA-256` contra `checksum.txt` e instalação via `FileProvider`.
- **Pipeline de release assinado (`scripts/release.sh`):** geração de APK assinado, `checksum.txt` e publicação automatizada no GitHub Releases.

## [1.0.0] - 2026-12-29

### Adicionado
- **Monitoramento em primeiro plano (`LocationMonitorService`):** polling adaptativo (`PollingPolicy`) com `FusedLocationProviderClient` e validação de chegada (`TriggerValidator`) sem uso de `GeofencingClient` ou `ACCESS_BACKGROUND_LOCATION`.
- **Mapa e editor de alarme (`AlarmEditorSheet`):** mapa vetorial MapLibre (`13.7.1`) com estilo escuro OpenFreeMap, polígono geográfico de 64 vértices (`GeoJsonSource`), slider de raio e busca de endereço via `Geocoder`.
- **Disparo confiável (`AlarmTriggerActivity`, `SlideToDismiss`):** tela cheia sobre bloqueio (`FullScreenIntent`), áudio em `USAGE_ALARM` com fade-in gradual de 6s e vibração contínua.
- **Base offline-first:** Jetpack Compose Material 3 Dark Mode, Hilt, Room (`location_alarms`) e DataStore Preferences.

[2.0.0]: https://github.com/Andrelirasp/Cheguei/compare/v1.1.0...v2.0.0
[1.1.0]: https://github.com/Andrelirasp/Cheguei/compare/v1.0...v1.1.0
[1.0.0]: https://github.com/Andrelirasp/Cheguei/releases/tag/v1.0
