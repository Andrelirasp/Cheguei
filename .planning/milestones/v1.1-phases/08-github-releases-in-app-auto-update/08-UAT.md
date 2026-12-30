---
status: complete
phase: 08-github-releases-in-app-auto-update
source: [08-01-SUMMARY.md, 08-02-SUMMARY.md]
started: 2026-12-29T19:22:00-03:00
updated: 2026-12-29T21:29:45-03:00
---

## Current Test

[testing complete]

## Tests

### 1. Ícone e Diálogo de Atualização na Home

expected: No topo da HomeScreen (ao lado de "Cheguei"), há um ícone discreto de atualização. Ao tocar nele, abre o diálogo de atualização em M3 Dark exibindo a versão atual (v1.0.0), o status da última verificação e o botão "Verificar atualizações", sem bloquear o uso dos alarmes.
result: pass

### 2. Verificação Manual de Atualizações

expected: Ao tocar em "Verificar atualizações", o app consulta o GitHub Releases sem travar a interface. Como o repositório Andrelirasp/Cheguei ainda não possui uma release pública publicada (ou se estiver offline), o diálogo exibe uma mensagem de erro amigável com a opção "Tentar novamente" sem fechar ou travar o app.
result: pass

### 3. Download, SHA-256 e Fluxo de Instalação (quando houver release pública)

expected: Havendo uma release mais nova no GitHub com cheguei-vX.Y.Z.apk e checksum.txt, tocar em "Baixar e instalar" (ou "Atualizar" no banner) mostra barra de progresso com opção "Cancelar", valida o SHA-256, solicita "Instalar apps desconhecidos" se necessário e abre o instalador do Android automaticamente ao retornar (ON_RESUME).
result: skipped
reason: "Repositório Andrelirasp/Cheguei ainda sem release pública publicada; fluxo coberto pelos testes unitários."

## Summary

total: 3
passed: 2
issues: 0
pending: 0
skipped: 1

## Gaps
