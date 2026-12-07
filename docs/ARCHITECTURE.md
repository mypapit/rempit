# Rempit! Architecture

## Module Split

- **`:core`** (`java-library`, Java 17): Platform-independent game logic, rendering pipeline, physics integration, stunt mechanics, Material 3 Stage2D UI, and audio coordination.
- **`:app`** (`com.android.application`, AGP `9.4.1`, `net.mypapit.rempit`): Android launcher (`MainActivity`), `AudioFocusRequest` lifecycle handling, assets (`app/src/main/assets/`), adaptive/monochrome icons (`app/src/main/res/`), and Configuration-Cache-safe extraction of native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`) into `app/build/generated/jniLibs`.

## Core Subsystems

### 1. Game Entry, Screens & Configuration
- `MotomanGame`: LibGDX `Game` entry point initializing settings (`ConfigHelper`), post-processing (`RempitPostProcessor`), `RempitAudioEngine`, and loading/title/race screens.
- `RempitTitleScreen` & `RempitSettingsDialog`: Material 3 dark theme (`RempitUiTheme`) built with upright `Roboto-Bold.ttf` / `Roboto-Medium.ttf`, rounded NinePatch surfaces, and spring motion (`Reduced Motion` disables UI bounce and motion blur).
- `MotomanLoadingScreen` & `MotomanGameScreen`: Asset loading, HUD (`MotorcycleUIHelper`), race loop, pause/resume/restart state synchronization (`persist`), and test harness execution.

### 2. Physics & Collision (`BulletRaceWorld`)
- `Motorcycle` owns the single canonical bike transform (`state`, `stateTmp`, `statePersist`).
- `net.mypapit.rempit.physics.BulletRaceWorld` runs collision-only `btCollisionWorld` queries (`convexSweepTest` at fixed `1/60 s` steps) against track boundary walls (`1.2 m`) and trackside streetlamps, distinguishing low-angle wall scrapes from head-on impacts and disposing native Bullet objects cleanly on track unload.

### 3. Stunt System (`StuntTuning`, `Motorcycle`, `Rider`)
- Single contextual **Stunt** HUD control + automatic stoppie detection parameterized in `StuntTuning`:
  - **Wheelie**: Stunt button held under acceleration below the high-speed threshold; smooth pitch interpolation & release recovery, drains rider strength, awards continuous/burst score.
  - **Superman**: Stunt button engaged at or above speed threshold; transitions `Rider.supermanPose` bone transforms for low-drag speed bonus and clears cleanly upon collision via `interruptStuntOnCrash`.
  - **Wikang**: Triggered automatically on sudden deceleration to rest; pitches rear wheel up briefly and plays `tyreScreechSound.wav` once per event.

### 4. Rendering & GLES 3.0 Post-Processing (`RempitPostProcessor`)
- Requires OpenGL ES 3.0 (`cfg.useGL30 = true`).
- `app/src/main/assets/data/shader.standard.vertex.txt` & `shader.standard.fragment.txt` compile as `#version 300 es` with 2-target MRT (`outColor` + `outEmissive`).
- `net.mypapit.rempit.vfx.RempitPostProcessor` manages an offscreen MRT + `GL_DEPTH_COMPONENT24` framebuffer, `VfxManager`, selective emissive glow/bloom, speed-scaled motion blur (`resetTemporalHistory()` on cuts/pause/restart), and FXAA. Stage2D HUD draws afterward so controls and telemetry remain sharp.

### 5. Spatial Audio (`RempitAudioEngine`, `PlatformAudioHook`)
- `PlatformAudioHook` decouples `:core` from Android `AssetManager` and `AudioManager`.
- `MainActivity` initializes `MiniAudio.setupAndroid(getAssets())` and registers `AudioFocusRequest` (`USAGE_GAME`, `CONTENT_TYPE_SONIFICATION`) with focus gain/duck/loss callbacks.
- `RempitAudioEngine` anchors the 3D listener to `MotomanCamera`, drives 6-gear `MotorcycleSFX` engine pitch (`0.5`–`2.0`), spatializes world SFX (chassis, exhaust, stunts, passing `BackgroundObjs` airplane), and keeps BGM (`MotomanBGMusic`) and UI feedback non-spatial.

### 6. Native Libraries (`CopyAndroidNativesTask`)
- `app/build.gradle.kts` resolves libGDX, FreeType, Bullet, and `gdx-miniaudio` native JARs into `natives` and extracts `.so` binaries via `CopyAndroidNativesTask` (`@InputFiles`, `@OutputDirectory`, injected `FileSystemOperations` and `ArchiveOperations`) wired via `variant.sources.jniLibs?.addGeneratedSourceDirectory(...)` for full Gradle 9.6.0 Configuration Cache compatibility.
