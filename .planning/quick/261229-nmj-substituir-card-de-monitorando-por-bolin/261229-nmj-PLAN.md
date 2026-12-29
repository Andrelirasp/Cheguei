---
phase: quick
plan: 261229-nmj
type: execute
wave: 1
depends_on: []
files_modified:
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeUiState.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeViewModel.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/HomeScreen.kt
  - app/src/main/java/dev/carloslira/cheguei/ui/home/ActiveMonitorCard.kt
  - app/src/test/java/dev/carloslira/cheguei/ui/home/HomeViewModelTest.kt
autonomous: true
requirements: []
must_haves:
  truths:
    - "HomeScreen no longer displays the top ActiveMonitorCard"
    - "Each AlarmListItem displays a status dot next to the alarm title: pulsing blue when enabled, red when disabled, orange when enabled with weak GPS signal"
---

# Quick Task 261229-nmj: Substituir card de Monitorando por bolinha de status ao lado do título do alarme

## Objective
Remove `ActiveMonitorCard` from Home and render an inline `AlarmStatusDot` next to each alarm's title in `AlarmListItem`.
