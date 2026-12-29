---
created: 2026-12-29T13:26:00-03:00
title: Substituir card de Monitorando por bolinha de status ao lado do título do alarme
area: ui
status: completed
---

## Problem / Request

Durante o UAT da Fase 3, o usuário solicitou registrar para alteração futura:
- Remover o card superior `ActiveMonitorCard` ("Monitorando").
- Exibir uma bolinha de status diretamente ao lado do título de cada alarme na lista da Home:
  - **Azul pulsando:** alarme ativo / monitorando normalmente.
  - **Vermelha:** alarme desativado.
  - **Laranja:** baixa precisão no GPS (`isWeakSignal`).

## Scope

- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt` (`AlarmListItem` + remoção do `ActiveMonitorCard`)
- `app/src/main/java/dev/carloslira/cheguei/ui/home/ActiveMonitorCard.kt`
- `app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt` / `HomeViewModel.kt`
