# Rempit! Improvement Ideas

This is a list of ideas for future work on Rempit! (`net.mypapit.rempit`). Each open entry names the classes or assets it would touch. The first section records earlier proposals that have shipped.

## Done

- The [riding HUD](HUD_CONTROLS_PLAN.md) adapts to Stunt Show and Time Attack. Controls include Standard and Mirrored layouts, one size slider, steering-only stick input, tilt calibration, vibration and replayable first-ride hints.
- Each motorcycle has its own [steering and wheelie response](BIKE_HANDLING_PLAN.md). The selector displays relative turn-in and recovery time.
- Circuit presets: Classic Circuit, Highway Sprint, Touge Hairpins, Stunt Strip, GP Circuit and City Circuit, chosen on the title screen.
- Track generation: any track code now loads in under a second; seeds that used to stall for about a minute no longer do.
- Stunt combos: stunts chained within 2.5 s build a multiplier, and crashing with an open combo loses it.
- Time Attack: a timed mode with a 3 s crash penalty and a personal best per track code.
- Race Again: one tap on the results dialog saves the run and restarts the same track.
- Outlaw levels: Easy, Normal and Hard rivals with separate highscores (`OutlawRace`).
- Ghost replay: in Time Attack, a translucent bike replays your best run on the same circuit, bike and track code.
- Kapcai 125 model: a dedicated step-through underbone model with its own livery, exhaust smoke and right-side backfire.
- Engine sounds: throttle-dependent low, high-rev and overrun loops for every bike (`tools/audio/synth_engines.py`), plus turbo whine and blow-off on the Sport 250 and Superbike 1000.
- Rev bar: a gear and rev indicator next to the speed readout.
- Highscores: each row has a RACE button that loads the same track, circuit, mode and bike.
- Floating Stick: a thumb stick that appears where you touch, now the default steering, with sensitivity from 1 to 10.
- Speedometer: a larger speed readout with a metric (default) or imperial setting.
- Announcer: synthesized voice callouts for each stunt and for combos, with four variations per line.
- Scenery selector (phase 1): a SCENERY row in Race Setup with Auto (follows the circuit), Bandar Lama (original look), Jambatan Pesisir (coastal golden hour, uses `sea.png` as the ground) and Flyover KL (hazy city). Each theme swaps the sky faces, hills ring, skyline ring, ground texture, barrier pattern (red and white kerb blocks for Pesisir, black and white chevrons with a cyan reflector line for Flyover KL) and fog. Textures come from `tools/scenery/gen_scenery.py`. Phase 2 adds trackside props from `tools/scenery/gen_props.py`, instanced like the street lamps: coconut palms and fishing boats for Pesisir, an elevated flyover deck and neon signboards (glowing at night, shader mode 6) for Flyover KL. Scenery is cosmetic: ghosts and leaderboards ignore it.
- Unit tests and CI: JVM tests under `core/src/test/java/`, and a GitHub Actions workflow that runs them, builds the debug APK and checks 16 KB alignment on every push.

## 1. Gameplay and Modes

- Scenery props, next steps: close the gaps between flyover deck spans on tight curves, add more signboard texts, and props for the phase 3 themes (oil palms, kampung houses).
- Scenery phase 3: more themes, such as Ladang Sawit (oil palm estate), Kampung (padi fields at dusk) and Tanah Tinggi (misty highland tea terraces for Touge).
- Near-miss bonus: award points for riding close to the chevron barriers at high lean without crashing.
- Endless Stunt Highway: a mode that streams track chunks continuously, with traffic and obstacles getting denser over time.
- Traffic and obstacles: slow cars, lorries or cones registered in `BulletRaceWorld` that the rider weaves around, with a bonus for doing it during a Superman.
- Paint schemes: let players pick a livery (for example yellow and black retro, matte carbon or pearl white) through the existing `uBikeLivery` shader uniform.

## 2. Art, Animation and Visual Polish

- Footpeg sparks: emit small sparks from `MotorcycleFX` when `leanAngle` nears maximum lean.
- Time of day and weather: add a sunset preset beside Day and Night, with golden sun highlights and warm bloom, and a wet-tarmac mode with specular puddle sheen, light rain streaks and slightly less cornering grip.
- Trackside detail: break up the uniform city blocks with highway signage, such as speed-limit gantries, green Malaysian exit signs and overhead pedestrian or MRT bridges that cast shadow bands across the road.
- Title screen showroom: replace the blurred orbit preview in `RempitTitleScreen` with an optional 3D turntable of the selected bike and livery.

## 3. Audio and Haptics

- Wind and reflections: layer speed-scaled wind noise above `120 km/h`, and add short whoosh reflections when passing streetlamps, gantries or barrier walls (`MotorcycleSFX`, `RempitAudioEngine`).
- Separate volume controls: let music (`MotomanBGMusic`) and engine sounds be adjusted independently in `RempitSettingsDialog`.
- Haptics: extend the existing vibration toggle and short pulses with `VibrationEffect` waveforms (API 29+) through `PlatformAudioHook`: a light rumble on the rev limiter and wheelie touchdown, a tick on downshift backfire and a heavy jolt on a crash.

## 4. Controls, UX and Accessibility

- Game controllers: map Bluetooth and USB gamepads (analog triggers and sticks, face buttons for the stunts) and keyboards on Chromebooks through `IMotorcycleInputMeters`.
- Accessibility: colorblind-safe, high-contrast stunt badges and barrier markers.
- Rider stats: track lifetime totals in `RempitLeaderboardStore`, such as distance ridden, longest wheelie, top speed and stunts landed.

## 5. Performance and Release

- Post-processing cost: on a mid-range phone (Android 13, `arm64-v8a`, OpenGL ES 3.2), the `MEDIUM` preset held about 16.6 to 17.1 ms per frame (60 Hz), while `HIGH` (`1.00x` scale, `2` blur passes) dropped to about 29 ms median (about 34 FPS). Downsampling the bloom pyramid to `0.25x` screen resolution and cutting full-screen texture fetches in `RempitPostProcessor` could bring `HIGH` to 60 FPS.
- Release build: build and test a signed, R8-minified `:app:bundleRelease`, checking that [proguard-rules.pro](../app/proguard-rules.pro) keeps everything Bullet JNI, `gdx-miniaudio`, `gdx-vfx` and libGDX reflection need.
- Device coverage: run the harnesses and the manual checklist in [VERIFICATION.md](VERIFICATION.md) on Android 10 (API 29, the minimum) and on Android 16 or 17 (API 36/37), on real devices or emulators.

## 6. Suggested Order

| Priority | Idea | Effort |
| --- | --- | --- |
| Next | Scenery phase 3: Ladang Sawit, Kampung, Tanah Tinggi | Medium |
| Done | Per-bike handling tuning | Medium |
| Next | Bloom downsampling so `HIGH` runs at 60 FPS | Medium |
| Later | Signed release build and API 29 / API 37 verification | Medium |
