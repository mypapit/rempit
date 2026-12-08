# Third-Party Notices & Asset Attribution

This document records the external libraries, fonts, and original/inherited assets used in **Rempit!** (`net.mypapit.rempit`), including license compliance and package/runtime notes.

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

## Game Code & Media Assets

- **Upstream Fork Origin**: Forked and modernized from **Motoman** (2013, `mammalwong/motoman`) under **GNU GPL-3.0** (`LICENSE`). Inherited 3D track/bike models, textures, and base audio assets are retained under GPL-3.0.
- **Wikang Tyre Screech (`app/src/main/assets/data/tyreScreechSound.wav`)**: Procedurally synthesized offline for Rempit! (`39,734` bytes, GPL-3.0).
- **Spatial & UI Audio (`airplanePassSound.wav`, `uiClickSound.wav`, `stuntCueSound.wav`)**: Procedurally synthesized offline for Rempit! (22050 Hz 16-bit mono PCM WAV, zero external cost, GPL-3.0).
- **Two-Stroke Kapcai 125 Audio (`kapcaiIdleSound.wav` `105,884` B, `kapcaiExhaustSound.wav` `70,604` B, `kapcaiCrankSound.wav` `52,964` B, `kapcaiBackfireSound.wav` `12,392` B)**: Procedurally synthesized offline for Rempit! (22050 Hz 16-bit mono PCM WAV, zero external cost, GPL-3.0).
- **Parallel-Twin Sport 250 Audio (`sport250IdleSound.wav`, `sport250ExhaustSound.wav`, `sport250CrankSound.wav`)**: Procedurally synthesized offline for Rempit! by `tools/audio/synth_sport250_twin.py` (180 degree crank twin firing pattern, 22050 Hz 16-bit mono PCM WAV, zero external cost, GPL-3.0).
- **Turbo Audio (`turboWhineSound.wav`, `turboBlowOffSound.wav`)**: Procedurally synthesized offline for Rempit! by `tools/audio/synth_turbo.py` (compressor whine loop and blow-off valve release, 22050 Hz 16-bit mono PCM WAV, zero external cost, GPL-3.0).
- **Announcer voice (`announcer_*.wav`)**: Generated offline by `tools/audio/synth_announcer.py` from the eSpeak NG speech synthesizer (GPL-3.0) via the `espeakng-loader` package, then given echo and compression with numpy (22050 Hz 16-bit mono PCM WAV). The synthesizer is used only at build time; the game ships the generated audio. Replace with a recorded voice before store release if the licence of synthesized speech is a concern.
- **Launcher Icons & Store Listing Graphics (`app/src/main/res/mipmap-*`, `app/src/main/res/drawable*/ic_launcher_*`, `store-assets/play-icon-512x512.png`, `store-assets/feature-graphic-1024x500.png`)**: Original artwork created for **Rempit!** (GPL-3.0, zero external purchase cost); store typography uses bundled `Roboto-Bold.ttf` / `Roboto-Medium.ttf` (Apache-2.0).
- **Stunt HUD Icons (`app/src/main/assets/data/stunt_wheelie*.png`, `stunt_superman*.png`)**: Procedurally generated vector badges for Rempit! (256×256 RGBA PNG, zero external purchase cost, GPL-3.0).
