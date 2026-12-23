# Two-player racing over Google Nearby: design

Status: approved by mypapit on 2026-12-23. "Decided" marks what mypapit chose. "Proposed" marks calls made while writing this, open to correction.

## Intent

Two people with their phones near each other race on the same track, live, with no internet. mypapit's reason was not stated; this design assumes the point is racing a friend in person.

## Goals

- Decided: Google Nearby Connections, point-to-point, two phones.
- Decided: a Multiplayer submenu on the title screen with a setup screen.
- Decided: both phones ride the same track, starting from the track code.
- Decided: small packets carry time, position, speed, revs and stunt state, and the other bike is smoothed between them.
- Decided: racing first. Bike-to-bike collision comes later.

## Non-goals for this version

More than two riders, police and AI rivals, collision, internet play, chat, saving multiplayer results to highscores.

## What would make it a failure

- Each rider sees themselves in front, and the result contradicts what they saw.
- The phones are on different tracks without anyone being told.
- A dropped connection freezes or crashes the race.
- Single-player asks for new permissions or stops working offline.

## Approaches

**Connection**

| Option | Trade-off |
| --- | --- |
| Nearby, point-to-point (**picked by mypapit**) | No router needed. Closed-source library, new permissions, exactly two phones. |
| Nearby, cluster | Google suggests it for games. Allows more riders, with lower bandwidth. |
| Android's own Wi-Fi networking | No licence question. Both phones must share a Wi-Fi network or hotspot. |

**Same track**

| Option | Trade-off |
| --- | --- |
| Send the code, require the same release, compare checksums | Least data. A checksum mismatch leaves no way to race. |
| Send the finished track (**proposed**) | At most about 13 KB, sent once. Always identical. |

The generator repeats exactly on one machine. To test its sensitivity, one angle calculation was shifted by the smallest possible float step and 3,000 tracks were rebuilt (500 codes on each of 6 circuits). 43 of them (1.4%) came out visibly different, because the generator retries when road pieces nearly touch. This shows sensitivity, not that two real phones differ: that has not been tested. Java allows small differences in these functions between devices, so the design does not depend on them matching.

**Showing the other bike**

| Option | Trade-off |
| --- | --- |
| Interpolate between past packets | Smooth, but shows the past. With 100 ms of delay a superbike at top speed (200 units/s) is drawn 20 units back, about four bike lengths. Both riders think they lead. |
| Predict to the present, then blend out the error (**proposed**) | Shows the right order. Small sideways corrections after sudden steering or a crash. |
| Run both simulations in lockstep | Needs identical physics on both phones and stalls on every delay. Rejected. |

## What the players see

`MULTIPLAYER` on the title screen opens:

```
 MULTIPLAYER
 Your name  [ Hafiz        ]
 [ HOST A RACE ]   [ JOIN A RACE ]
```

Host's lobby (the guest sees the same choices, read-only, except their own bike):

```
 RACE LOBBY
 Circuit   < Highway Sprint >     Rider 1  Hafiz   READY
 Track     483920   [CHANGE]      Rider 2  Aiman   ...
 Scenery   < Auto >
 Time      < Night >              Connection  good, 24 ms
 Bikes     < Same for both >
 Bike      < Sport 250 >
 [ LEAVE ]                        [ START ]
```

1. The guest picks the host from a list of nearby phones. Both screens show the same short code, and both riders confirm it.
2. START is enabled when both riders are ready.
3. Both load the track. A shared 3-2-1 countdown begins when both have finished loading.
4. They race side by side. The HUD shows 1ST or 2ND, the gap in seconds, the rival's name tag and the rival on the minimap.
5. The result screen shows both times, with REMATCH and LEAVE.

Proposed rules:

- **Bikes:** "Same for both" is the default because a Kapcai (top speed 72 units/s) cannot beat a Superbike (200). The host can switch to "Free choice".
- **Winner:** each phone times its own rider on the shared race clock. The lower time wins. Equal milliseconds is a draw. Which message arrives first does not matter.
- **Crash:** the usual recovery applies and the clock keeps running.
- **Pause:** the race does not stop. The pause button opens a small menu with Resume, Settings and Leave while the bike coasts.
- **Leaving the app, a call or a lost connection:** the race continues for the other rider. After 5 seconds of silence the rival bike fades out and the result says the opponent left. There is no reconnecting in this version.
- **Second rider still riding:** the first finisher sees "Waiting for Aiman". They can leave at any time.

## Messages

Binary, big-endian, one type byte first. All go as Nearby `BYTES` payloads, which arrive in order.

