# Rempit!

Rempit! (`net.mypapit.rempit`) is an offline street-racing and stunt game for Android. You ride a kapcai underbone, a 250 cc sport bike or a litre superbike around generated circuits, pull wheelies, Superman stunts and wikang stoppies, and chain them into combos for marks. The game needs no internet connection.

It is a modernized fork of the 2013 open-source game [Motoman](https://github.com/mammalwong/motoman), built with Java, libGDX, OpenGL ES 3.0, Bullet Physics, gdx-vfx and gdx-miniaudio, and released under the GNU GPL-3.0.

## Playing

### Modes

- **Stunt Show**: chain tricks for marks, then reach the finish.
- **Time Attack**: race the clock. A crash adds 3 seconds, your best time on each track is kept as a PB, and a translucent ghost bike replays your best run. The ghost can be turned off in Settings.
- **Outlaw** pits you against POLIS, Jebat and Kilat in a four-bike sprint. Finish first to win. There is no contact between riders: rivals move over when you share their lane. The clock and rivals keep moving during crash recovery, and the minimap shows every rider. Tap **Rivals** in Race Setup to choose Easy, Normal or Hard. Each level has its own leaderboard, which ranks finishing position first and elapsed time second.

After a solo race, **Race Again** saves the result and restarts the same track straight away.

### Circuits and track codes

There are six circuit layouts: Classic Circuit, Highway Sprint, Touge Hairpins, Stunt Strip, GP Circuit and City Circuit. Every track has a numeric code. Enter a code on the title screen to ride that exact track again. The highscores list can also load the track, circuit, mode, Outlaw level and bike of any saved run.

### Multiplayer

Two phones close to each other can link through Google Nearby Connections, without internet. Tap Multiplayer, then one rider hosts and the other joins. Check that both screens show the same code. The host picks the circuit, track, scenery and time of day, and the lobby shows the measured delay between the phones. When both riders are ready, the host starts the race. Both ride the same track over half the Time Attack distance, and the lower time wins. Crashes cost time but do not end the race, and the menu does not stop it. Bikes that touch push each other gently aside, without a crash. Stay within about 5 metres: with a slower link the other bike visibly corrects itself. Multiplayer needs Google Play services, Bluetooth and Wi-Fi. Both phones need the same game version.

### Bikes

| Bike | Description |
| --- | --- |
| Kapcai 125 | Two-stroke step-through underbone with its own model. Tops out near 108 km/h and leaves blue-white exhaust smoke. |
| Sport 250 | Parallel-twin with a turbo whistle and blow-off. |
| Superbike 1000 | Turbo litre bike with the highest top speed. |

### Rider clothes

Tap Clothes in Race Setup to choose the colours of the rider's shirt, trousers, helmet, and gloves and boots. The choice is kept for every race.

### Stunts

- **Wheelie**: hold the Stunt button while accelerating below the bike's Superman speed.
- **Superman**: hold the Stunt button at or above the Superman speed. The rider lies flat above the seat with his hands on the bars and his legs trailing behind, and the chase camera eases out to the side while the stunt lasts.
- **Wikang**: brake hard from speed to a full stop. The bike pitches onto its front wheel and the tyres screech once.

Stunts done within 2.5 seconds of each other build a combo multiplier. Crashing with a combo open loses it. An announcer calls out each stunt and each combo, with four voice variations per line.

### Controls

The Floating Stick appears under your thumb in the lower left by default. Slide sideways to steer, push up for gas or pull down to brake. Choose **Settings → Controls** to switch to steering only, change stick sensitivity, mirror the layout or adjust all control sizes together. Separate Gas and Brake buttons remain available.

For tilt steering, choose a tilt mode and open **Calibrate Tilt**. Hold the phone in your normal riding position, tap **Centre**, test both directions and tap **Apply**. The dead zone controls how much movement the game ignores near centre. Full lean sets the angle needed for maximum input.

Stunt Show highlights marks and combos. Time Attack shows elapsed time and your personal best when available. Tap a first-ride hint to dismiss it. You can replay hints and switch vibration off in Controls.

See the [changelog](CHANGELOG.md) for the full list of changes.

### Settings

Ride time (day or night), effects quality (Low, Medium, High), selective bloom, speed motion blur, reduced motion, ghost bike, speed units (metric km/h by default, or imperial mph), announcer voice, steering input and stick sensitivity.

## Screenshots

![Outlaw race at night with POLIS, Jebat and Kilat ahead](docs/screenshots/09_outlaw.png)

**Outlaw.** The four-bike sprint just after the start, with the police light on the road.

| | |
|---|---|
| ![Title screen with the bike picker, the RIDE! button and the Race Setup panel](docs/screenshots/01_title.png) | ![Rider Clothes screen with ten colours and a preview of the rider on the bike](docs/screenshots/10_clothes.png) |
| **Title screen.** Bike picker with handling figures, and the Race Setup panel: mode, circuit, scenery and track code. | **Rider clothes.** Ten colours each for the shirt, trousers, helmet, and gloves and boots. |
| ![Kapcai 125 doing a Superman stunt at 108 km/h on the coastal causeway](docs/screenshots/02_kapcai_superman.png) | ![Kapcai 125 in a wheelie at 63 km/h past the shophouses](docs/screenshots/03_kapcai_wheelie.png) |
| **Kapcai 125 Superman.** At its 108 km/h top speed on the Highway Sprint circuit, with Jambatan Pesisir scenery. | **Kapcai 125 wheelie.** The Stunt button below the Superman speed lifts the front wheel and starts a combo. |
| ![Superbike 1000 braking into a Wikang stoppie at 137 km/h](docs/screenshots/04_superbike_wikang.png) | ![Superbike 1000 doing a Superman stunt at 300 km/h](docs/screenshots/08_superbike_superman.png) |
| **Superbike 1000 Wikang.** Hard braking from speed pitches the bike onto its front wheel. Bandar Lama scenery. | **Superbike 1000 Superman.** The same flat pose at 300 km/h, seen from the side as the camera eases out. |
| ![Sport 250 in Time Attack by day at 248 km/h](docs/screenshots/05_day.png) | ![Sport 250 in Time Attack at night at 248 km/h between lit city blocks](docs/screenshots/06_night.png) |
| **Time Attack by day.** Sport 250 at golden hour, with the minimap, floating stick, and Stunt, Gas and Brake buttons. | **Time Attack at night.** City Circuit with Flyover KL scenery, neon signs and the headlight cone. |
| ![Kapcai 125 in a Wikang stoppie at 46 km/h](docs/screenshots/07_kapcai_wikang.png) | ![Two-player race with the other rider just ahead under a name tag](docs/screenshots/11_multiplayer.png) |
| **Kapcai 125 Wikang.** The underbone can wikang too. | **Multiplayer.** Two riders on the same track, with the position and time gap at the top. |

Taken from version 1.0.6 running in a desktop test build at 1920x1080 with High effects quality. The multiplayer shot uses two copies of the game joined by a simulated link.

## Store Assets

Google Play listing graphics live in `store-assets/`:

| Asset | File | Size |
|---|---|---|
| ![Rempit! Google Play icon](store-assets/play-icon-512x512.png) | `store-assets/play-icon-512x512.png` | 512x512 app icon for the Play listing |
| ![Rempit! Google Play feature graphic](store-assets/feature-graphic-1024x500.png) | `store-assets/feature-graphic-1024x500.png` | 1024x500 feature graphic shown at the top of the listing |

The screenshots above can double as the Play Store phone screenshots. Google Play's rule for promotion eligibility is: at least 4 screenshots, with at least 3 in 16:9 or 9:16 and at least 1080 px. All eleven are 16:9 at 1920x1080. Play accepts up to 8 per device type, so choose from the set.

## Building

You need:

- JDK 17 to 25. The JBR bundled with Android Studio works.
- The Android SDK with platform 37 and Build Tools 37.0.0.
- Nothing else: the Gradle 9.6.0 wrapper and Android Gradle Plugin 9.4.1 come with the project.

The app targets SDK 37 and runs on Android 10 (API 29) and later. It ships native libraries for `arm64-v8a`, `armeabi-v7a` and `x86_64`, aligned for 16 KB pages.

Tell Gradle where the SDK is, either with `sdk.dir=...` in `local.properties` or with the `ANDROID_HOME` environment variable. Then build and install from the project root (use `gradlew.bat` on Windows):

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assemblePlaytest   # release build signed with a dummy key, for phones that refuse debug APKs
```

You can also open the project folder in Android Studio.

## Testing

`./gradlew :core:test` runs the JVM unit tests; no device is needed. The CI workflow in `.github/workflows/ci.yml` runs those tests, builds the debug APK and checks 16 KB native alignment on every push.

The app also has on-device test harnesses that drive a race over ADB and report results in logcat. [docs/VERIFICATION.md](docs/VERIFICATION.md) lists them, along with a manual checklist for a physical device.

## Project Layout

```text
rempit/
├── app/                     # Android application module
│   ├── src/main/
│   │   ├── assets/          # 3D models, textures, GLSL ES 3.0 shaders, WAV audio, Roboto fonts
│   │   ├── java/            # MainActivity and the Android audio focus / MiniAudio hook
│   │   ├── res/             # Adaptive and monochrome launcher icons, strings, theme
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts     # Version, SDK levels and native library packaging
│   └── proguard-rules.pro   # R8 keep rules for libGDX, Bullet, gdx-vfx and miniaudio
├── core/                    # Platform-independent libGDX game code and unit tests
├── docs/
│   ├── screenshots/         # Play Store and README screenshots (1920x1080)
│   ├── ARCHITECTURE.md      # Engine subsystems and native packaging
│   ├── IMPROVEMENTS.md      # Ideas for future work
│   └── VERIFICATION.md      # Alignment check, ADB harnesses and device checklist
├── store-assets/            # Google Play 512x512 icon and 1024x500 feature graphic
├── tools/audio/             # Python scripts that synthesize the game's sound effects and voices
├── tools/scenery/           # Python scripts that generate the scenery textures and props
├── gradle/                  # Version catalog (libs.versions.toml) and Gradle wrapper
├── LICENSE                  # GNU General Public License v3.0
└── THIRD-PARTY-NOTICES.md   # Library, font and asset attribution
```

## License

Rempit! is licensed under the GNU General Public License v3.0 (see `LICENSE`). [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) lists the bundled Apache-2.0 libraries, the Google Nearby client, the fonts and the origin of each asset. [LICENSE-EXCEPTION.md](LICENSE-EXCEPTION.md) holds an interim additional permission for Google Play services. It covers only code owned by mypapit, and permission for the upstream Motoman code is still pending.
