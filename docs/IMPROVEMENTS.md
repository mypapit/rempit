# Future Improvement Avenues — Rempit!

This document outlines practical, high-impact improvements for **Rempit!** (`net.mypapit.rempit`) based on the current codebase (`app/` + `core/`), asset inventory, and live hardware profiling on Xiaomi `2201117SG` (Android 13, `arm64-v8a`, OpenGL ES 3.2).

---

## 1. Gameplay, Modes & Progression

- **Track & Scenery Presets**:
  - Expose selectable route geometry presets on `RempitTitleScreen` (`Classic Circuit`, `Highway Sprint`, `Touge Hairpins`, `Short Stunt Loop`) by parameterizing `TrackGenerator` (`trackLen`, `turnAngleZeroFactor`, `segLen`, `segWidth`).
  - Add distinct scenery environments (`Metro Highway`, `Coastal Expressway` making use of the existing `app/src/main/assets/data/sea.png` asset, `Highland Touge`, and `Neon Industrial`) with matching fog colors, barrier accents, and skybox tints in `BackgroundObjs`, `SkyBox`, and `shader.standard.fragment.txt`.
- **Stunt Combo Chains & Risk-Reward Scoring**:
  - Chain consecutive **Wheelie**, **Superman**, and **Wikang** moves executed cleanly within a short combo window (`2x`, `3x`, `4x` multiplier), banking points cleanly only when settled back onto two wheels (losing an unbanked combo on crash/barrier clip).
  - Add proximity/near-miss bonuses when carving close to chevron barriers at high lean angles without crashing.
- **Offline Ghost Rider Replay**:
  - Record compact fixed-timestep `(x, z, yaw, leanAngle, stuntType, stuntPitch)` keyframes (`~15–20 Hz`) for each personal-best run per `(seed, BikeClass)`.
  - Render the saved ghost as a translucent holographic wireframe/silhouette bike so players can race their own personal records offline.
- **Additional Offline Game Modes**:
  - **Time Attack (Fixed Seed Sprint)**: Race a curated set of fast seeds (`999939`, etc.) chasing gold/silver/bronze target times.
  - **Endless Stunt Highway**: Continuous streaming track chunks with rising traffic/obstacle density for pure high-score runs.
  - **AI Traffic & Slalom Obstacles**: Slow-moving cars, lorries, or construction cones registered in `BulletRaceWorld` to weave around and trigger Superman/near-miss bonuses.
- **Deeper Bike Class Differentiation & Unlocks**:
  - Tune distinct cornering agility, counter-steer response, wheelie pitch rate (`StuntTuning`), and braking bite per `ConfigHelper.BikeClass` (`KAPCAI_125`, `SPORT_250`, `SUPERBIKE_1000`) rather than scaling speed/acceleration alone.
  - Add toggleable paint schemes (e.g., Yellow/Black retro, Matte Carbon, Pearl White) via `uBikeLivery` in `shader.standard.fragment.txt`.

---

## 2. 3D Art, Animation & Visual Polish

- **Dedicated Underbone 3D Mesh for Kapcai 125**:
  - `MainMotorcycle` currently scales `bikeBody.obj` to `0.80x` with the `uBikeLivery` Red/Black/Yellow shader remap. Creating a dedicated underbone silhouette `.obj` (step-through spine frame, twin rear shocks, slim front cowl, skinny spoked wheels, upright rider posture) would make `Kapcai 125` unmistakably distinct from sportbikes.
- **Two-Stroke Exhaust Smoke & Spark FX (`MotorcycleFX`)**:
  - Emit thin blue-white two-stroke exhaust wisps behind `backfirePos` when accelerating hard on `KAPCAI_125`, alongside subtle metallic footpeg sparks when `leanAngle` nears max lean on tarmac.
- **Dynamic Time-of-Day & Weather Lighting**:
  - Add a **Sunset / Dusk** preset alongside `DAY` and `NIGHT` with golden directional sun highlights and warm bloom reflections.
  - Add optional **Rain / Wet Tarmac** mode using specular puddle sheen in `shader.standard.fragment.txt`, subtle rain streak particles, and slightly reduced cornering traction.
- **Trackside & Horizon Detail**:
  - Replace/augment uniform city blocks with varied highway signage (speed-limit gantries, Malaysian green highway exit signs, overhead pedestrian/MRT bridges that cast brief shadow bands across the tarmac).
  - Upgrade the blurred orbit preview in `RempitTitleScreen` with an optional live 3D bike showroom turntable synchronized to the selected `BikeClass` and livery.

---

## 3. Audio & Haptics

- **Twin-Cylinder Sound Profile for `Sport 250`**:
  - Synthesize a dedicated high-revving parallel-twin 250 cc WAV set (similar to the two-stroke `kapcai*.wav` workflow) so all three classes (`Kapcai 125`, `Sport 250`, `Superbike 1000`) have distinct acoustic identities.
- **Speed Wind Rush & Environmental Doppler (`MotorcycleSFX` + `RempitAudioEngine`)**:
  - Layer speed-scaled wind rush above `120 km/h` and subtle acoustic reflections / whoosh filters when passing streetlamps, gantries, or tunnel/barrier walls.
  - Ensure `Sound` / music ducking and speed-reactive dynamic stem intensity in `MotomanBGMusic` can be toggled independently of engine SFX in `RempitSettingsDialog`.
