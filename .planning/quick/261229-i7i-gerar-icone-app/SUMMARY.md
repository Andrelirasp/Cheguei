---
id: "261229-i7i"
slug: "gerar-icone-app"
status: "complete"
completed: "2026-12-29"
---

# Quick Task 261229-i7i Summary: Ícone do App Cheguei

## Delivered
- **Adaptive Icon (Android 8.0+ / `anydpi-v26`):**
  - `app/src/main/res/drawable/ic_launcher_background.xml` (gradiente radial `#142333` -> `#0B0F14`)
  - `app/src/main/res/drawable/ic_launcher_foreground.xml` (pin geométrico em `#5EC2E6`, sino em `#E6EDF3`, badalo em `#E5A93C` e arcos de onda concêntricos)
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` e `ic_launcher_round.xml` (incluindo camada `<monochrome>`)
- **Legacy Mipmap PNGs:** `ic_launcher.png` e `ic_launcher_round.png` gerados em `mipmap-mdpi`, `mipmap-hdpi`, `mipmap-xhdpi`, `mipmap-xxhdpi` e `mipmap-xxxhdpi`.
- **Manifest:** `app/src/main/AndroidManifest.xml` atualizado com `android:icon="@mipmap/ic_launcher"` e `android:roundIcon="@mipmap/ic_launcher_round"`.

## Verification
- `./gradlew assembleDebug` — `BUILD SUCCESSFUL`
