# Rempit! Build & Verification Guide

## 1. Gradle Sync & Configuration Cache Build

Verify clean Configuration Cache storage and reuse (using Android Studio's JBR or JDK 17–25):

```powershell
.\gradlew.bat clean :app:assembleDebug --configuration-cache
.\gradlew.bat :app:assembleDebug --configuration-cache
```

Expected output: `Configuration cache entry stored.` on the first build and `Reusing configuration cache.` on the second, with zero warnings or errors.

## 2. 16 KB ELF Page-Size Alignment Check

Verify all 12 packaged native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`) satisfy Android 16 KB alignment:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\build-tools\37.0.0\zipalign.exe" -c -P 16 -v 4 .\app\build\outputs\apk\debug\app-debug.apk
```

Expected result: `Verification successful` with `(OK)` on `libgdx.so`, `libgdx-freetype.so`, `libgdx-bullet.so`, and `libgdx-miniaudio.so` for all 3 ABIs.

## 3. Automated Deterministic ADB Harnesses

Install the debug APK (`adb install -r .\app\build\outputs\apk\debug\app-debug.apk`), then run any of the built-in verification modes over ADB and inspect logcat (`adb logcat -d -s REMPIT_BASELINE REMPIT_BULLET REMPIT_STUNT REMPIT_VISUAL REMPIT_AUDIO`):

| Verification Mode | Launch Command | Expected Logcat Signal |
| --- | --- | --- |
| Baseline gameplay & timing | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez baseline_run true` | `REMPIT_BASELINE:` `recovered=true paused_resumed=true restarted=true` + median/p95 frame times |
| Bullet CCD collisions | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez bullet_verify true` | `REMPIT_BULLET:` all 5 collision/dispose checks `true` |
| Stunt mechanics | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez stunt_verify true` | `REMPIT_STUNT:` all 12 wheelie/superman/wikang/HUD checks `true` |
| Material 3 UI & Day/Night VFX | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez visual_verify true` | `REMPIT_VISUAL:` all 6 visual/settings/pause checks `true` |
| 3D audio & focus lifecycle | `adb shell am start -n net.mypapit.rempit/.MainActivity --ez audio_verify true` | `REMPIT_AUDIO:` all 7 spatial/pitch/focus/dispose checks `true` |

## 4. Physical Android Device Checklist

Because local API 36/37 host emulators may not boot on all Windows WHPX setups, validate these items directly on your physical Android phone:

1. **System & Launcher**: Install cleanly on current stable Android, verify adaptive launcher icon shape masks, and verify **Android 13+ themed monochrome icon** tinting on light and dark wallpapers.
2. **Controls & Cutouts**: Test multi-touch steering + Stunt button simultaneously, back navigation across Title/Settings/Pause/Race, and HUD inset clearance around display cutouts.
3. **Graphics & Sustained Performance**: Compare `LOW`, `MEDIUM`, and `HIGH` presets in both Daytime and Nighttime modes; monitor median/p95 frame time, battery heat, and memory over extended play.
4. **Spatial Audio & Interruptions**: Verify left/right headphone stereo panning for passing airplane/scenery SFX and engine pitch modulation; test home-button backgrounding, lock screen, and incoming call focus loss/duck/gain.

## 5. Arcade Update Checks (Dec 2026)

Core unit tests (no device needed): `.\gradlew.bat :core:test` (track generation bounds, combo scoring, leaderboard migration, track codes).

On the phone, after installing the debug APK:

1. **Title menu**: REMPIT! logo, RIDE! button, Race Setup panel. Cycle Mode, Circuit and Bike with `<` `>`; the blurred backdrop track changes when the circuit changes. Text must not clip on 20:9 screens or around the camera cutout.
2. **Track Code**: CHANGE opens the code screen. Type `228309`, LOCK IN, ride. The race must load in under 1 s (it used to hang for about a minute).
3. **Circuits**: ride each of Classic Circuit, Highway Sprint, Touge Hairpins, Stunt Strip and GP Circuit once. GP Circuit should feel like a real track: a main straight, then 90 degree corners, hairpins and chicanes joined by straights. Check barriers, lamps and the minimap look right on the new layouts.
4. **Combo**: chain Wheelie then Superman within 2.5 s and confirm `x2 COMBO`; crash with an open combo and confirm `BAIL! -N`.
5. **Rev bar**: gear number climbs 1 to 6, segments fill and flash at the shift point.
6. **Time Attack**: clock shows `TIME`, a crash adds 3 s, finish shows the big time, second run on the same code shows `PB`.
7. **Highscores**: old scores appear under Stunt Show / Classic Circuit. RACE on a row loads that track, circuit, mode and bike.
8. **Exhaust**: Kapcai 125 leaves thick blue-white smoke (also at idle); Sport 250 and Superbike 1000 only light vapour on hard throttle.
9. **Engine sound**: Sport 250 has its own parallel-twin beat (uneven double pulse at idle, smooth rasp at high revs), different from the Kapcai two-stroke and the Superbike four.
10. **Turbo**: on Sport 250 and Superbike 1000, hold throttle and hear a whistle rise about 1 s behind the revs; lift off at speed and hear a `pssh` blow-off (louder on the Superbike). Kapcai 125 has no turbo sound.
11. **Floating Stick**: it is the default on a fresh install (a saved older choice is kept). Settings > Steering Input shows `Floating Stick`, and Stick Sensitivity 1 to 10 (default 4) changes how hard you must push to steer. In a race, touch anywhere in the bottom-left area: the stick appears under the thumb. Slide sideways to steer, push up to throttle, pull down to brake; the right-side buttons still work.
12. **Superman pose**: hold the stunt button for Superman. The rider lies flat on top of the bike, hands on the bars, legs straight out behind.
13. **Kapcai 125 model**: pick Kapcai 125. The bike is a step-through underbone (leg shield, low centre tunnel, long flat seat, red with yellow stripes, gold 5-spoke rims, muffler on the right). Backfire flames come from the right-side muffler tip. Sport 250 and Superbike still use the old model.
14. **Ghost replay**: Time Attack on any circuit/bike/track code. Finish once (first run sets the ghost). Restart: a translucent cyan bike replays your best run from pull-away to finish. A slower finish keeps the old ghost; a faster one replaces it. Settings > Ghost Bike (Time) Off hides it. Ghosts are stored in app-local `ghosts/CIRCUIT_BIKE_seed.ghost`.
15. **Speedometer and units**: the speed number at top right is large with KM/H under it. Settings > Speed Units switches to Imperial (MPH) and back, default Metric. Kapcai 125 tops out near 108 km/h; Sport 250 and Superbike unchanged.
16. **Announcer voice**: Superman, Wheelie and Wikang each shout their name when the stunt starts, and a second stunt in a chain shouts "Combo!" with a long echo. Each line has 4 variations picked at random, never the same one twice in a row. Settings > Announcer Voice turns it off. The voices are synthetic (eSpeak NG): listen on the phone and tell me if they are too robotic or too loud.
17. Re-run the existing harnesses in section 3, especially `stunt_verify` (combo banking changed how stunt points are held). Harness runs never record or show a ghost.
