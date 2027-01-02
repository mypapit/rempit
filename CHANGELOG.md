# Rempit! changelog

## Unreleased

### Racing again

- Added Race Again to the results dialog. It saves the run and restarts the same track at once, with the new personal best and ghost to beat.
- Time Attack keeps your personal best even when you skip saving the highscore. Before, only the ghost was kept.
- "New track every race" now picks a random code. It used to repeat the same sequence of tracks each time the game was started.

### Outlaw

- Added Easy, Normal and Hard rivals, chosen with the Rivals button in Race Setup. Normal is the default. Easy rides as the rivals did before.
- Jebat and Kilat now press a fast rider on Normal and Hard.
- Each level has its own highscores. Results saved before this version are listed under Outlaw Easy.

## 1.0.6 (version code 6) — 24 December 2026

### Multiplayer

- Added a Multiplayer screen that links two nearby phones with Google Nearby Connections. One rider hosts, the other joins, and both confirm a matching code.
- Added a race lobby with circuit, scenery, track, time of day and bike choices, Ready buttons and the measured delay between the phones.
- Added the two-player race: the host's track is sent to the other phone, both start on one countdown, and each sees the other's bike with a name tag, a minimap dot, the position and the gap in seconds. Afterwards both see the times and can go back to the lobby for another race.
- Made the Outlaw police siren louder again, back at its first level.
- The other bike has its own engine sound with Doppler shift, and its rider is thrown off in a crash.
- Bikes that touch in a two-player race push each other gently aside and lose a little speed. Contact alone never causes a crash.
- Both phones show the clothes each rider picked. When the two shirts look alike, the guest rides in a red shirt, or a white one if the host wears red or orange.
- If one rider leaves or the connection is lost, the other can finish the race alone. The game says which of the two happened, and a lost connection no longer counts as a win.
- The app now asks for nearby device permissions, or location on Android 12 and older, the first time you host or join.

### Menus

- Enlarged menu text on phones. Sizes now follow the screen instead of a fixed pixel count, so 1080p and 1440p phones no longer shrink the labels. The smallest menu text is 12 units on a 360-unit-high screen, up from about 6 on a 1080p phone.
- Rebuilt the title, Settings, Controls, Calibrate Tilt, Track Code, Save Highscore and Pause layouts with touch targets at least 40 units wide and 44 high.
- Settings and Controls use two columns. Day/Night Ride moved into Race Setup, and the title tagline was removed to make room.
- Highscores filters use `<` `>` selectors. The list scrolls and shows all saved results instead of the first eight.
- Menus use sharper fonts at high resolutions.

### Rider clothes

- Added a Clothes screen to Race Setup. The rider's shirt, trousers, helmet, and gloves and boots each come in ten colours. The rider and the chosen bike turn beside the choices, every tap is saved, and Original brings back the white shirt and black trousers.
- Outlaw rivals keep their own clothes.
- Added a `playtest` build, a release build with a public dummy key, for phones that refuse debug APKs.

### Riding display and controls

- Grouped speed, units, gear, revs and rider strength in a compact neon dash. Added a low-strength warning and separated the minimap, turn cue, stunt messages and pause target.
- Stunt Show highlights marks, the bike’s scoring factor, pending marks, combo multiplier and time left to chain. Time Attack prioritises elapsed time and personal best, with a brief crash penalty notice.
- Added a Controls page to title and pause settings. Standard and Mirrored presets swap the steering and pedal sides. A single 80–120% size slider includes a preview and layout reset. The dash stays put.
- Added one-tap tilt centring for all three tilt schemes, a stability check, a live left/right preview, an adjustable dead zone and full-lean angle, and Apply, Cancel and Reset. Devices without an accelerometer can switch to Floating Stick.
- Kept the default Floating Stick axes and 1–10 sensitivity. Steering-only mode ignores vertical drag. Separate Gas and Brake buttons work in both configurations.
- Added visible press states, Stunt readiness and activity labels, optional vibration and contextual first-ride hints. Tap a hint to dismiss it or replay hints from Controls. Reduced Motion suppresses combo pulses and shift flashes.
- Preserved the seven steering schemes and existing preferences. A scheme change applies on the next ride. Layout and calibration changes apply on resume.
- Fixed unintended steering and braking on first touch near the edge of the stick area. Releasing a second finger leaves the original action intact. Pausing, restarting and resizing clear touch focus and held actions. Braking retains priority over throttle.
- Shared a filtered tilt sample between steering, camera and HUD. Cached formatted gauge values and removed per-frame clock string formatting.

