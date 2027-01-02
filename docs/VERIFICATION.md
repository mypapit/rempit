# Rempit! Build and Verification Guide

Commands are shown for macOS and Linux. On Windows, use `gradlew.bat` instead of `./gradlew`. `$ANDROID_HOME` is the path to your Android SDK.

## 1. Configuration Cache Build

Check that the Configuration Cache is stored and then reused (with Android Studio's JBR or JDK 17 to 25):

```sh
./gradlew clean :app:assembleDebug --configuration-cache
./gradlew :app:assembleDebug --configuration-cache
```

The first build should print `Configuration cache entry stored.` and the second `Reusing configuration cache.`, with no warnings or errors.

## 2. 16 KB ELF Page-Size Alignment

Universal APKs compress the native libraries for all three ABIs. Android extracts the selected ABI at install time. Check APK alignment with

```sh
$ANDROID_HOME/build-tools/37.0.0/zipalign -c -P 16 -v 4 app/build/outputs/apk/debug/app-debug.apk
```

Expect `Verification successful`. Compressed entries do not require ZIP page alignment. Separately check that every ELF LOAD segment has alignment of at least 0x4000 using `readelf -lW` on the extracted libraries.

## 3. ADB Test Harnesses

Install the debug APK on an Android device connected over ADB (`adb install -r app/build/outputs/apk/debug/app-debug.apk`). Then start one of the built-in verification modes and read the result from logcat (`adb logcat -d -s REMPIT_BASELINE REMPIT_BULLET REMPIT_STUNT REMPIT_VISUAL REMPIT_AUDIO`):

| Verification Mode | Launch Command | Expected Logcat Signal |
| --- | --- | --- |
| Baseline gameplay and timing | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez baseline_run true` | `REMPIT_BASELINE:` `recovered=true paused_resumed=true restarted=true` plus median/p95 frame times |
| Bullet collisions | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez bullet_verify true` | `REMPIT_BULLET:` all 5 collision/dispose checks `true` |
| Stunt mechanics | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez stunt_verify true` | `REMPIT_STUNT:` all 12 wheelie/superman/wikang/HUD checks `true` |
| Material 3 UI and day/night VFX | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez visual_verify true` | `REMPIT_VISUAL:` all 6 visual/settings/pause checks `true` |
| 3D audio and focus lifecycle | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez audio_verify true` | `REMPIT_AUDIO:` all 7 spatial/pitch/focus/dispose checks `true` |

Harness runs never record or show a ghost.

Run both collision and stunt checks for each of `KAPCAI_125`, `SPORT_250` and `SUPERBIKE_1000`. For example, use the following commands for the Kapcai. Wait for the summary before starting another run. The `-S` flag restarts the activity so it reads the new extras.

```sh
adb shell am start -S -n net.mypapit.rempit/.MainActivity --ez stunt_verify true --es bike_class KAPCAI_125
adb logcat --pid="$(adb shell pidof net.mypapit.rempit)" -s REMPIT_STUNT REMPIT_STUNT_DETAIL
```

Repeat with `bullet_verify` and the `REMPIT_BULLET` and `REMPIT_BULLET_DETAIL` tags. Compare the reported bike, recovery and determinism results with the [handling measurements](BIKE_HANDLING_PLAN.md).

## 4. Physical Device Checklist

Emulators for API 36/37 do not boot on every host, so check these items on a real Android device:

1. System and launcher: the app installs on current stable Android, the adaptive launcher icon masks correctly, and the Android 13+ themed monochrome icon tints correctly on light and dark wallpapers.
2. Controls and cutouts: steering and the Stunt button work together with multi-touch, back navigation works across Title, Settings, Pause and Race, and the HUD clears display cutouts.
3. Graphics and sustained performance: compare the `LOW`, `MEDIUM` and `HIGH` presets in both day and night; watch median and p95 frame time, heat and memory over a long session.
4. Audio and interruptions: passing airplane and scenery sounds pan left and right on headphones, engine pitch follows the revs, and audio focus is lost, ducked and regained correctly when the app is backgrounded, the screen locks or a call comes in.

## 5. Feature Checks

Run the unit tests first; no device is needed: `./gradlew :core:test` (track generation bounds, combo scoring, leaderboard migration, track codes, announcer).

Then, on a device with the debug APK installed:

1. Title menu: REMPIT! logo, RIDE! button and the Race Setup panel. Cycle Mode, Circuit and Bike with `<` `>`; the blurred backdrop track changes with the circuit. Text must not clip on 20:9 screens or around the camera cutout. Open Settings, Controls, Highscores, Track Code and Pause, and check that text is readable at arm's length. Drag the Highscores list to scroll it.
2. Track code: CHANGE opens the code screen. Type `228309`, LOCK IN and ride. The race must load in under 1 s.
3. Circuits: ride Classic Circuit, Highway Sprint, Touge Hairpins, Stunt Strip, GP Circuit and City Circuit once each. City Circuit should have straight city blocks, gentle bends and Flyover KL scenery on Auto. GP Circuit should feel like a race track: a main straight, then 90 degree corners, hairpins and chicanes joined by straights. Barriers, lamps and the minimap must match each layout.
4. Combo: chain a Wheelie then a Superman within 2.5 s and confirm `x2 COMBO`; crash with an open combo and confirm `BAIL! -N`.
5. Rev bar: the gear number climbs from 1 to 6, and the segments fill and flash at the shift point.
6. Time Attack: the clock is prominent above `TIME ATTACK` or the saved best, a crash adds 3 s, the finish shows the big time, and a second run on the same code shows `PB`, also if the first result was skipped. Race Again on the results dialog must restart the same track with the new PB and ghost.
7. Highscores: older scores appear under Stunt Show / Classic Circuit. RACE on a row loads that track, circuit, mode and bike.
8. Exhaust: Kapcai 125 leaves thick blue-white smoke, even at idle; Sport 250 and Superbike 1000 show light vapour only on hard throttle.
9. Engine sound: each bike has its own voice (Kapcai: ringing two-stroke; Sport 250: uneven twin beat with a hard rasp; Superbike: inline-four howl). Revs get brighter towards the top of a gear, upshifts cut and crack, and lifting off drops to a quieter burble with pops. Check on the phone speaker for distortion with music on.
10. Turbo: on Sport 250 and Superbike 1000, hold the throttle and hear a whistle rise about 1 s behind the revs; lift off at speed and hear a `pssh` blow-off, louder on the Superbike. Kapcai 125 has no turbo sound.
11. Floating Stick: it is the default on a fresh install, and an older saved choice is kept. Settings > Controls > Steering input shows `Floating Stick`, and Stick Sensitivity (1 to 10, default 4) changes how far you must push to steer. In a race, touch anywhere in the bottom-left area and the stick appears under your thumb. Slide sideways to steer, push up for throttle, pull down to brake; the right-side buttons still work.
12. Superman pose: hold the Stunt button above the Superman speed. The rider lies flat above the seat with his hands on the bars and his legs straight and together behind the tail. The chase camera eases out to the side during the stunt and back afterwards. Check this on all three bikes.
13. Kapcai 125 model: pick Kapcai 125. The bike is a step-through underbone (leg shield, low centre tunnel, long flat seat, red with yellow stripes, gold 5-spoke rims, muffler on the right). Backfire flames come from the right-side muffler tip. Sport 250 and Superbike 1000 use the shared sport bike model.
14. Ghost replay: play Time Attack on any circuit, bike and track code. The first finish sets the ghost. On restart, a translucent cyan bike replays your best run from pull-away to finish. A slower finish keeps the old ghost; a faster one replaces it. Settings > Ghost Bike (Time) Off hides it. Ghosts are stored in app-local storage as `ghosts/CIRCUIT_BIKE_seed.ghost`.
15. Speedometer and units: the speed at top right is a large number with KM/H beside it. Settings > Speed Units switches to Imperial (MPH) and back; Metric is the default. Kapcai 125 tops out near 108 km/h.
16. Announcer voice: Superman, Wheelie and Wikang each call out their name when the stunt starts, and a second stunt in a chain calls "Combo!" with a long echo. Each line has 4 variations picked at random, never the same one twice in a row. Settings > Announcer Voice turns it off. The voices are synthetic (eSpeak NG); check that they are clear and not too loud.
17. Re-run the harnesses in section 3, especially `stunt_verify`.

## Blender models and short stunt runs

Regenerate the detailed bodies, sport wheels and rider with
`blender -b -t 2 --python-exit-code 1 -P tools/models/detail_blender.py`.
Run this after regenerating the base Kapcai with `tools/models/gen_kapcai.py`.
The rider uses UVs to select joints, so check helmet, shoulders and knee sliders during tricks.

- Compare Stunt Show with Time Attack on each circuit. Stunt Show targets a quarter of the distance, rounded to whole road segments. The deterministic verification harness keeps its original course.
- Check Kapcai exhaust at idle and accelerating. Expect 8 and up to 44 wisps per second respectively, halved on Low.
- In Flyover KL, check adjacent billboards for different ads and watch one stationary for 24 seconds. Both sides should cycle through Nasi Lemak, Teh Tarik Turbo, Roti Canai 4X4 and Kaya Pay Later, with neon glow at night.

## Bike selector and lighting

Rebuild the transparent selector pictures after a model change with
`blender -b -t 4 --python-exit-code 1 -P tools/models/capture_selector.py`, then run `bash tools/models/pack_textures.sh` with ImageMagick installed. Only the combined atlas ships in the APK. Its row order matches `BikeClass`.

- Cycle all three bikes above RIDE! and check the red, green and blue models. Top speed, gain in speed per second at full throttle, and stunt multiplier should update together. Switch units in Settings and check the speed and acceleration again.
- At night, check for cool lamps on Flyover KL and warm lamps on Bandar Lama. The halos should stay on the bulbs through turns. Compare KL’s fresh asphalt and reflectors against the old street surface.
- On Jambatan Pesisir during Day Ride, turn toward the low sun. Check the ray burst and lens reflections while turning, including when a palm crosses the sun. Check that the flare disappears at night and when facing away.

- In Night Ride, check the warm apartment windows and gold landmark in Bandar Lama, office floors and illuminated tower crowns in Flyover KL, and scattered waterfront lights in Pesisir. Switch scenery while staying in Night Ride, then switch to Day Ride. Check for lights on trees or in the sky and verify that daytime facades return. Regenerate the three light maps with `python3 tools/scenery/gen_scenery.py`.


## Dashboard and touch controls

Follow the [HUD checklist](HUD_CONTROLS_PLAN.md) for phone testing. Use Settings → Controls from both the title and pause menus. Changing steering schemes takes effect on the next ride.

- Check both presets at 80%, 100% and 120%. Reset the layout and relaunch. Check that the stick, pedal and stunt targets remain separated on a cutout screen.
- In each tilt mode, centre at a comfortable grip, test both directions, then apply and resume. Repeat while moving the phone to verify the retry prompt. Cancel must keep the previous calibration.
- In steering-only mode, drag vertically and check that the pedals stay idle. Hold Gas and Stunt, tap Brake, then pause and release all fingers. Resume without touching any controls and check for stuck inputs.
- Check vibration on supported hardware with the setting on and off. Dismiss a hint, relaunch and replay hints. Check both the visual and stunt harness summaries.

## Scenery assets and regression checks

Run `python3 -B tools/scenery/gen_props.py` if the original sign artwork changes. Then run
`BLENDER=/path/to/blender python3 -B tools/scenery/gen_lod.py` with Blender 4.3, NumPy, Pillow and DejaVu Sans Bold installed. The generator uses Blender in background mode for faceted trees and islands. It writes `district.bin` and `district.png` in the scenery asset directory. Keep the model order in sync with `SceneryLayout.Kind`.

Run `./gradlew :core:test --tests '*SceneryLayoutTest'` to check mesh envelopes, LOD thresholds, quality budgets and the six full circuits at seed 999939. For visual checks use the same track code, bike, mode, camera, preset and time of day on both builds. Inspect the exit signs, shopfronts and bridge lights through the 140–180 and 360–440 unit transition zones. Pause while an ad is visible for at least six seconds, then repeat with Reduced Motion enabled. Compare title orbit, horizon, water reflections and night bloom for each location.

For frame timing use the unmodified baseline harness on both APKs. It forces Classic and Bandar Lama. Keep the resolution, VFX switches and device thermal state matched. Record the median and p95 from logcat. The Medium target is 60 FPS with at most a 5% increase in median frame time on the reference phone. Software emulator timings are for regression checks only.

## Rider clothes

Tap Clothes in Race Setup. Pick a colour for each of the four garments and check the turning rider, then drag to turn it. Ride by day and at night, crash, and do a Superman: the colours should stay on the right garments, and the skin, visor and yellow knee sliders should not change. In Outlaw the rivals should not wear your colours. Close and reopen the app to check that the choice was saved. Original should look exactly like the rider before this feature.

## Outlaw

Select Outlaw in Race Setup. Check the POLIS light bar and panniers, the orange and violet racers, and the starting position of 4th. Pass a rival and verify the HUD position changes. Pause and resume, restart to reset the grid, and crash to check that opponents keep racing. The police lights should flash red and blue in turn with a halo and light on the road, bright at night and weaker by day, also with Bloom off. Reduced Motion should keep them steady. Listen for a soft siren and Sport 250 engine from POLIS, an inline four from Jebat and a two-stroke from Kilat. Their pitch should drop as they pass you, and all of them should go silent on pause and in the results dialog. On a 90 or 120 Hz screen, ride beside a rival and check that both bikes move smoothly. Ride into a rival’s lane and check that it moves over. Check the coloured rival dots on the minimap. After the finish, rivals should keep riding, then roll to a stop beyond the line. Stunt messages should show no marks. Finish and save a result, then check that Highscores ranks Outlaw by place and then by time. RACE should restore the bike, mode, level, circuit and seed. With Outlaw selected, the Rivals button replaces the Race Setup heading: check that Easy, Normal and Hard each have their own highscores, and that results from before levels existed are under Easy. Confirm that the Time Attack PB and ghost are unchanged.

## Multiplayer lobby

This needs two phones with Google Play services and the same build. Phones that refuse debug APKs can use the `playtest` build (`./gradlew :app:assemblePlaytest`, or the `rempit-playtest-apk` file from CI). It is the release build signed with a public dummy key, and it installs beside the real game as "Rempit! Test". An emulator cannot test Nearby.

1. Tap Multiplayer on both phones. Host on one, join on the other and accept the permissions. Check that both show the same code, then accept on both.
2. As host, change the circuit, scenery, track, time and bike rule. The other phone should follow within a second.
3. Leave the lobby open for a minute at 1, 5 and 10 metres and note the delay and worst figures.
4. Turn off Bluetooth on one phone, walk out of range, take a call and press Home. The other phone should return to a clear message and allow another try.
5. Deny the permissions, tap No on the code, and press Leave. Each should give a clear message and allow another try.

Measured on two phones on 2026-12-23 (typical / worst one-way delay): 15 / 20 ms at 1 m, 32 / 50 ms at 5 m, 200 / 350 ms at 10 m. `RivalMotionTest` uses these figures.

## Two-player race

1. Tap Ready on both phones, then START RACE on the host. Both should load the same track and count down together.
2. Ride side by side and compare the screens: the order and the gap should agree. The other bike should move smoothly at 1 to 5 metres.
3. Crash, do a wheelie and a Superman, and watch the other phone. A crashed rider should fly off and be back on the bike after about two seconds.
   Listen for the other bike's engine, and for the crash.
4. Lean on the other bike from the side, and run into it from behind. Both should slide apart with a scrape and a spark, without a crash.
5. Race with the original clothes on both phones: the guest should wear a red shirt on both screens. Then pick different clothes on each phone before connecting: both screens should show each rider's own choice.
6. Finish on both. The times and the winner must be the same on both phones. Go back to the lobby and race again.
7. During a race, open the menu, press Home for a few seconds and for longer than 5 seconds, and walk out of range. The other rider should be able to finish, with "Lost connection" and no winner. With Leave Race instead, it should say that the rider left, and the one who stays wins.
