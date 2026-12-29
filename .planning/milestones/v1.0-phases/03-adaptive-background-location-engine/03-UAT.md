---
status: complete
phase: 03-adaptive-background-location-engine
source:
  - 03-01-SUMMARY.md
  - 03-02-SUMMARY.md
  - 03-03-SUMMARY.md
started: 2026-12-29T13:20:00-03:00
updated: 2026-12-29T13:26:30-03:00
---

## Current Test
<!-- OVERWRITE each test - shows where we are -->

[testing complete]

## Tests

### 1. Permissão Just-in-Time ao ativar ou salvar alarme
expected: Ao tocar em "Salvar" no editor de alarme (ou ligar o switch de um alarme na Home) sem permissões concedidas, aparece o diálogo explicativo antes do prompt do sistema (Localização e Notificações). Ao conceder, o alarme fica ativo e o serviço de monitoramento inicia.
result: pass

### 2. Recusa de permissão mantém fluxo sem travar
expected: Ao negar a permissão de localização ou notificação (no diálogo explicativo ou no prompt do sistema), o app não trava; o alarme fica salvo/mantido como desativado (switch desligado) e o monitoramento em segundo plano não inicia.
result: pass

### 3. Notificação persistente de monitoramento com distância
expected: Com um alarme ativo e permissões concedidas, aparece uma notificação persistente na barra do Android exibindo "Monitorando • Faltam X para [Destino]" (ou "Monitorando • [Destino]" antes do primeiro sinal) e o card ativo na Home mostra o status em tempo real.
result: pass

### 4. Ação rápida "Parar monitoramento" na notificação
expected: Ao tocar em "Parar monitoramento" na notificação persistente, a notificação some, o serviço em segundo plano é encerrado e o switch do alarme na Home volta imediatamente para desligado.
result: pass

### 5. Banner discreto de otimização de bateria
expected: Com um alarme ativo (quando o app ainda está sob otimização de bateria do sistema), aparece uma banner discreto na Home. Tocar em "Configurar" abre as configurações de bateria/app do sistema, e tocar em "Dispensar" oculta o banner persistentemente.
result: pass

## Summary

total: 5
passed: 5
issues: 0
pending: 0
skipped: 0
blocked: 0

## Gaps

[none yet]
