# Cheguei

Aplicativo Android gratuito, sem anúncios e *offline-first* de alarme por localização, feito para quem dorme ou descansa no transporte público e precisa acordar antes da parada certa — mesmo com a tela bloqueada, em modo silencioso/Não Perturbe ou atravessando túneis.

## Destaques

- **Monitoramento confiável em primeiro plano:** `LocationMonitorService` (`ForegroundService` de localização) com `FusedLocationProviderClient` e polling adaptativo (`PollingPolicy`), evitando atrasos de Doze do `GeofencingClient` e sem exigir `ACCESS_BACKGROUND_LOCATION`.
- **Resiliência em túneis e metrô (`v2.0.0`):** `DeadReckoningEstimator` + `InertialSensorTracker` estimam deslocamento durante perda de GPS (até 120s / 2.000m) com detecção de parada (ZUPT) e confirmação reforçada (3 hits) no `TriggerValidator`.
- **Disparo impossível de ignorar:** `AlarmTriggerActivity` via `FullScreenIntent` na tela de bloqueio, slider de desligamento (`SlideToDismiss`), vibração e `AlarmAudioController` em `USAGE_ALARM` com fade-in gradual.
- **Modo só no fone:** opção por alarme para tocar apenas em fones Bluetooth/cabeados, com fallback automático para o alto-falante caso o fone desconecte.
- **Agendamento recorrente:** dias da semana e janela de horário (incluindo virada de meia-noite) com reprogramação automática após reinicialização (`BOOT_COMPLETED`).
- **Mapa sem API key:** MapLibre Native (`13.7.1`) com estilo escuro OpenFreeMap, raio geográfico real (polígono GeoJSON de 64 vértices) e busca via `Geocoder` nativo.
- **Auto-atualização via GitHub Releases:** verificação manual ou a cada 24h em `Andrelirasp/Cheguei`, validação obrigatória de `SHA-256` (`checksum.txt`) e instalação via `FileProvider`.

## Stack

- **Linguagem & UI:** Kotlin `2.2.10`, Jetpack Compose, Material 3 (Dark Mode)
- **Build & DI:** AGP `9.1.1`, KSP `2.3.16`, Hilt `2.61`
- **Persistência:** Room `2.8.5`, DataStore Preferences `1.3.0`
- **Localização & Mapa:** Google Play Services Location `21.4.0`, MapLibre Android SDK `13.7.1`

## Permissões Utilizadas

- `ACCESS_FINE_LOCATION` / `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` — monitoramento ativo enquanto há alarme armado
- `POST_NOTIFICATIONS` / `USE_FULL_SCREEN_INTENT` / `VIBRATE` — notificação persistente e alerta de chegada
- `RECEIVE_BOOT_COMPLETED` / `SCHEDULE_EXACT_ALARM` — agendamento recorrente de janelas de horário
- `INTERNET` / `REQUEST_INSTALL_PACKAGES` — tiles do mapa e atualização opcional via GitHub Releases

## Download e Instalação

Baixe o APK assinado mais recente (`cheguei-vX.Y.Z.apk`) e o `checksum.txt` na aba [Releases](https://github.com/Andrelirasp/Cheguei/releases).

Para conferir a integridade do APK antes de instalar:

```bash
sha256sum -c checksum.txt
```

## Build & Release Local

### Pré-requisitos
- JDK 17+ e Android SDK (`compileSdk 36`, `minSdk 26`)
- Para builds de release assinados: copie `keystore.properties.example` para `keystore.properties` (ignorado pelo Git) apontando para seu `.jks`.

### Comandos

```bash
# Testes unitários e compilação debug
./gradlew :app:testDebugUnitTest :app:compileDebugKotlin

# Dry-run de release (testes + assembleRelease + assinatura + SHA-256 em dist/)
./scripts/release.sh --dry-run

# Publicar release no GitHub (requer gh autenticado e working tree limpo)
./scripts/release.sh
```

Consulte [CHANGELOG.md](CHANGELOG.md) para o histórico completo de versões.
