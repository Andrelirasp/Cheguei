---
id: "261229-i7i"
slug: "gerar-icone-app"
type: "quick"
status: "complete"
---

# Quick Task 261229-i7i: Gerar ícone do App Cheguei

## Goal
Criar e integrar o ícone de lançamento (*Adaptive Icon* + *mipmaps* legados) do **Cheguei**, alinhado à identidade visual do app (`NightBackground` `#0B0F14`, `CalmCyanPrimary` `#5EC2E6`, `NightTextPrimary` `#E6EDF3` e `DiscreetAmber` `#E5A93C`).

## Tasks
1. Criar `ic_launcher_background.xml` e `ic_launcher_foreground.xml` (VectorDrawable 108dp com safe zone) e `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`.
2. Renderizar os *mipmaps* PNG (`mdpi`..`xxxhdpi`) para `ic_launcher.png` e `ic_launcher_round.png`.
3. Declarar `android:icon` e `android:roundIcon` em `AndroidManifest.xml` e validar com `./gradlew assembleDebug`.