| Message | Content | When |
| --- | --- | --- |
| Hello | protocol version, app version, rider name | on connecting |
| Setup | circuit, track code, scenery, time of day, bike rule and bikes | on every lobby change |
| Ready | flag | on tap |
| Track | every segment's stored geometry, plus checksum | after START |
| Loaded | track checksum | after loading |
| Ping / Pong | sender's clock, receiver's clock | several in the lobby, then once a second |
| Go | start time on the host's clock | when both have loaded |
| State | see below | 20 per second |
| Finish | race time in ms | at the line, sent once, as Nearby delivers reliably and in order |
| Bye | reason | on leaving |

State is 32 bytes: race time in ms, x and z, heading, lean, stunt pitch, speed, distance along the course, stunt type and phase, and flags for throttle, crashed and finished. That is roughly 0.6 KB per second each way before Nearby's own overhead.

- **Version:** a different protocol version refuses the race and names the phone that needs updating. The protocol version must be raised whenever bike handling changes, because sending the track does not make the bikes equal.
- **Clock:** the guest estimates the host's clock from the ping with the shortest round trip.
- **Congestion:** Nearby delivers in order, so one late packet holds up those behind it. With four messages still unsent, the sender drops to four States a second, so old positions do not pile up.
- **Prediction:** move the last State along the road at its speed, for up to 450 ms, then ease to a stop. Blend position errors out over about 150 ms. Snap when the error is over 80 units, or after a crash reset. The first draft used 250 ms, a straight or turning path and 15 units. That was changed after mypapit measured up to 350 ms at 10 metres, in which a superbike covers 70 units.
- **Bad data:** wrong length, unknown type or non-finite numbers are dropped. Segment count and name length are limited.

## Parts

- `core`, package `net.mypapit.rempit.net`: a small connection interface, message encoding, clock estimate, rival prediction and the race session. Plain Java, with no Google classes.
- `app`: one class that implements the interface with Nearby and handles permissions. It is the only code that touches the Google library, so replacing Nearby would mean replacing this class.
- `MotomanGameScreen`: draws one networked rival through the Outlaw drawing path. That path always draws the same bike model in one riding pose, so it must be extended to show each bike and the stunts.
- `Track` start positions: riders currently spawn in the centre of the road. Two riders need side-by-side places.
- `RivalSFX`: one engine using the rival's real bike and revs, without a siren.

Nearby callbacks are handed to the game thread before they touch game state.

## Constraints

- Permissions are requested when the player taps Host or Join, never at launch. Android 12L and older asks for Location as well. Android 13 and later asks for Nearby devices. Android 17 also asks for local network access. If refused, the screen says what is missing and offers a retry.
- Without Google Play services, Multiplayer explains that it is unavailable. The rest of the game is unaffected.
- Google collects Nearby usage data such as device model, country and app name. The Play Store data safety form must be reviewed, and the README's "plays fully offline" line reworded.
- Licence: see `LICENSE-EXCEPTION.md`. Permission for the upstream Motoman code is pending. Do not release a build containing Nearby until it is granted.

## Changes made while building stage 2

- A race covers half the Time Attack distance (`CircuitPreset.createDuelGenerator`).
- REMATCH became BACK TO LOBBY, where both riders tap Ready again. That also lets them change the track or bikes.
- The rival is drawn with its own bike model, lean, wheelies and Superman already. Engine sound and a crashed rider's fall were added in stage 3.
- A lost connection shows "CONNECTION LOST" and no winner. Only a rider who chooses to leave loses the race. This needs no new message, so the protocol did not change.
- Bike-to-bike contact, a later step in the first design, is a gentle push without a crash. mypapit chose this on 2026-12-23. Bikes from protocol 2 would not push back, so the protocol became 3.
- The riders wear different clothes, as mypapit asked on 2026-12-23. The Ready message carries the clothes, so the protocol is now 4. If the shirts look alike, only the guest's shirt changes.

## Testing

- JVM tests: message round trips and damaged input, clock estimate, prediction error at top speed and in hairpins, finish and draw rules, and a full session over a simulated link with delay, jitter and a dropout.
- Desktop: two sessions over the simulated link, with screenshots of the lobby and race.
- CI builds the APK.
- **Only mypapit can test Nearby itself, on two real phones.** Its delay in this game is unknown until then. Check pairing, permissions, felt delay, walking out of range, and an incoming call.

## Order of work

1. Nearby link and a lobby showing measured delay. mypapit tests this on two phones before the rest is built on it.
2. Track transfer, countdown, rival drawing and results.
3. Stunts, engine sound, disconnect handling and rematch.

## Left to the builder

Exact byte layout, widget layout within the existing theme, smoothing constants after testing, and the wording of messages.
