# Phase 7: Recurring Commute Schedules - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-29
**Phase:** 7-recurring-commute-schedules
**Areas discussed:** AlarmEditorSheet schedule UI, overnight window validation, initial save state, Home summary & Android 14+ fallback

---

## Seletor de agendamento no `AlarmEditorSheet` (`SCHED-01`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Switch *"Repetir por horário"* (desligado por padrão) expandindo presets, chips `S T Q Q S S D` e `TimePicker` (`07:00 – 09:00`) | ✓ |
| **b** | Deixar dias e horários sempre visíveis sem switch | |

**User's choice:** **1a** — mantém o modal limpo para alarmes pontuais e entrega fluxo rápido de deslocamento recorrente.

---

## Validação da janela de horário (`Início` / `Fim`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Suportar janela cruzando meia-noite (`22:00 – 02:00`) e impedir `Início == Fim` | ✓ |
| **b** | Exigir `Fim > Início` no mesmo dia | |

**User's choice:** **2a** — essencial para turnos noturnos/retornos tardios e evita agendamentos ambíguos.

---

## Estado inicial ao salvar um alarme com agendamento ativo (`SCHED-01`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Dentro da janela: arma e inicia monitoramento; fora da janela: salva `isEnabled = false` aguardando próximo início | ✓ |
| **b** | Sempre salvar `isEnabled = true` mesmo fora da janela | |

**User's choice:** **3a** — respeita intenção imediata dentro da janela e economiza bateria fora do horário.

---

## Resumo na Home e disparo em Android 14+ (`SCHED-02`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Resumo discreto no card da Home + se Android 14+ bloquear FGS em segundo plano, arma no Room (`armedBySchedule = true`) e posta notificação de toque único | ✓ |
| **b** | Mostrar agendamento apenas no editor | |

**User's choice:** **4a** — dá visibilidade sem poluir o card e preserva `armedBySchedule = true` para desarme no fim da janela.
