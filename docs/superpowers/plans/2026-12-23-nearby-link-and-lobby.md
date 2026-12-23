# Nearby Link and Lobby Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Two phones pair over Google Nearby, share a race lobby and show the measured delay between them.

**Architecture:** `core` holds the messages, clock estimate, lobby logic and screens, and knows only a small `RaceLink` interface. `app` has one class, `NearbyLink`, that implements it with Google Nearby. Racing itself is stage 2.

**Tech Stack:** Java 17, libGDX 1.14.2, `com.google.android.gms:play-services-nearby:19.5.1`, JUnit 5.

**Spec:** docs/superpowers/specs/2026-12-23-nearby-multiplayer-design.md

## Global Constraints

- Strategy `P2P_POINT_TO_POINT`, two riders only.
- Google classes appear only in `NearbyLink`.
- Permissions are requested on Host or Join, never at launch.
- Binary, big-endian, one type byte first. Bad data is dropped, never thrown.
- Nearby callbacks reach the lobby on the game thread, with the arrival time stamped before the hand-over.
- `minSdk 29`, `targetSdk 37`. Single-player works without Google Play services.
- Menu text uses `RempitUiTheme.size` or `fit`; touch targets are at least 44 units.

## Review Focus

- The other phone goes silent without a disconnect event: the lobby ends after 10 seconds with a message (Task 2).
- The host changes the setup while the guest taps Ready: the old Ready does not count (Task 2).
- Phones have different protocol versions: both say which one to update (Task 2).
- Truncated or random bytes arrive: nothing changes and nothing crashes (Task 1).
- The player leaves a screen and a late callback arrives: it is ignored (Task 2).

### Task 1: Messages and clock

**Files:** create `core/src/main/java/net/mypapit/rempit/net/{Wire,RaceSetup,ClockSync}.java`; test `core/src/test/java/net/mypapit/rempit/net/{WireTest,ClockSyncTest}.java`

**Produces:**
- `Wire.PROTOCOL`, `Wire.hello(String app, String name)`, `setup(RaceSetup)`, `rider(int revision, BikeClass, boolean ready)`, `ping(long t0)`, `pong(long t0, long t1, long t2)`, `bye()`, all `byte[]`
- `Wire.read(byte[] data, Wire.Handler handler)` returns `false` for bad data
- `ClockSync.add(t0, t1, t2, t3)`, `offset()`, `delayMs()`, `worstMs()`, `count()`

- [ ] Tests: every message round-trips; every truncation of every message, 10,000 random arrays, out-of-range enums and an over-long name return `false`
- [ ] Tests: with a true offset of 5000 ms and uneven delays, `offset()` is within half the smallest round trip
- [ ] Implement, run, commit

### Task 2: Lobby

**Files:** create `core/.../net/{RaceLink,RaceLobby}.java`; test `core/.../net/{FakeLink,RaceLobbyTest}.java`

**Produces:**
- `RaceLink`: `unavailableReason()`, `host(name)`, `search(name)`, `connect(id)`, `confirm(yes)`, `send(data)`, `stop()`, `setListener(Listener)`
- `RaceLobby(RaceLink, String appVersion, LongSupplier clockMs)` with states `IDLE, WAITING, SEARCHING, CONNECTING, CONFIRMING, LOBBY, PROBLEM`, `update()` and `revision()`

- [ ] Tests over a simulated link: pairing shows the same digits on both; setup reaches the guest; both ready; a setup change clears Ready and an old Ready is ignored; version mismatch; silence; leaving; late callbacks ignored
- [ ] Implement, run, commit

### Task 3: Nearby and permissions

**Files:** create `app/.../NearbyLink.java`; modify `MainActivity.java`, `MotomanGame.java`, `AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `THIRD-PARTY-NOTICES.md`

- [ ] Add the dependency and the permissions from Google's setup page, with the same SDK limits
- [ ] Implement `RaceLink`; forward `onRequestPermissionsResult`; stop the link in `onDestroy`
- [ ] CI builds the APK and uploads it as `rempit-debug-apk`; commit

### Task 4: Menu and lobby screens

**Files:** create `core/.../RempitMultiplayerDialog.java`; modify `RempitTitleMenu.java`, `RempitTitleScreen.java`

- [ ] MULTIPLAYER button beside RIDE; screens for name, waiting, search, confirm, lobby and problem; Back steps out
- [ ] Desktop screenshots at the harness sizes: no clipped text, nothing off screen, no small touch targets
- [ ] README, CHANGELOG; commit; pull request; APK to mypapit
