# Rempit! Architecture

## Module Split

- `:core` (`java-library`, Java 17): platform-independent game logic, rendering pipeline, physics integration, stunt mechanics, Material 3 Stage2D UI and audio coordination.
- `:app` (`com.android.application`, AGP `9.4.1`, `net.mypapit.rempit`): the Android launcher (`MainActivity`), `AudioFocusRequest` lifecycle handling, assets (`app/src/main/assets/`), adaptive and monochrome icons (`app/src/main/res/`), and Configuration-Cache-safe extraction of native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`) into `app/build/generated/jniLibs`.

## Core Subsystems

### 1. Game Entry, Screens and Configuration
- `MotomanGame`: the libGDX `Game` entry point. It loads settings (`ConfigHelper`), sets up post-processing (`RempitPostProcessor`) and `RempitAudioEngine`, and switches between the loading, title and race screens.
- `RempitTitleScreen` and `RempitSettingsDialog`: Material 3 dark theme (`RempitUiTheme`) using `Roboto-Bold.ttf` and `Roboto-Medium.ttf`, rounded NinePatch surfaces and spring motion. Reduced Motion turns off the UI bounce and motion blur. Menus are laid out in units on a 640 x 360 canvas inside the safe area: call `RempitUiTheme.resizeMenus` on resize, then `size` or `fit` for text. Calling `setFontScale` directly on a menu label gives a fixed pixel size that shrinks on high-resolution phones. The riding HUD keeps its own fonts and `hudButtonStyle`.
- `MotomanLoadingScreen` and `MotomanGameScreen`: asset loading, the HUD (`MotorcycleUIHelper`), the race loop, pause/resume/restart state (`persist`) and test harness execution.
- `SpeedUnits` converts the speedometer between metric (km/h, the default) and imperial (mph).

### 2. Physics and Collision (`BulletRaceWorld`)
- `Motorcycle` owns the single bike transform (`state`, `stateTmp`, `statePersist`).
- `net.mypapit.rempit.physics.BulletRaceWorld` runs collision-only `btCollisionWorld` queries (`convexSweepTest` at fixed `1/60 s` steps) against the `1.2 m` track boundary walls and trackside streetlamps. It tells low-angle wall scrapes from head-on impacts and disposes its native Bullet objects when a track unloads.

### 3. Stunt System (`StuntTuning`, `Motorcycle`, `Rider`)
- One contextual Stunt button on the HUD, plus automatic stoppie detection. The thresholds live in `StuntTuning`:
  - Wheelie: Stunt held while accelerating below the high-speed threshold. Pitch is interpolated in and out, the wheelie drains rider strength, and it scores continuous and burst points.
  - Superman: Stunt engaged at or above the speed threshold. `Rider` moves its bones into the Superman pose for a speed bonus, and `interruptStuntOnCrash` clears the pose on a collision.
  - Wikang: triggered automatically by hard braking to a stop. The bike pitches onto its front wheel and `tyreScreechSound.wav` plays once per event.
- `Announcer` plays a random voice line when a stunt starts and when a combo builds, never repeating the previous variation.

### 4. Rendering and GLES 3.0 Post-Processing (`RempitPostProcessor`)
- Requires OpenGL ES 3.0 (`cfg.useGL30 = true`).
- `app/src/main/assets/data/shader.standard.vertex.txt` and `shader.standard.fragment.txt` compile as `#version 300 es` with two render targets (`outColor` and `outEmissive`).
- `net.mypapit.rempit.vfx.RempitPostProcessor` manages an offscreen MRT framebuffer with `GL_DEPTH_COMPONENT24`, the `VfxManager`, selective emissive glow and bloom, speed-scaled motion blur (`resetTemporalHistory()` on cuts, pause and restart) and FXAA. The Stage2D HUD draws afterwards, so controls and telemetry stay sharp.

- `RiderOutfit` holds the colour of each garment and packs into 16 bits. The outfit belongs to a `Rider` (`rider.outfit`), so riders in one frame can differ. `Rider` sets the `uOutfit` uniforms just before its mesh and clears them after. The fragment shader finds the garments from the flat colours of `rider.png`, and tells the helmet from the gloves by the head bone, so a new rider texture must keep those colours. The player's choice is `ConfigHelper.getRiderOutfit()`. `RiderClothesDialog` edits it, with `RiderPreview` drawing the real models into a texture.

