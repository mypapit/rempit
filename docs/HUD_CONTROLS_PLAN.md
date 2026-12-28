# Modernising the Rempit! HUD and touch controls

Implementation and verification plan for the Android game. Preserve the current motorcycle profiles, stunt thresholds, combo rules, race timing, saved input modes and km/h or mph preference.

## Riding view

Use a compact digital motorcycle dash with Rempit’s neon accents, white digits and dark translucent backing. Keep the road centre clear. Prioritise easy tilt calibration and keep layout settings to presets and one overall control-size slider.

| Area | Stunt Show | Time Attack |
| --- | --- | --- |
| Upper left | Smaller map with route progress beneath | Same navigation |
| Upper middle | Marks, active multiplier, pending marks and shrinking combo window | Elapsed time, personal best if present and a brief crash penalty notice |
| Upper right | Speed, unit, gear, rev strip and separate Pause target | Same instruments |
| Below map or dash | Labelled rider strength with a low-strength warning | Same strength indicator |
| Above the road | One compact upcoming turn cue, with stunt feedback beside the score | Turn cue with short stunt feedback only when relevant |
| Lower corners | Floating Stick on left, pedal pair and Stunt on right | Same muscle memory |

Group each mode’s information consistently. In Stunt Show keep the clock secondary and distinguish the bike’s marks factor from the active combo multiplier. In Time Attack hide the marks panel. Avoid a live time delta until comparable split data exists. Keep Pause and safety cues visible at every control size.

## Before the update

