# Third-Party Notices and Asset Attribution

This file lists the external libraries, fonts and assets used in Rempit! (`net.mypapit.rempit`), with their licenses and what they add to the app package.

## Libraries

| Component | Purpose | Source | License | Package / Runtime Impact |
| --- | --- | --- | --- | --- |
| libGDX (`gdx`, `gdx-backend-android`, `gdx-freetype`, `gdx-bullet`) `1.14.2` | Cross-platform GLES 3.0 graphics, font rasterization, Bullet 3D collision sweeps | https://libgdx.com / Maven Central (`com.badlogicgames.gdx`) | Apache-2.0 | Core runtime + native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`), 16 KB ELF aligned |
| gdx-vfx (`gdx-vfx-core`, `gdx-vfx-effects`) `0.5.5` | Post-processing chain manager (`VfxManager`), bloom, Gaussian blur, motion blur, FXAA | https://github.com/crashinvaders/gdx-vfx | Apache-2.0 | Pure Java shaders/effects (~95 KB bytecode); reuses offscreen FBO passes with adjustable quality presets |
| gdx-miniaudio (`miniaudio`, `gdx-miniaudio-platform`) `0.9` | 3D spatialized listener/source audio engine, drivetrain pitch modulation, pause/resume | https://github.com/rednblackgames/gdx-miniaudio | Apache-2.0 | Native `.so` libraries: `arm64-v8a` (`6,009,072` B), `armeabi-v7a` (`4,973,460` B), `x86_64` (`5,918,512` B); all `LOAD` segments verified 16 KB aligned |
| Google Play services Nearby (`play-services-nearby`) `19.5.1` | Links two phones for multiplayer (`NearbyLink` only) | https://developers.google.com/nearby/connections/overview / Google Maven | Android Software Development Kit License (proprietary, not GPL-compatible; see `LICENSE-EXCEPTION.md`) | Client classes in the app, plus the Kotlin and AndroidX libraries they need (Apache-2.0); the service itself is part of Google Play services on the phone |

## Typography

| Asset | Purpose | Source | License | Package Impact |
| --- | --- | --- | --- | --- |
| `Roboto-Bold.ttf`, `Roboto-Medium.ttf` | Upright sans-serif Material 3 display headings, buttons, settings, and sharp HUD telemetry | Android SDK (`platforms/android-28/data/fonts/`) | Apache-2.0 | ~606 KB uncompressed in `app/src/main/assets/fonts/` |

## Game Code and Media Assets

Unless noted, every sound below was synthesized offline for Rempit! as a 22050 Hz 16-bit mono PCM WAV and is licensed under GPL-3.0.

- Upstream code and assets: Rempit! is forked from Motoman (2013, `mammalwong/motoman`) under GNU GPL-3.0 (`LICENSE`). The inherited 3D track and bike models, textures and base audio stay under GPL-3.0.
- Wikang tyre screech: `app/src/main/assets/data/tyreScreechSound.wav` (`39,734` bytes).
- Spatial and UI sounds: `airplanePassSound.wav`, `uiClickSound.wav`, `stuntCueSound.wav`.
- Engines: `kapcai*Sound.wav` (two-stroke single), `sport250*Sound.wav` (180 degree parallel twin) and `superbike*Sound.wav` (inline four), each with `Idle`, `Exhaust`, `High`, `Overrun`, `Crank` and `Backfire` files at 32000 Hz, made by `tools/audio/synth_engines.py`.
- Turbo: `turboWhineSound.wav` (compressor whine loop) and `turboBlowOffSound.wav` (blow-off valve release), made by `tools/audio/synth_turbo.py`.
- Police siren: `policeSirenSound.wav` (slow 600 to 1200 Hz wail loop), made by `tools/audio/synth_siren.py`.
- Announcer voice: `announcer_*.wav`, made by `tools/audio/synth_announcer.py` with the eSpeak NG speech synthesizer (GPL-3.0) through the `espeakng-loader` package, then given echo and compression with numpy. The synthesizer runs only at build time; the game ships the generated audio. A recorded voice can replace these files if the licensing of synthesized speech is a concern.
- Launcher icons and store graphics: `app/src/main/res/mipmap-*`, `app/src/main/res/drawable*/ic_launcher_*`, `store-assets/play-icon-512x512.png` and `store-assets/feature-graphic-1024x500.png` are original artwork for Rempit! (GPL-3.0). The store graphics use the bundled Roboto fonts (Apache-2.0).
- Stunt HUD icons: `app/src/main/assets/data/stunt_wheelie*.png` and `stunt_superman*.png` are procedurally generated 256×256 RGBA badges made for Rempit! (GPL-3.0).
