# Rempit!

**Rempit!** (`net.mypapit.rempit`) is an offline Android superbike street-racing and stunt game built with Java, libGDX, OpenGL ES 3.0+, Bullet Physics, gdx-vfx, and gdx-miniaudio. It is a modernized Android fork of the 2013 open-source game [Motoman](https://github.com/mammalwong/motoman) under GNU GPL-3.0.

## Features

- **Daytime & Nighttime Rides**: Race procedural tracks (`TrackGenerator`) under bright daytime sky or nighttime lighting with stars, lit skyline windows, retro-reflective chevron barriers, and a bike headlight spotlight cone.
- **Three Playable Superbike Stunts**:
  - **Wheelie**: Engage the Stunt button while accelerating below the speed threshold to lift the front wheel, score points, and manage rider strength.
  - **Superman**: Engage the Stunt button at or above the high-speed threshold to extend into a low-drag Superman pose for high-speed bonus points; crashing interrupts the pose safely.
  - **Wikang (Stoppie)**: Hard braking from speed automatically pitches the bike forward onto the front wheel until coming to rest with a single tyre screech event.
- **Bullet 3D Swept Collisions**: `BulletRaceWorld` checks swept motion (`1/60 s` fixed step) against solid `1.2 m` barriers and trackside streetlamps, distinguishing glancing wall slides from head-on crashes.
- **OpenGL ES 3.0+ Graphics & Post-Processing**: `#version 300 es` MRT shaders (`outColor` + `outEmissive`), `gdx-vfx` selective glow/bloom, speed-scaled motion blur, FXAA, crisp post-VFX HUD, and configurable quality presets (`LOW` / `MEDIUM` / `HIGH`) plus **Reduced Motion**.
- **Material 3 Dark UI**: Upright `Roboto` typography (`Roboto-Bold`, `Roboto-Medium`), rounded containers, spring-animated feedback, title screen, settings dialog, and pause/restart flow.
- **3D Spatialized Audio**: `gdx-miniaudio` listener anchored to the gameplay camera, 6-gear speed-linked engine pitch, world-positioned spatial bike/scenery/collision SFX, and Android `AudioFocusRequest` pause/duck/resume integration.
- **Play-Ready Artwork**: Adaptive + Material You monochrome launcher icons and Google Play store graphics in `store-assets/`.

## Screenshots

All gameplay shots were captured on a real Android phone (Xiaomi, landscape 1920x1080) from the built-in verification harnesses.

| | |
|---|---|
| ![Title screen with the RIDE! button and the Race Setup panel](docs/screenshots/01_title.png) | ![Kapcai 125 doing a Superman stunt at 108 km/h with the combo banner](docs/screenshots/02_kapcai_superman.png) |
| **Title screen.** Neon arcade menu with the Race Setup panel: mode, circuit, bike and track code. | **Kapcai 125 Superman.** The rider lifts off the seat at top speed; the combo banner, marks multiplier and large speedometer read 108 km/h. |
| ![Kapcai 125 lifting its front wheel in a wheelie](docs/screenshots/03_kapcai_wheelie.png) | ![Superbike 1000 braking hard into a Wikang stoppie at 119 km/h](docs/screenshots/04_superbike_wikang.png) |
| **Kapcai 125 wheelie.** Stunt button below the Superman speed lifts the front wheel and starts a combo. | **Superbike 1000 Wikang.** Hard braking from speed pitches the bike onto its front wheel. |
| ![Sport 250 on a daytime ride at 135 km/h](docs/screenshots/05_day.png) | ![Sport 250 on a night ride with the headlight cone at 175 km/h](docs/screenshots/06_night.png) |
| **Day ride.** Sport 250 on the circuit with the minimap, floating steering stick and stunt button. | **Night ride.** Dark sky, lit chevron barriers and the bike headlight cone. |

The Kapcai Superman shot (`docs/screenshots/02_kapcai_superman.png`) will be replaced in place once the Superman pose is refined, so its path stays the same.

## Store Assets

Google Play listing graphics live in `store-assets/`:

| Asset | File | Size |
|---|---|---|
| ![Rempit! Google Play icon](store-assets/play-icon-512x512.png) | `store-assets/play-icon-512x512.png` | 512x512 app icon for the Play listing |
| ![Rempit! Google Play feature graphic](store-assets/feature-graphic-1024x500.png) | `store-assets/feature-graphic-1024x500.png` | 1024x500 feature graphic shown at the top of the listing |

The six screenshots above double as the Play Store phone screenshots. Google Play's rule for promotion eligibility is: at least 4 screenshots, with at least 3 in 16:9 or 9:16 and at least 1080 px. All six are 16:9 at 1920x1080, so the set qualifies.

## Requirements & Build

- **Android Studio**: Android Studio 2026.2+ (bundled JBR) or standalone JDK 17–25
- **Build Toolchain**: Gradle `9.6.0` wrapper (`gradle/wrapper/`), Android Gradle Plugin `9.4.1`
- **Android SDK**: `compileSdk = 37`, `targetSdk = 37`, `minSdk = 29`, Build Tools `37.0.0`
- **ABIs**: `arm64-v8a`, `armeabi-v7a`, `x86_64` (`useLegacyPackaging = false`, 16 KB ELF page-size aligned)

Ensure `local.properties` points to your local Android SDK (`sdk.dir=...`), then open `k:\gitmirror\rempit` in **Android Studio** or build from the command line:

```powershell
# Clean debug APK build (Configuration Cache enabled)
.\gradlew.bat clean :app:assembleDebug

# Install onto a connected Android device or emulator
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

## Project Layout

```text
rempit/
├── app/                     # Android application module (AGP 9.4.1)
│   ├── src/main/
│   │   ├── assets/          # 3D models, textures, #version 300 es shaders, WAV audio, Roboto TTFs
│   │   ├── java/            # MainActivity + Android AudioFocus / MiniAudio hook
│   │   ├── res/             # Adaptive & monochrome launcher icons, strings, cutout theme
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts     # Configuration-Cache-safe native extraction & packaging
│   └── proguard-rules.pro   # R8 keep rules for libGDX / Bullet / gdx-vfx / miniaudio
├── core/                    # Pure Java libGDX game engine module
│   ├── src/main/java/net/mypapit/rempit/
│   └── build.gradle.kts
├── docs/
│   ├── screenshots/         # Play Store and README screenshots (1920x1080)
│   ├── ARCHITECTURE.md      # Engine subsystems & native packaging notes
│   ├── IMPROVEMENTS.md      # Prioritized avenues for gameplay, art, audio & performance
│   └── VERIFICATION.md      # 16 KB alignment & ADB deterministic test harnesses
├── store-assets/            # Google Play 512x512 icon & 1024x500 feature graphic
├── gradle/                  # Version catalog (libs.versions.toml) & Gradle 9.6.0 wrapper
├── LICENSE                  # GNU General Public License v3.0
└── THIRD-PARTY-NOTICES.md   # Library, typography & asset attribution
```

## License

Licensed under the **GNU General Public License v3.0** (`LICENSE`). See [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) for bundled Apache-2.0 libraries, fonts, and project assets.
