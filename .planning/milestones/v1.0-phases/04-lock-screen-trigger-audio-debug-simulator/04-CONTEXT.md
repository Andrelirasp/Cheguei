---
phase: 04-lock-screen-trigger-audio-debug-simulator
status: discussed
decisions_locked: true
created: 2026-12-29T13:30:30-03:00
---

# Phase 4: Lock-Screen Trigger, Audio & Debug Simulator — Context

## Locked Decisions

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

## Deferred / Out of Scope for Phase 4
- Substituição do `ActiveMonitorCard` por bolinha de status ao lado do título do alarme (registrado em `.planning/todos/pending/home-status-dot-replacing-monitor-card.md`).
- Roteamento exclusivo para fones com fallback para alto-falante (`AUDIO-01`, v2).