The [earlier wheelie screenshot](https://github.com/mypapit/rempit/blob/e18de3cec62af80ff92f92d4697400986f037e36/docs/screenshots/03_kapcai_wheelie.png) shows a combo, its timer and a wheelie callout above the rider. The marks and speed are on the right, where the rev bar sits just above Stunt. The map occupies 30% of the screen height. Light text and faint pedals can disappear against the sky or road.

`MotomanGameScreen.resize` positions the instruments, Pause and Stunt. `MotorcycleControlButtonUIFactory` separately places steering and pedals. The floating stick accepts touches in the lower left 45% of the width and 50% of the height. These independent calculations make it hard to move controls without creating overlaps.

The seven steering modes use two input meter implementations. Floating Stick already supports disabling its vertical pedals internally. Tilt currently maps 0° to 22.5° with no dead zone. Pause clears the shared input counters, while the stick tracks its own active finger.

## Verification baseline

- Capture matching before and after rides in bright daylight, Pesisir sunset and KL or Bandar Lama at night. Include a tight bend, full wheelie, Superman, Wikang, low strength and a live combo. Compare the same bike, seed and camera.
- Exercise both race modes at 960×540, 16:9 with a cutout, 20:9 with gesture insets and 4:3 tablet proportions. Check the longest timer, personal best, maximum speed in each unit and a large marks total.
- Keep the Scene2D HUD after post-processing. Compare frame times on the same device with the same VFX preset. Avoid new frame-by-frame texture creation, string formatting or layout passes.

## Delivery order

### 1. Make tilt calibration easy

Add **Settings → Controls → Calibrate Tilt** on the title and pause screens for Tilt Phone, Pro Buttons + Tilt and Pro Joystick + Tilt. Keep the ride paused throughout calibration.

1. **Set centre.** Ask the rider to hold the phone in their comfortable riding position and tap Centre. Average a short stable sample. If the phone is moving, prompt them to steady it and retry without overwriting the previous setting.
2. **Try both directions.** Show a live steering bar with a marked neutral band and left and right full-lean points. Offer optional fine tuning for dead zone and full-lean angle. Require the full-lean angle to exceed the dead zone.
3. **Apply or reset.** Save the centre and response settings locally for all three tilt modes. Apply on resume without restarting the ride. Cancel preserves the prior values. Reset restores zero offset, 0° dead zone and 22.5° full lean.

Use the same filtered accelerometer reading in the preview and during play. Sample once per frame in `MotorcycleUIHelper` so reading the HUD cannot alter steering. Subtract the saved centre before mapping lean in `MotorcycleInputMeters`. Refresh calibration on resume rather than retaining the constructor’s original angles. If the accelerometer is unavailable, disable calibration and offer Floating Stick.

### 2. Share the layout and simplify touch settings

Offer **Standard** and **Mirrored** presets with a single **Control Size** slider and live preview. Mirrored swaps the steering and pedal sides, including Stunt and the stick activation zone. Keep the dash and Pause fixed. Scale all touch controls together, constrain the slider to sizes that fit, and keep the saved steering sensitivity independent of visual size. Store one preset and scale across modes. Reset restores Standard at 100%.

Build a small Java layout calculator independent of GL. Give it the safe rectangle, display density, input mode, race mode and saved settings. Return bounds for gauges, buttons and stick activation areas. Have both `MotomanGameScreen` and `MotorcycleControlButtonUIFactory` use the same result. Recompute on resize or settings changes.

- Reserve space for Pause and keep an unobstructed view above the rider. Decorative actors must ignore touches. Aim for a minimum 48 dp hit area per button, with separate hit areas for neighbouring actions. Shrink secondary graphics first on short screens.
- Record a single touch owner for the stick. Each held action must survive another finger lifting. Keep brake priority when throttle and brake arrive together. Clear Scene2D touch focus, the stick, pedal states, stunt hold and helper counters on interruptions, layout changes, restart and focus loss.
- Map a stationary first touch near any stick edge to neutral. The existing centre clamp can otherwise turn an edge touch into an unintended brake or turn. Clamp the drawing independently from the input origin.

### 3. Rebuild the riding display

Reuse `RempitHudGauges`, the current map data, gear calculations, `SpeedUnits` and the Scene2D theme. Cache formatted values when the displayed numbers change. Keep direction notices and temporary stunt messages in separate bounded areas. Respect Reduced Motion for pulses and transitions.

### 4. Add feedback and first-ride guidance

Expose the design through `RempitSettingsDialog` from the title and pause screens. Save local preferences through `ConfigHelper`. Existing installs retain their steering mode and stick sensitivity. Apply visual and layout changes on resume. Changing steering mode takes effect on the next ride. Calibration, size and handedness changes take effect on resume.

**Two-thumb riding.** Keep the default left thumb steering horizontally and operating the pedals vertically. Place Stunt just inboard of the right pedal pair so the right thumb can hold it through a turn. Keep separate pedal buttons active. Add a steering-only switch through `FloatingStick.setPedalsEnabled`. In that setting ignore vertical movement when calculating horizontal steering strength. Keep the 1–10 sensitivity range.

**Button feedback.** Give throttle, brake, steering and Stunt a clear pressed outline and filled icon. Show pedal engagement from the stick as well. Distinguish unavailable, ready and active stunts with shape or text as well as colour. Derive readiness from the real eligibility rules without changing when the game accepts input. Keep Wikang automatic. Offer optional short vibration on discrete presses, respecting the setting across current vibration calls and avoiding repeated pulses on held controls.

**First-ride hints.** Show one short, dismissible hint at a time, matched to the active controls. For example, “Tilt left or right to steer” or “Slide up to accelerate”. Suppress vertical stick hints in steering-only mode. Introduce “Hold Stunt while accelerating for a wheelie” and “Hold Stunt for Superman” only when eligible. Explain automatic Wikang during a safe straight. Defer hints during turn warnings and active combos. Never pause a ride or intercept control touches. Remember completion locally and offer Replay Hints in Settings.

### 5. Prove it works during a ride

- Test neutral offset, dead-zone boundaries, symmetric full lean, unstable samples and missing sensors. On a phone, calibrate at a comfortable off-centre angle in each tilt mode. Confirm zero steering at rest, matching preview and riding response, and persistence after pause and relaunch.
- Add JVM tests for safe bounds, inactive controls, touch conflicts, preference fallback and stick edge behaviour. Extend `FloatingStickTest` to cover diagonal steering, brake priority and release.
- Exercise all seven schemes. Hold steering and throttle, engage Stunt, release each finger in different orders, then repeat with pause, Android focus loss and restart. No stuck controls, false stunts or unintended acceleration on resume.
- Run `./gradlew :core:test :app:assembleDebug` and the [Android verification harnesses](VERIFICATION.md) for visuals, stunts and collisions. Repeat stunt checks with all three bikes. Scripted inputs bypass parts of Scene2D, so also test actual screen touches on a phone.
- Check both presets at minimum and maximum size across relaunch, cutouts and mode switches. Verify that dismissed hints stay dismissed until replayed and never cover a turn cue. Confirm optional vibration can be silenced and Reduced Motion removes pulsing.
- Check the key interaction on a phone. With two thumbs, accelerate through a City Circuit bend, lift into a wheelie, release Stunt while continuing to steer, then brake. Repeat mirrored. Confirm that neither thumb has to cross the rider or obscure the next turn.