### Outlaw

- Added Outlaw, a four-bike sprint against POLIS, Jebat and Kilat. It has its own highscore list.
- Fixed rivals stuttering on screens above 60 Hz. They are now drawn at the same instant as the player's bike.
- Fixed uneven bike and camera movement above 60 Hz in every mode.
- Rivals keep riding when you finish and roll to a stop beyond the line. They used to freeze in place.
- Rivals move over when you share their lane, instead of riding through you.
- Added rival dots to the minimap, larger rival name tags and a finishing position message.
- Stunt messages no longer show marks in Outlaw, where they do not count.
- Rivals now have engine sounds: a Sport 250 for POLIS, an inline four for Jebat and a two-stroke for Kilat. POLIS also has a soft siren from `tools/audio/synth_siren.py`.
- Rival engines and the siren shift in pitch as riders approach and pull away (Doppler effect).
- The police lights now strobe red and blue, with a halo and coloured light on the road that are strongest at night. Reduced Motion keeps them steady.

### Motorcycles and stunts

- Detailed the motorcycle bodies, sport wheels and rider in Blender. Added reproducible scripts and rendered previews for all three bikes in the enlarged selector.
- Added selector descriptions and stats for speed, acceleration, scoring, turn-in and wheelie recovery. Speed and acceleration follow the selected unit system.
- Gave the Kapcai 125 quicker turn-in and recovery, kept the Sport 250 balanced and softened Superbike 1000 steering at speed. Each profile controls wheelie lift, recovery and steering at full pitch.
- Increased Kapcai exhaust smoke with a lower particle rate on Low quality.
- Made ground contact symmetric at maximum lean. Wheelies earning less than one mark no longer add fractional credit or refresh a combo.
- Preserved braking rates, speed limits, scoring multipliers, track codes, personal bests and ghost format.

### Engine sounds

- Rebuilt the Kapcai 125, Sport 250 and Superbike 1000 engines with exhaust resonance and overdrive. They play about 9 dB louder at the chase camera and carry more of the 500 Hz to 4 kHz range that phone speakers reproduce.
- Engines now react to the throttle: a separate high-rev loop takes over near redline, upshifts cut and crack, and lifting off drops to a burble with pops.
- Each bike has its own backfire. All loops come from `tools/audio/synth_engines.py`.

### Circuits, scenery and lighting

- Added City Circuit with city blocks, gentle bends and Flyover KL as its automatic scenery.
- Shortened Stunt Show routes to roughly one quarter of the full distance, rounded to road segments. Time Attack and deterministic verification routes retain their original lengths.
- Resurfaced Flyover KL with smoother asphalt and reflectors. Billboards cycle through Nasi Lemak, Teh Tarik Turbo, Roti Canai 4X4 and Kaya Pay Later.
- Added cool streetlight halos in Flyover KL, warm lamps in Bandar Lama and illuminated windows in both cities and along the Pesisir waterfront.
- Added a warmer Pesisir sky, sun glow, rays and view-dependent lens flare during daytime rides.
- Fixed black skies when bloom is disabled by using a compatible texture filter on generated sky faces.

### Verification and tooling

- Added regression tests for bike response, wheelies, scoring, track generation, scenery, tilt calibration, layout bounds and touch input.
- Updated Android collision checks to use the selected bike’s speed and stunt checks to account for its wheelie recovery rate.
- Added [bike measurements](docs/BIKE_HANDLING_PLAN.md), the [HUD design and test plan](docs/HUD_CONTROLS_PLAN.md), and [asset regeneration and verification instructions](docs/VERIFICATION.md).