### 5. Spatial Audio (`RempitAudioEngine`, `PlatformAudioHook`)
- `PlatformAudioHook` keeps `:core` independent of Android's `AssetManager` and `AudioManager`.
- `MainActivity` calls `MiniAudio.setupAndroid(getAssets())` and registers an `AudioFocusRequest` (`USAGE_GAME`, `CONTENT_TYPE_SONIFICATION`) with focus gain, duck and loss callbacks.
- `RempitAudioEngine` anchors the 3D listener to `MotomanCamera` and drives the 6-gear `MotorcycleSFX` engine pitch (`0.5` to `2.0`). It places world sounds (chassis, exhaust, stunts, the passing `BackgroundObjs` airplane) in 3D space, while the music (`MotomanBGMusic`) and UI sounds stay non-spatial.

### 6. Native Libraries (`CopyAndroidNativesTask`)
- `app/build.gradle.kts` resolves the libGDX, FreeType, Bullet and `gdx-miniaudio` native JARs into a `natives` configuration. `CopyAndroidNativesTask` (`@InputFiles`, `@OutputDirectory`, injected `FileSystemOperations` and `ArchiveOperations`) extracts the `.so` binaries, and `variant.sources.jniLibs?.addGeneratedSourceDirectory(...)` wires them into the build so it stays compatible with the Gradle 9.6.0 Configuration Cache.

### 7. Multiplayer link (`net.mypapit.rempit.net`, `NearbyLink`)
- `RaceLink` hides the radio from `:core`. `NearbyLink` in `:app` is the only class that uses Google's library, with the `P2P_POINT_TO_POINT` strategy and `BYTES` payloads. Its callbacks return to the game thread through `Gdx.app.postRunnable`.
- `Wire` packs and checks every message. `ClockSync` matches the two phones' clocks from ping and pong times and reports the one-way delay. `RaceLobby` runs pairing and the lobby, and is updated from `MotomanGame.render`.
- `RempitMultiplayerDialog` redraws when `RaceLobby.revision()` changes. The tests use `FakeLink`, which joins two lobbies in one process.
- `RaceSession` is one race: it sends the track geometry, starts both phones on the host's clock, sends the own bike's state 20 times a second and compares the finish times. It outlives the connection, so a rider can finish alone.
- `RivalMotion` turns delayed states into the rival's place now. It moves the last state along the road (`RaceCourse`) for up to 0.45 s, then eases to a stop, and spreads corrections over about 0.15 s. `RivalBike` draws the result with the rider's own bike model and poses. A crashed bike slides at the speed measured between its last two states; the thrown rider is simulated locally, so the two phones show slightly different falls.
- `RivalVoice` is the engine of one other bike. Outlaw's `RivalSFX` uses three of them, a two-player race one.
- `BikeContact` is the push between touching bikes. Each phone pushes only its own bike, never towards a rail it is already close to. The push weakens when the last message is older than 0.15 s and ends at 0.35 s. `Motorcycle.setPush` applies it outside the bike's velocity, so it cannot tip the bike over.
- In `MotomanGameScreen` the field `duel` is set for a two-player race. The race cannot be paused, so `menuOpen()` is not the same as `!gameUpdating`.
- The rider message carries each rider's `RiderOutfit`. When a race opens, both phones apply `RiderOutfit.apartFrom` to the guest, so they agree without another message. `RaceSession.outfit()` and `peerOutfit()` are what the race shows.
- Raise `Wire.PROTOCOL` whenever a message, a shared enum or bike handling changes.
- The design is in `docs/superpowers/specs/2026-12-23-nearby-multiplayer-design.md`.

### 8. Scenery rendering

Each `Track` owns a `TrackProps` clock and a lazily built `SceneryLayout`. The layout uses the existing track seed and segment geometry, never the track generator's random stream. Placement tests cover the width at both ends of every road segment, the five extra segments at each end and multiple points along each viaduct. No prop is registered with Bullet.

The race and orbit passes submit visible world anchors separately from track portals and the lamp quota. `SceneryQuality` controls density, roadside range, animation amplitude, night brightness and contact opacity. The orbit pass caps the range at 400 units for roadside props and 1,000 for landmarks. The painted horizon rings surround the world-space geometry and follow the camera horizontally.

The shared, non-indexed batches contain eight copies per mesh. The vertex shader reads one transform and one parameter vector per copy. Complementary pixel masks crossfade near 160 and 400 units. The last 16% of each visibility range fades to the background. The district atlas stores emissive intensity in alpha, except for the contact shadow tile, where alpha controls opacity. The shader writes both scene colour and attenuated bloom.
