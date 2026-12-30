# Phase 6: Schema Migration v1→v2 & Headphone Audio Routing - Discussion Log

> **Audit trail only.** Do not use as input to planning, research, or execution agents.
> Decisions are captured in CONTEXT.md — this log preserves the alternatives considered.

**Date:** 2026-12-29
**Phase:** 6-schema-migration-v1-v2-headphone-audio-routing
**Areas discussed:** AlarmEditorSheet toggle, No-headphone trigger fallback, Disconnect ramp & res/raw fallback tone

---

## Opção "Tocar só no fone" no `AlarmEditorSheet` (`AUDIO-01`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Desligado por padrão (`false`) em novos alarmes e migrados da v1.0, com subtítulo curto *"Se o fone desconectar, toca no alto-falante"* | ✓ |
| **b** | Ligado por padrão (`true`) para novos alarmes | |

**User's choice:** Option **a** (confirmed recommended defaults).

---

## Disparo sem fone conectado (`AUDIO-02`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Tocar imediatamente no alto-falante com fade-in normal de 6s + vibração | ✓ |
| **b** | Vibrar apenas por ~5s antes de começar a tocar no alto-falante | |

**User's choice:** Option **a** (confirmed recommended defaults).

---

## Desconexão durante o toque e som fallback em `res/raw/` (`AUDIO-02` / `AUDIO-03`)

| Option | Description | Selected |
|--------|-------------|----------|
| **a** | Continuar fade-in (ou reiniciar brevemente de `0.1f` em 3s se já estava no máximo); som `res/raw/` limpo e suave (pulso harmônico em loop) | ✓ |
| **b** | Manter volume atual sem reiniciar fade-in; bipe clássico simples | |

**User's choice:** Option **a** (confirmed recommended defaults).

---

## the agent's Discretion

- Asset exato em `res/raw/` e posicionamento do toggle no `AlarmEditorSheet`.

## Deferred Ideas

- `SCHED-01` / `SCHED-02` (Fase 7; apenas as colunas entram na `MIGRATION_1_2` da Fase 6).
