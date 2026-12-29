---
status: complete
phase: 04-lock-screen-trigger-audio-debug-simulator
source:
  - 04-01-SUMMARY.md
  - 04-02-SUMMARY.md
  - 04-03-SUMMARY.md
started: 2026-12-29T16:44:00-03:00
updated: 2026-12-29T16:58:36-03:00
---

## Current Test

[testing complete]

## Tests

### 1. Simulador de rota em Debug (MockRouteSimulator)
expected: Na barra superior da Home aparece o chip discreto de debug; ao tocar, abre o painel de simulação permitindo selecionar o alarme ativo e rodar a aproximação em etapas (2 km -> 800 m -> dentro do raio) ou injetar coordenadas.
result: pass

### 2. Tela de disparo sobre bloqueio, fade-in de áudio e vibração
expected: Ao confirmar a chegada pelo simulador (inclusive com a tela bloqueada), a tela de alarme abre com pulso animado, nome do destino e modo; o som do alarme sobe gradualmente (~6s) com vibração rítmica mesmo no Silencioso/DND, sem som duplicado de notificação.
result: pass

### 3. Trava do botão Voltar e gesto SlideToDismiss
expected: O botão/gesto Voltar não fecha o alarme; soltar antes de 85% retorna o controle ao início; deslizar até o fim (>= 85%) para áudio/vibração imediatamente, desativa o alarme na Home, encerra o serviço e fecha a tela.
result: pass

### 4. Aviso de Tela Cheia no Android 14+ (FullScreenIntent)
expected: No Android 14+, se a permissão de tela cheia estiver revogada, aparece um banner discreto na Home com atalho para as configurações do sistema; se já estiver liberada (ou em Android <= 13), o banner permanece oculto.
result: pass

## Summary

total: 4
passed: 4
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

[none yet]
