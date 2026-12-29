---
status: complete
phase: 07-recurring-commute-schedules
source:
  - 07-01-SUMMARY.md
  - 07-02-SUMMARY.md
started: 2026-12-29T18:59:00-03:00
updated: 2026-12-29T22:02:29.415Z
---

## Current Test

[testing complete]

## Tests

### 1. Configuração de agendamento no editor e validação
expected: No `AlarmEditorSheet`, ao ativar "Repetir por horário", a seção expande mostrando os presets (*Seg–Sex*, *Fins de semana*), os 7 chips de dias (`S T Q Q S S D`) e a janela padrão `07:00`–`09:00`. Tocar em Início/Fim abre o `TimePicker` 24h; tentar salvar sem dias selecionados ou com `Início == Fim` exibe erro inline; janela noturna (ex: `22:00`–`02:00`) exibe dica de virada de dia e permite salvar.
result: pass

### 2. Resumo discreto na Home e estado inicial ao salvar
expected: Salvar um alarme agendado fora da janela atual exibe o resumo discreto no card da Home (ex: `Seg–Sex · 07:00–09:00`) com o switch desligado. Salvar um alarme cuja janela já está ativa no momento salva com o switch ligado e inicia o monitoramento de GPS.
result: pass

### 3. Início automático da janela em segundo plano (Android 14+)
expected: Com um alarme agendado para iniciar em ~2 minutos e o app em segundo plano / tela bloqueada, no horário de início o alarme arma e inicia o monitoramento ou exibe a notificação "Alarme agendado ativo — toque para iniciar GPS"; ao tocar na notificação, o app abre e inicia o monitoramento.
result: pass

### 4. Desarme automático no fim da janela e respeito à parada manual
expected: Quando um alarme armado pelo agendamento atinge o horário de fim da janela, ele desarma automaticamente e para o monitoramento. Se o usuário desativar o alarme manualmente antes do fim da janela, ele permanece desligado após o horário de fim sem ser reativado nem sobrescrito.
result: issue
reported: "Depoiss do horário programado ele ficou na tela de chegada e parou de tocar"
severity: major

## Summary

total: 4
passed: 3
issues: 1
pending: 0
skipped: 0

## Gaps

- truth: "Quando um alarme armado pelo agendamento atinge o horário de fim da janela, ele desarma automaticamente e para o monitoramento (sem deixar tela de disparo travada/silenciada)."
  status: failed
  reason: "User reported: Depoiss do horário programado ele ficou na tela de chegada e parou de tocar"
  severity: major
  test: 4
  artifacts: []
  missing: []
