# Third-Party Notices and Asset Attribution

Copyright (c) 2026 Mohammad Hafiz bin Ismail (mypapit@gmail.com)

This file lists the external libraries, fonts and assets used in Rempit! (`net.mypapit.rempit`), with their licenses and what they add to the app package.

## Libraries

| Component | Purpose | Source | License | Package / Runtime Impact |
| --- | --- | --- | --- | --- |
| libGDX (`gdx`, `gdx-backend-android`, `gdx-freetype`, `gdx-bullet`) `1.14.2` | Cross-platform GLES 3.0 graphics, font rasterization, Bullet 3D collision sweeps | https://libgdx.com / Maven Central (`com.badlogicgames.gdx`) | Apache-2.0 | Core runtime + native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`), 16 KB ELF aligned |
| gdx-vfx (`gdx-vfx-core`, `gdx-vfx-effects`) `0.5.5` | Post-processing chain manager (`VfxManager`), bloom, Gaussian blur, motion blur, FXAA | https://github.com/crashinvaders/gdx-vfx | Apache-2.0 | Pure Java shaders/effects (~95 KB bytecode); reuses offscreen FBO passes with adjustable quality presets |
| gdx-miniaudio (`miniaudio`, `gdx-miniaudio-platform`) `0.9` | 3D spatialized listener/source audio engine, drivetrain pitch modulation, pause/resume | https://github.com/rednblackgames/gdx-miniaudio | Apache-2.0 | Native `.so` libraries: `arm64-v8a` (`6,009,072` B), `armeabi-v7a` (`4,973,460` B), `x86_64` (`5,918,512` B); all `LOAD` segments verified 16 KB aligned |

## Typography

| Asset | Purpose | Source | License | Package Impact |
| --- | --- | --- | --- | --- |
| `Roboto-Bold.ttf`, `Roboto-Medium.ttf` | Upright sans-serif Material 3 display headings, buttons, settings, and sharp HUD telemetry | Android SDK (`platforms/android-28/data/fonts/`) | Apache-2.0 | ~606 KB uncompressed in `app/src/main/assets/fonts/` |

## Game Code and Media Assets

Unless noted, every sound below was synthesized offline for Rempit! as a 22050 Hz 16-bit mono PCM WAV and is licensed under GPL-3.0.

- Upstream code and assets: Rempit! is forked from [Motoman](https://github.com/mammalwong/motoman) (2013) by Marco Wong under GNU GPL-3.0 (`LICENSE`). The inherited 3D track and bike models, textures and base audio stay under GPL-3.0.
- Wikang tyre screech: `app/src/main/assets/data/tyreScreechSound.wav` (`39,734` bytes).
- Spatial and UI sounds: `airplanePassSound.wav`, `uiClickSound.wav`, `stuntCueSound.wav`.
- Two-stroke Kapcai 125 engine: `kapcaiIdleSound.wav` (`105,884` B), `kapcaiExhaustSound.wav` (`70,604` B), `kapcaiCrankSound.wav` (`52,964` B), `kapcaiBackfireSound.wav` (`12,392` B).
- Parallel-twin Sport 250 engine: `sport250IdleSound.wav`, `sport250ExhaustSound.wav`, `sport250CrankSound.wav`, made by `tools/audio/synth_sport250_twin.py` with a 180 degree crank firing pattern.
- Turbo: `turboWhineSound.wav` (compressor whine loop) and `turboBlowOffSound.wav` (blow-off valve release), made by `tools/audio/synth_turbo.py`.
- Announcer voice: `announcer_*.wav`, made by `tools/audio/synth_announcer.py` with the eSpeak NG speech synthesizer (GPL-3.0) through the `espeakng-loader` package, then given echo and compression with numpy. The synthesizer runs only at build time; the game ships the generated audio. A recorded voice can replace these files if the licensing of synthesized speech is a concern.
- Launcher icons and store graphics: `app/src/main/res/mipmap-*`, `app/src/main/res/drawable*/ic_launcher_*`, `store-assets/play-icon-512x512.png` and `store-assets/feature-graphic-1024x500.png` are original artwork for Rempit! (GPL-3.0). The store graphics use the bundled Roboto fonts (Apache-2.0).
- Stunt HUD icons: `app/src/main/assets/data/stunt_wheelie*.png` and `stunt_superman*.png` are procedurally generated 256×256 RGBA badges made for Rempit! (GPL-3.0).