- **Rich API 29+ Android Haptics (`MainActivity`)**:
  - Replace legacy `Gdx.input.vibrate(ms)` calls in `MotorcycleSFX` with patterned `VibrationEffect` waveforms via `PlatformAudioHook`: subtle rumble on rev limiter/wheelie touch-down, crisp tick on downshift backfire, heavy jolt on crash, and a toggle in Settings.

---

## 4. Controls, UX & Accessibility

- **HUD Layout Customization & Sensitivity Sliders**:
  - Let players scale and reposition touch steer/throttle/stunt buttons (`MotorcycleControlButtonUIFactory`) for different phone aspect ratios and thumb reaches, plus tune accelerometer tilt deadzone/sensitivity (`ConfigHelper.getLeanDeviceRotEnd()`) for `CombinedDeviceRot` modes.
- **External Gamepad / Keyboard Controller Support**:
  - Map Android Bluetooth/USB gamepads (`Controller` analog triggers/sticks + face buttons for Wheelie/Superman) and desktop/Chromebook keyboard bindings cleanly through `IMotorcycleInputMeters`.
- **Onboarding & Telemetry Readability**:
  - Add an optional first-ride non-blocking HUD prompt explaining Tilt vs. Touch steering and `Wheelie` / `Wikang` / `Superman` triggers.
  - Add a compact arc tachometer / shift indicator bar near the speed readout in `MotomanGameScreen`, plus colorblind-safe high-contrast stunt badges and barrier markers.
- **Leaderboard Enhancements (`RempitLeaderboardDialog` & `RempitLeaderboardStore`)**:
  - Filter or tab highscores by `BikeClass` or specific Track Seed, add a **"Race This Seed"** button directly on any leaderboard row, and track lifetime rider stats (distance ridden, longest wheelie, top speed, total stunts landed).

---

## 5. Performance, Stability & Release Engineering

- **Bounded / Fast Procedural Track Generation (`TrackGenerator`)**:
  - Random seeds like `#228309` can stall up to ~68 seconds due to deep recursive backtracking on tight self-intersections. Adding a spatial-hash grid for O(1) segment intersection checks and a retry/backtrack budget cap with deterministic fallback would guarantee `< 1 s` track generation across all 9-digit seeds.
- **Post-Processing Budget Optimization (`RempitPostProcessor`)**:
  - Physical profiling on Xiaomi `2201117SG` showed `MEDIUM` hitting ~`16.6–17.1 ms` (60 Hz) while `HIGH` (`1.00x` scale, `2` blur passes) dropped to ~`29 ms` median (~34 FPS). Downsampling the bloom pyramid to `0.25x` screen resolution and reducing full-screen texture fetches in `HIGH` could unlock smooth 60 FPS even with full effects enabled.
- **Automated JVM Unit Tests & CI Pipeline**:
  - Add fast headless JUnit tests under `:core/src/test/java/` covering `StuntTuning` thresholds, `TrackGenerator` determinism/no-hang bounds, `ConfigHelper` serialization, `RempitLeaderboardStore` sorting/truncation, and `MotorcycleSFX` pitch math.
  - Add a GitHub Actions workflow running `:core:test`, `:app:assembleDebug`, and `zipalign -c -P 16` verification on every push.
- **Release Packaging & Device Matrix Sign-off**:
  - Build and test a signed `:app:bundleRelease` / R8 minified APK (validating [proguard-rules.pro](file:///k:/gitmirror/rempit/app/proguard-rules.pro) against Bullet JNI, `gdx-miniaudio`, `gdx-vfx`, and libGDX reflection classes).
  - Run full manual/harness verification on both **Android API 29** (stock `minSdk`) and **Android 16/17 (API 36/37)** physical/emulator targets to complete full-matrix store readiness alongside the verified Xiaomi Android 13 run.

---

## 6. Suggested Priority Matrix

| Priority | Improvement | Est. Effort | Player / Technical Impact |
| --- | --- | --- | --- |
| **Quick Win** | `TrackGenerator` backtrack cap + spatial hash | Low | Eliminates multi-second load hangs on unlucky seeds |
| **Quick Win** | Leaderboard filter by Bike / Seed + "Race This Seed" | Low | Replays competitive runs effortlessly |
| **Quick Win** | Two-stroke smoke wisps + HUD tach/combo indicator | Low–Med | Immediate visual & gameplay juice during stunts |
| **Quick Win** | Menu Improvement| Low | Improve menu and settings, especially the game type selector, the circuit selector and the bike selecter, make it more colourful and engaging for a youthful game |
| **Next Milestone** | Track/Scenery selector (using `sea.png` + routes) | Medium | Major visual variety and replayability |
| **Next Milestone** | `Sport 250` twin-cylinder audio + `BikeClass` handling tuning | Medium | All 3 bikes feel and sound completely distinct |
| **Next Milestone** | Bloom downsample + `HIGH` 60 FPS pass | Medium | Smooth 60 FPS visuals on mid-range GPUs |
| **Longer Term** | Dedicated Kapcai 125 underbone `.obj` model + Ghost replay | High | Flagship visual authenticity & offline competition |
| **Longer Term** | Signed `bundleRelease` + API 29 / API 37 full verification | Medium | Play Store production readiness |
