# Distinct motorcycle handling for Rempit!

Implemented for all three bikes. The goal is for a player to recognise the bike by the first bend and the first wheelie, even with audio muted. Keep every circuit and stunt available to every bike.

## What the player should feel

| Bike | Riding experience | Signature moment | Trade-off |
| --- | --- | --- | --- |
| Kapcai 125 | Light and forgiving in town | Flick through a pair of bends, pop the front wheel, then settle quickly for the next trick | Lowest straight-line speed. Steering becomes less sensitive near top speed to avoid twitchiness |
| Sport 250 | Predictable and versatile | Hold a line through a bend and carry a wheelie into a Superman combo | Does not match the Kapcai’s quick transitions or the Superbike’s outright pace |
| Superbike 1000 | Planted at speed, deliberate on entry | Make a small correction at speed, brake hard and time a controlled Wikang | Requires earlier turn-in and more space to settle after a wheelie |

Use the existing engine sounds, exhaust, and liveries as cues. No new controls, artificial speed wobble, random traction loss, exclusive tricks, or bonus multipliers in the first pass.

## First tuning pass

The Sport 250 retains the original steering and stunt response as the control. The selector shows low-speed response relative to the Sport and ideal recovery from 32° of pitch.

| Parameter | Kapcai 125 | Sport 250 | Superbike 1000 |
| --- | ---: | ---: | ---: |
| Existing top speed (km/h) | 108 | 247.5 | 300 |
| Existing full throttle gain (km/h per second) | 39 | 66 | 75 |
| Existing ordinary full braking rate (km/h per second) | 57 | 66 | 75 |
| Existing Superman threshold (km/h) | 82.5 | 144 | 165 |
| Existing Wikang entry threshold (km/h, rounded) | 67.5 | 86.6 | 105 |
| Existing marks multiplier | 0.60× | 0.80× | 1.00× |
| steering response at low speed | 1.18× | 1.00× | 0.92× |
| steering response near top speed | 1.02× | 1.00× | 0.84× |
| wheelie lift (degrees/s) | 82 | 70 | 62 |
| wheelie recovery (degrees/s) | 68 | 55 | 48 |
| counter-steering retained at maximum wheelie pitch | 60% | 50% | 43% |

The brake rates, 55° maximum riding lean, 30° safe lean, 32° wheelie limit, strength drain and marks multipliers remain unchanged. A wheelie must earn at least one mark to extend a combo. Smaller lifts discard fractional marks and resume the previous window.

## Measured results

`BikeHandlingTest` drives the motorcycle physics at 60 steps per second. At 60 km/h all three bikes previously took 13 steps to reach 20° lean and another 25 to reverse. Each took 35 steps to recover from 32° pitch.

| Bike | Steps to 20° | Steps to reverse to −20° | Recovery steps | Heading change after 10 steps |
| --- | ---: | ---: | ---: | ---: |
| Kapcai 125 | 11 | 21 | 29 | 3.49° at 60 km/h, 3.02° at 90% |
| Sport 250 | 13 | 25 | 35 | 3.05° at 60 km/h, 2.70° at 90% |
| Superbike 1000 | 14 | 27 | 40 | 2.81° at 60 km/h, 2.18° at 90% |

The steering curve transitions smoothly between 40% and 90% of top speed. Left and right ground contact use absolute lean. A 30-step brake input at 45% gave the same distance as before at both test speeds. Front traction stayed at 1.0 through the measured reversal.

All three bikes passed the Android stunt and Bullet checks. The emulator recorded wheelie recovery times of 0.48, 0.58 and 0.68 seconds respectively from about 31.6° of lift. The fixed-step comparison found zero position and lean differences across 30, 60 and 120 Hz render schedules.

A one-off simulation followed the centreline of each of six circuits in both lengths on all three bikes using seed 42 and a fixed 45 km/h. It recorded ghosts with the original steering values, read them back and sampled each at mid-run. All 36 tuned runs finished with time differences between −0.10% and +0.07% rounded. This checks low-speed steering and stored transforms only. It excludes collision barriers, competitive pace and player input. Ghost format, personal best keys and track codes remain unchanged.

## Remaining rider checks

- Compare real Time Attack laps with saved ghosts, especially on Touge and Highway Sprint. Check whether previous best times are still attainable before considering any separate record categories.
- Ride both modes across all six circuits on a phone with floating stick, buttons and tilt. Check the selector on a small landscape display.
- Run a blind comparison with three riders, aiming for two to correctly rank all three bikes by agility. Adjust one parameter at a time and repeat the measurements before changing scoring.
